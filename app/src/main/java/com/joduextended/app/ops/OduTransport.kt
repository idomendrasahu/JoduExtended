package com.joduextended.app.ops

data class HttpResponse(
    val statusCode: Int,
    val body: String,
    val cookies: Map<String, String> = emptyMap(),
)

interface OduHttpClient {
    suspend fun get(
        pathAndQuery: String,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Long = 5_000,
    ): HttpResponse

    suspend fun postRawForm(
        pathAndQuery: String,
        rawBody: String,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Long = 6_000,
    ): HttpResponse

    fun hasCookie(nameIgnoreCase: String): Boolean
    fun clearSession()
}

interface OduTelnetClient {
    suspend fun exec(command: String, timeoutMs: Long = 12_000): String
    suspend fun disconnect()
}
