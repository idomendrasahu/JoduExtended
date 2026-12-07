package com.joduextended.app.net

import com.joduextended.app.ops.OduTelnetClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.UUID

class TelnetAuthException(message: String) : IllegalStateException(message)

/**
 * Stateful Telnet client with RFC-854 IAC handling, ANSI-stripped prompt detection,
 * d1 (password-only) / d2 (username+password, with 'root' fallback) support, and sentinel framing.
 */
class SocketTelnetClient(
    private val host: String,
    private val port: Int = 23,
    private val username: String = "",
    private val password: String = "",
) : OduTelnetClient {

    private val mutex = Mutex()
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override suspend fun exec(command: String, timeoutMs: Long): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                ensureConnectedLocked(timeoutMs.toInt())
                runFramedCommandLocked(command, timeoutMs.toInt())
            } catch (auth: TelnetAuthException) {
                closeLocked()
                throw auth
            } catch (_: Exception) {
                closeLocked()
                ensureConnectedLocked(timeoutMs.toInt())
                runFramedCommandLocked(command, timeoutMs.toInt())
            }
        }
    }

    override suspend fun disconnect() = mutex.withLock {
        withContext(Dispatchers.IO) { closeLocked() }
    }

    private fun ensureConnectedLocked(timeoutMs: Int) {
        val live = socket
        if (live != null && live.isConnected && !live.isClosed) return

        val s = Socket()
        s.connect(InetSocketAddress(host, port), minOf(timeoutMs, 5_000))
        s.soTimeout = timeoutMs
        socket = s
        input = s.getInputStream()
        output = s.getOutputStream()

        performLoginLocked(timeoutMs)
    }

    private fun performLoginLocked(timeoutMs: Int) {
        val inp = input ?: return
        val out = output ?: return

        val deadline = System.currentTimeMillis() + minOf(timeoutMs.toLong(), 8_000L)
        var sentUser = false
        var sentPass = false
        var sentProbe = false
        val buf = StringBuilder()

        while (System.currentTimeMillis() < deadline) {
            val chunk = readAvailableStrippingIac(inp, out, waitMs = 350)
            if (chunk.isNotEmpty()) buf.append(stripAnsi(chunk))
            val tail = buf.toString()

            if (sentPass && Regex("(login incorrect|authentication failed|incorrect)", RegexOption.IGNORE_CASE).containsMatchIn(tail)) {
                throw TelnetAuthException("Telnet authentication failed — check Telnet Username/Password")
            }

            if (!sentUser && Regex("(login|username|user)\\s*:\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(tail)) {
                val u = username.ifBlank { "root" }
                writeLine(out, u)
                sentUser = true
                buf.clear()
                continue
            }

            if (Regex("password\\s*:\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(tail)) {
                if (sentPass) throw TelnetAuthException("Telnet password rejected")
                writeLine(out, password)
                sentPass = true
                buf.clear()
                continue
            }

            val lastLine = tail.lineSequence().lastOrNull().orEmpty()
            if (Regex("^[^\\n]*[$#>]\\s*$").matches(lastLine) && (sentPass || password.isBlank())) {
                return
            }

            if (chunk.isEmpty() && !sentProbe) {
                writeLine(out, "")
                sentProbe = true
            } else if (chunk.isEmpty() && sentProbe && (sentPass || password.isBlank()) && tail.isNotEmpty()) {
                return
            }
        }
    }

    private fun runFramedCommandLocked(command: String, timeoutMs: Int): String {
        val inp = input ?: error("Telnet stream closed")
        val out = output ?: error("Telnet stream closed")
        socket?.soTimeout = timeoutMs

        readAvailableStrippingIac(inp, out, waitMs = 40)

        val token = UUID.randomUUID().toString().replace("-", "").take(12)
        val startMarker = "__ONX_S_${token}__"
        val endMarker = "__ONX_E_${token}__"
        val framed = "echo $startMarker; $command; echo $endMarker"
        writeLine(out, framed)

        val deadline = System.currentTimeMillis() + timeoutMs.toLong()
        val acc = StringBuilder()
        while (System.currentTimeMillis() < deadline) {
            val chunk = readAvailableStrippingIac(inp, out, waitMs = 250)
            if (chunk.isNotEmpty()) {
                acc.append(stripAnsi(chunk))
                val text = acc.toString()
                val startIdx = findMarkerLineEnd(text, startMarker)
                if (startIdx >= 0) {
                    val endIdx = findMarkerLineStart(text, endMarker, startIdx)
                    if (endIdx >= 0) {
                        return text.substring(startIdx, endIdx).trim('\r', '\n')
                    }
                }
            }
        }
        error("Telnet command timed out after ${timeoutMs}ms")
    }

    private fun stripAnsi(s: String): String =
        s.replace(Regex("\\u001B\\[[0-9;]*[A-Za-z]"), "")

    private fun findMarkerLineEnd(text: String, marker: String): Int {
        var idx = 0
        while (true) {
            val found = text.indexOf(marker, idx)
            if (found < 0) return -1
            val lineStart = text.lastIndexOf('\n', found).let { if (it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', found).let { if (it < 0) text.length else it + 1 }
            val line = text.substring(lineStart, lineEnd).trim('\r', '\n', ' ')
            if (line == marker) return lineEnd
            idx = found + marker.length
        }
    }

    private fun findMarkerLineStart(text: String, marker: String, from: Int): Int {
        var idx = from
        while (true) {
            val found = text.indexOf(marker, idx)
            if (found < 0) return -1
            val lineStart = text.lastIndexOf('\n', found).let { if (it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', found).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd).trim('\r', '\n', ' ')
            if (line == marker) return lineStart
            idx = found + marker.length
        }
    }

    private fun writeLine(out: OutputStream, line: String) {
        out.write((line + "\r\n").toByteArray(StandardCharsets.UTF_8))
        out.flush()
    }

    private fun readAvailableStrippingIac(inp: InputStream, out: OutputStream, waitMs: Int): String {
        val waitUntil = System.currentTimeMillis() + waitMs
        while (inp.available() == 0 && System.currentTimeMillis() < waitUntil) {
            Thread.sleep(20)
        }
        if (inp.available() == 0) return ""

        val clean = ByteArrayOutputStream()
        while (inp.available() > 0) {
            val b = inp.read()
            if (b < 0) break
            if (b == IAC) {
                val cmd = inp.read()
                if (cmd < 0) break
                when (cmd) {
                    WILL, WONT, DO, DONT -> {
                        val opt = inp.read()
                        if (opt < 0) break
                        when (cmd) {
                            DO -> {
                                out.write(byteArrayOf(IAC.toByte(), WONT.toByte(), opt.toByte()))
                                out.flush()
                            }
                            WILL -> {
                                out.write(byteArrayOf(IAC.toByte(), DONT.toByte(), opt.toByte()))
                                out.flush()
                            }
                        }
                    }
                    SB -> {
                        while (true) {
                            val sub = inp.read()
                            if (sub < 0) break
                            if (sub == IAC && inp.read() == SE) break
                        }
                    }
                }
            } else {
                clean.write(b)
            }
        }
        return clean.toString(StandardCharsets.UTF_8.name())
    }

    private fun closeLocked() {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    private companion object {
        const val IAC = 255
        const val DONT = 254
        const val DO = 253
        const val WONT = 252
        const val WILL = 251
        const val SB = 250
        const val SE = 240
    }
}
