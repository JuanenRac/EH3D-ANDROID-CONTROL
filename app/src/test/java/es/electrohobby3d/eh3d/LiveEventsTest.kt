// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LiveEventsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.LiveRules
import es.electrohobby3d.eh3d.model.SseParser
import es.electrohobby3d.eh3d.model.StreamRefused
import es.electrohobby3d.eh3d.model.keepListening
import es.electrohobby3d.eh3d.network.LiveKind
import es.electrohobby3d.eh3d.network.LiveStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class LiveEventsTest {
    private val cases = JSONObject(javaClass.classLoader!!.getResource("shared-cases/live_cases.json")!!.readText())

    private fun each(name: String, check: (JSONObject) -> Unit) {
        val list = cases.getJSONArray(name)
        assertTrue(list.length() > 0)
        for (i in 0 until list.length()) check(list.getJSONObject(i))
    }

    @Test fun theServerSentEventsAreReadAsTheSharedCasesSay() = each("sse") { c ->
        val parser = SseParser()
        val lines = c.getJSONArray("lines")
        val got = (0 until lines.length()).mapNotNull { parser.feed(lines.getString(it)) }.map { listOf(it.name, it.data) }
        val wanted = c.getJSONArray("events")
        assertEquals(c.getString("name"), (0 until wanted.length()).map { listOf(wanted.getJSONArray(it).getString(0), wanted.getJSONArray(it).getString(1)) }, got)
    }

    @Test fun theWaitsAndThePaceAreTheSharedOnes() {
        each("wait") { c -> assertEquals(c.toString(), if (c.isNull("ms")) null else c.getLong("ms"), LiveRules.reconnectMs(c.getInt("failures"), c.getInt("status"))) }
        each("pace") { c -> assertEquals(c.toString(), c.getLong("ms"), LiveRules.paceMs(c.getInt("up"), c.getLong("normal_ms"))) }
        each("due") { c -> assertEquals(c.toString(), c.getBoolean("due"), LiveRules.due(c.getLong("waited_ms"), c.getLong("pace_ms"), c.getBoolean("changed"))) }
    }

    @Test fun aLostStreamIsOpenedAgainUntilTheServerHasNone() = runBlocking {
        val waits = mutableListOf<Long>()
        val seen = mutableListOf<String>()
        var tries = 0
        keepListening(
            { onMessage ->
                when (++tries) {
                    1 -> throw IOException("no answer")
                    2 -> { onMessage(); onMessage() }
                    3 -> throw StreamRefused(503)
                    else -> throw StreamRefused(404)
                }
            },
            { seen.add(if (it) "up" else "down") }, { seen.add("change") }, { waits.add(it) },
        )
        assertEquals(listOf("up", "change", "change", "down", "change"), seen)
        // a stream that answered starts its waits again
        assertEquals(listOf(1_000L, 1_000L, 2_000L), waits)
    }

    /** A server of one connection: it reads the request and then [serve] writes what it likes. */
    private fun server(serve: (Socket) -> Unit): Pair<String, MutableList<String>> {
        val listening = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val asked = mutableListOf<String>()
        thread(isDaemon = true) {
            listening.use { it.accept().use { socket ->
                socket.soTimeout = 5_000
                val input = socket.getInputStream()
                val request = StringBuilder()
                while (!request.endsWith("\r\n\r\n")) request.append(input.read().toChar())
                asked.addAll(request.toString().trim().split("\r\n"))
                serve(socket)
            } }
        }
        return "http://127.0.0.1:${listening.localPort}" to asked
    }

    private fun Socket.say(text: String) { getOutputStream().write(text.toByteArray()); getOutputStream().flush() }

    private fun messages(origin: String, kind: LiveKind): Int {
        var count = 0
        LiveStream(origin, "secret", kind, "test", 5).use { it.open(); it.read { count++ } }
        return count
    }

    @Test fun theStreamOfEventsIsAskedWithTheTokenInTheHeaderAndRead() {
        val (origin, asked) = server { it.say("HTTP/1.0 200 OK\r\ncontent-type: text/event-stream\r\n\r\nevent: hello\ndata: {}\n\n: ping\n\nevent: job.state\ndata: {}\n\n") }
        assertEquals(2, messages(origin, LiveKind.Feed))
        assertEquals("GET /api/v1/events/stream HTTP/1.0", asked.first())
        assertTrue("Authorization: Bearer secret" in asked)
    }

    @Test fun theWebsocketReadsTheTextsAndAnswersThePings() {
        var pong = ByteArray(0)
        val (origin, asked) = server { socket ->
            socket.say("HTTP/1.1 101 Switching Protocols\r\nupgrade: websocket\r\n\r\n")
            val out = socket.getOutputStream()
            out.write(byteArrayOf(0x81.toByte(), 2) + "{}".toByteArray())
            out.write(byteArrayOf(0x89.toByte(), 1, 7))
            out.flush()
            val frame = ByteArray(7)
            DataInputStream(socket.getInputStream()).readFully(frame)
            pong = frame
            // a message of two pieces is one message
            out.write(byteArrayOf(0x01, 1, '{'.code.toByte()))
            out.write(byteArrayOf(0x80.toByte(), 1, '}'.code.toByte()))
            out.write(byteArrayOf(0x88.toByte(), 0))
            out.flush()
        }
        assertEquals(2, messages(origin, LiveKind.Jobs))
        assertEquals("GET /api/v1/events HTTP/1.1", asked.first())
        assertTrue("Upgrade: websocket" in asked)
        assertEquals(0x8a.toByte(), pong[0])
        assertEquals(0x81.toByte(), pong[1])
        assertEquals(7, pong[6].toInt() xor pong[2].toInt())
    }

    @Test fun aRefusalSaysItsStatus() {
        val (origin, _) = server { it.say("HTTP/1.1 401 Unauthorized\r\ncontent-length: 0\r\n\r\n") }
        assertEquals(401, assertThrows(StreamRefused::class.java) { messages(origin, LiveKind.Jobs) }.status)
    }

    @Test fun plainHttpNeverLeavesTheHouse() {
        for (kind in LiveKind.entries) assertThrows(IOException::class.java) { LiveStream("http://example.com", "secret", kind, "test", 1).use { it.open() } }
    }
}
