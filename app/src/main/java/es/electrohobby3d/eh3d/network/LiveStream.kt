// =============================================================================
// EH3D-ANDROID-CONTROL - network/LiveStream.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The two streams of events of the server over one plain socket (java.net has no websocket): `/api/v1/events` (websocket: the jobs of the machines) and `/api/v1/events/stream` (server-sent events:
// the work queue, machines, projects, notifications). The same rules as the other requests: plain HTTP only to a private address, HTTPS with the pinned trust and the name of the host checked, the
// token in the header and never in the address. Nothing is ever sent but the request and the answers to the pings. The proxy of the system is not used; without the stream the app goes on asking.
package es.electrohobby3d.eh3d.network

import es.electrohobby3d.eh3d.ServerEndpoint
import es.electrohobby3d.eh3d.model.LiveRules
import es.electrohobby3d.eh3d.model.SseParser
import es.electrohobby3d.eh3d.model.StreamRefused
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

/** The streams of events of the server. */
enum class LiveKind(val path: String) { Jobs("/api/v1/events"), Feed("/api/v1/events/stream") }

private const val MOST_LINE = 1024 * 1024

/**
 * One stream, opened by [open] and read by [read] until it ends; [close] ends it from any thread.
 */
class LiveStream(private val origin: String, private val token: String, private val kind: LiveKind, private val userAgent: String, private val connectTimeoutS: Int) : Closeable {
    private val plain = Socket()
    private var socket: Socket = plain
    private lateinit var input: InputStream
    private lateinit var output: OutputStream

    /** Connects and asks for the stream; [StreamRefused] when the server answers anything but the stream. */
    fun open() {
        val address = URI(origin.trimEnd('/'))
        val secure = address.scheme.equals("https", ignoreCase = true)
        val host = address.host.orEmpty().removePrefix("[").removeSuffix("]")
        if (host.isEmpty() || (!secure && !ServerEndpoint.isPrivateLanHost(host))) throw IOException("this address is not allowed")
        val port = if (address.port == -1) (if (secure) 443 else 80) else address.port
        plain.connect(InetSocketAddress(host, port), connectTimeoutS * 1000)
        plain.soTimeout = connectTimeoutS * 1000
        if (secure) {
            val tls = ServerTrust.socketFactory(host).createSocket(plain, host, port, true) as SSLSocket
            socket = tls
            tls.startHandshake()
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, tls.session)) throw IOException("the certificate is not for this host")
        }
        input = BufferedInputStream(socket.getInputStream())
        output = socket.getOutputStream()
        val authority = address.rawAuthority
        val request = StringBuilder()
        // server-sent events are asked in HTTP/1.0, so the answer is the plain lines (never chunked); a websocket needs HTTP/1.1
        request.append("GET ").append(kind.path).append(if (kind == LiveKind.Jobs) " HTTP/1.1" else " HTTP/1.0").append("\r\n")
        request.append("Host: ").append(authority).append("\r\n")
        request.append("User-Agent: ").append(userAgent).append("\r\n")
        if (token.isNotEmpty() && token.none { it == '\r' || it == '\n' }) request.append("Authorization: Bearer ").append(token).append("\r\n")
        if (kind == LiveKind.Jobs) {
            val key = ByteArray(16).also { SecureRandom().nextBytes(it) }
            request.append("Upgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: ").append(Base64.getEncoder().encodeToString(key)).append("\r\n")
        } else {
            request.append("Accept: text/event-stream\r\n")
        }
        request.append("\r\n")
        output.write(request.toString().toByteArray(Charsets.UTF_8))
        output.flush()
        val status = line()?.split(' ')?.getOrNull(1)?.toIntOrNull() ?: throw IOException("not an answer of a server")
        var headers = 0
        while (true) {
            val header = line() ?: throw IOException("the answer ended")
            if (header.isEmpty()) break
            if (++headers > 100) throw IOException("too many headers")
        }
        if (status != (if (kind == LiveKind.Jobs) 101 else 200)) throw StreamRefused(status)
        socket.soTimeout = LiveRules.SILENCE_MS
    }

    /** Calls [onMessage] for every message until the server ends the stream; an [IOException] when it is lost or silent for too long. */
    fun read(onMessage: () -> Unit) {
        if (kind == LiveKind.Jobs) readFrames(onMessage) else readEvents(onMessage)
    }

    private fun readEvents(onMessage: () -> Unit) {
        val parser = SseParser()
        while (true) {
            val text = line() ?: return
            if (parser.feed(text) != null) onMessage()
        }
    }

    private fun readFrames(onMessage: () -> Unit) {
        var message = 0L
        while (true) {
            val first = input.read()
            if (first < 0) return
            val second = byte()
            var length = (second and 0x7f).toLong()
            if (length == 126L) length = number(2) else if (length == 127L) length = number(8)
            val opcode = first and 0x0f
            if (length < 0 || length > API_MAX_BYTES || (opcode >= 8 && length > 125)) throw IOException("a frame that is too long")
            val mask = if (second and 0x80 != 0) exactly(4) else null
            val payload = exactly(length.toInt())
            if (mask != null) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            when (opcode) {
                8 -> return
                9 -> pong(payload)
                0, 1, 2 -> {
                    message += length
                    if (message > API_MAX_BYTES) throw IOException("a message that is too long")
                    if (first and 0x80 != 0) { message = 0; onMessage() }
                }
            }
        }
    }

    /** The answer to a ping, masked as a client has to: without it the server closes the stream. */
    private fun pong(payload: ByteArray) {
        val mask = ByteArray(4).also { SecureRandom().nextBytes(it) }
        val out = ByteArrayOutputStream()
        out.write(0x8a); out.write(0x80 or payload.size); out.write(mask)
        for (i in payload.indices) out.write(payload[i].toInt() xor mask[i % 4].toInt())
        output.write(out.toByteArray())
        output.flush()
    }

    private fun byte(): Int = input.read().also { if (it < 0) throw IOException("the stream ended") }

    private fun number(bytes: Int): Long { var n = 0L; repeat(bytes) { n = (n shl 8) or byte().toLong() }; return n }

    private fun exactly(count: Int): ByteArray {
        val out = ByteArray(count)
        var done = 0
        while (done < count) {
            val n = input.read(out, done, count - done)
            if (n < 0) throw IOException("the stream ended")
            done += n
        }
        return out
    }

    /** One line without its end; null when the stream ended. */
    private fun line(): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (out.size() == 0) null else throw IOException("the stream ended")
            if (b == '\n'.code) return out.toString("UTF-8").removeSuffix("\r")
            if (out.size() >= MOST_LINE) throw IOException("a line that is too long")
            out.write(b)
        }
    }

    override fun close() {
        runCatching { plain.close() }
    }
}
