// =============================================================================
// EH3D-ANDROID-CONTROL - model/LiveEvents.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The live events of the server: an event only says that something changed, so the app asks the server again (what it shows always comes from those questions). Polling never stops: it is the fallback.
// Pure rules with no clock or screen in them; the iPhone app has the same ones and both read `live_cases.json`.
package es.electrohobby3d.eh3d.model

import kotlinx.coroutines.CancellationException

/** One event of a stream of server-sent events. */
data class SseEvent(val name: String, val data: String)

/** Reads a stream of server-sent events line by line; an event is told when the blank line that closes it arrives. */
class SseParser {
    private var name = ""
    private val data = StringBuilder()
    private var has = false

    fun feed(raw: String): SseEvent? {
        val line = raw.removeSuffix("\r")
        if (line.isEmpty()) {
            val event = if (has) SseEvent(name.ifEmpty { "message" }, data.toString()) else null
            name = ""; data.setLength(0); has = false
            return event
        }
        if (line.startsWith(":")) return null   // a comment: the server is alive
        val field = line.substringBefore(':')
        val value = line.substringAfter(':', "").removePrefix(" ")
        when (field) {
            "event" -> name = value
            "data" -> if (data.length < MOST_DATA) { if (has) data.append('\n'); data.append(value); has = true }
        }
        return null
    }

    private companion object { const val MOST_DATA = 1024 * 1024 }
}

object LiveRules {
    /** The server sends a ping every 30 seconds; a stream silent for this long is dead and is opened again. */
    const val SILENCE_MS = 100_000
    /** The pace of the questions while both streams are up. */
    const val POLL_WHILE_LIVE_MS = 3_000L
    /** Events that come one after another make one question, not one each. */
    const val LEAST_MS = 500L
    const val STEP_MS = 250L
    private val WAITS = listOf(1_000L, 2_000L, 5_000L, 10_000L, 30_000L)

    /** The wait before a stream is opened again, or null when this server does not have it. [status] is the HTTP status of a refusal, 0 when there was no answer. */
    fun reconnectMs(failures: Int, status: Int): Long? = when (status) {
        404, 405, 501 -> null
        429 -> WAITS.last()
        else -> WAITS[(failures - 1).coerceIn(0, WAITS.size - 1)]
    }

    /** The wait between two questions: slower only while both streams are up and the normal pace is faster than that. */
    fun paceMs(streamsUp: Int, normalMs: Long): Long = if (streamsUp >= 2) maxOf(normalMs, POLL_WHILE_LIVE_MS) else normalMs

    fun due(waitedMs: Long, paceMs: Long, changed: Boolean): Boolean = waitedMs >= paceMs || (changed && waitedMs >= LEAST_MS)
}

/** A stream that could not be opened: [status] is what the server answered, 0 when there was no answer. */
class StreamRefused(val status: Int) : java.io.IOException("the server refused the stream: $status")

/**
 * Keeps one stream open: [listen] opens it and calls its argument for every message until the stream ends. It is opened again after a growing wait, until the caller is cancelled or the server says
 * it has no such stream. [onUp] says whether messages are arriving; [onChange] is called for every message and once when a stream that was up is lost.
 */
suspend fun keepListening(listen: suspend (onMessage: () -> Unit) -> Unit, onUp: (Boolean) -> Unit, onChange: () -> Unit, pause: suspend (Long) -> Unit) {
    var failures = 0
    var up = false
    try {
        while (true) {
            var status = 0
            try {
                listen { failures = 0; if (!up) { up = true; onUp(true) }; onChange() }
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (refused: StreamRefused) {
                status = refused.status
            } catch (_: Exception) {
            }
            if (up) { up = false; onUp(false); onChange() }
            failures++
            pause(LiveRules.reconnectMs(failures, status) ?: return)
        }
    } finally {
        if (up) onUp(false)
    }
}
