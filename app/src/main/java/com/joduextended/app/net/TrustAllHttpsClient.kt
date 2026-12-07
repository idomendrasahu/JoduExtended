package com.joduextended.app.net

import com.joduextended.app.ops.HttpResponse
import com.joduextended.app.ops.OduHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Self-signed-tolerant HTTPS/HTTP client for Sercomm JODU5164x WebUI.
 */
class TrustAllHttpsClient(
    private val host: String,
    private val port: Int = 443,
    private val scheme: String = "https",
    private val refererHost: String = host,
) : OduHttpClient {

    private val cookies = ConcurrentHashMap<String, String>()

    override suspend fun get(
        pathAndQuery: String,
        extraHeaders: Map<String, String>,
        timeoutMs: Long,
    ): HttpResponse = withContext(Dispatchers.IO) {
        request("GET", pathAndQuery, body = null, contentType = null, extraHeaders = extraHeaders, timeoutMs = timeoutMs)
    }

    override suspend fun postRawForm(
        pathAndQuery: String,
        rawBody: String,
        extraHeaders: Map<String, String>,
        timeoutMs: Long,
    ): HttpResponse = withContext(Dispatchers.IO) {
        request(
            method = "POST",
            pathAndQuery = pathAndQuery,
            body = rawBody,
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            extraHeaders = extraHeaders,
            timeoutMs = timeoutMs,
        )
    }

    override fun hasCookie(nameIgnoreCase: String): Boolean =
        cookies.keys.any { it.equals(nameIgnoreCase, ignoreCase = true) }

    override fun clearSession() {
        cookies.clear()
    }

    private fun request(
        method: String,
        pathAndQuery: String,
        body: String?,
        contentType: String?,
        extraHeaders: Map<String, String>,
        timeoutMs: Long,
    ): HttpResponse {
        val path = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
        val url = URL(scheme, host, port, path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            if (this is HttpsURLConnection) {
                sslSocketFactory = compatSslSocketFactory
                hostnameVerifier = HostnameVerifier { _, _ -> true }
            }
            requestMethod = method
            connectTimeout = timeoutMs.toInt()
            readTimeout = timeoutMs.toInt()
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01")
            setRequestProperty("Referer", "$scheme://$refererHost/")
            setRequestProperty("Origin", "$scheme://$refererHost")
            if (cookies.isNotEmpty()) {
                setRequestProperty("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
            }
            if (contentType != null) setRequestProperty("Content-Type", contentType)
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
        }
        return try {
            val code = conn.responseCode
            conn.headerFields.entries
                .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                .flatMap { it.value }
                .forEach { rawCookie ->
                    val pair = rawCookie.substringBefore(';').trim()
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        cookies[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                    }
                }
            val stream = if (code in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponse(code, text, cookies.toMap())
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        val compatSslSocketFactory: SSLSocketFactory by lazy {
            val tm = arrayOf<TrustManager>(
                object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                }
            )
            val ctx = SSLContext.getInstance("TLS").apply { init(null, tm, SecureRandom()) }
            val base = ctx.socketFactory
            object : SSLSocketFactory() {
                override fun getDefaultCipherSuites(): Array<String> = base.defaultCipherSuites
                override fun getSupportedCipherSuites(): Array<String> = base.supportedCipherSuites
                override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket =
                    enableAllProtocols(base.createSocket(s, host, port, autoClose))
                override fun createSocket(host: String?, port: Int): Socket =
                    enableAllProtocols(base.createSocket(host, port))
                override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
                    enableAllProtocols(base.createSocket(host, port, localHost, localPort))
                override fun createSocket(host: InetAddress?, port: Int): Socket =
                    enableAllProtocols(base.createSocket(host, port))
                override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
                    enableAllProtocols(base.createSocket(address, port, localAddress, localPort))

                private fun enableAllProtocols(s: Socket): Socket {
                    if (s is SSLSocket) s.enabledProtocols = s.supportedProtocols
                    return s
                }
            }
        }
    }
}
