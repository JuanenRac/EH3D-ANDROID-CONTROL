// EH3D-ANDROID-CONTROL - the hold-to-run button of a jog of a CNC machine and of the test fire of a laser: the person confirms apart, the server gives a hold
// (`POST /work/machines/{id}/hold`), the phone beats it while the finger is on the button and lets it go when the finger leaves; the jog or the fire names the hold.
// When the beats stop (the phone fell, the network went) or after the longest time the server allows, the hold ends by itself and the server stops the machine.
// Pure: tested on the computer.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

/** A hold the server gave: its id, how often it must be beaten at least and how long it may last at the most. */
data class HoldTicket(val hold: String, val beatMs: Long, val maxS: Long)

object HoldToRun {
    /** The plugins whose machine moves by hand from the phone, and with which route. */
    const val JOG_ROUTE = "jog"
    const val FIRE_ROUTE = "laser/test-fire"

    /** The beat of the server when the answer does not say it (`phone_deadman_ms`, 500 by default), and the bounds the server allows. */
    const val DEFAULT_BEAT_MS = 500L
    const val DEFAULT_MAX_S = 60L

    /** The steps of a jog the screen offers, in mm, and the feed in mm/min; the server still holds every jog to `jog_max_mm` and `jog_max_feed`. */
    val JOG_STEPS_MM: List<Double> = listOf(0.1, 1.0, 10.0)
    const val JOG_FEED = 600.0

    /** The test fire: a short pulse at low power (1 % is the default top of the server, `test_fire_max_pct`; it refuses it with the enclosure open). */
    const val FIRE_POWER_PCT = 1.0
    const val FIRE_SECONDS = 0.2

    /** Whether the machine of this plugin is moved by hand (CNC) or fired (laser) from the phone. */
    fun jogs(plugin: String): Boolean = plugin == "cnc"
    fun fires(plugin: String): Boolean = plugin == "laser"

    /** The answer of `POST .../hold`; null when it is not one. The beat is kept within what the server allows (100 to 2000 ms) and the longest time within 5 to 600 s. */
    fun parseTicket(text: String): HoldTicket? {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val hold = o.optString("hold", "")
        if (hold.isEmpty()) return null
        val beat = o.optLong("beat_ms", DEFAULT_BEAT_MS).coerceIn(100L, 2000L)
        val longest = o.optLong("max_s", DEFAULT_MAX_S).coerceIn(5L, 600L)
        return HoldTicket(hold, beat, longest)
    }

    /** How often the phone beats: twice in each window of the server, so one beat lost on the network does not end the hold. */
    fun beatEveryMs(ticket: HoldTicket): Long = (ticket.beatMs / 2).coerceAtLeast(50L)

    /** Whether the hold has lived as long as the server allows: the phone stops beating and lets it go (the server would end it anyway). */
    fun overdue(ticket: HoldTicket, startedMs: Long, nowMs: Long): Boolean = nowMs - startedMs >= ticket.maxS * 1000L

    /** The body of the request that asks for a hold: the person confirmed apart. */
    fun askBody(): String = JSONObject().put("confirm", true).toString()

    /** The body of a jog of one axis (`x`, `y` or `z`) by `distanceMm` (negative: the other way), naming the hold. */
    fun jogBody(axis: String, distanceMm: Double, feed: Double, hold: String): String =
        JSONObject().put("axis", axis).put("distance_mm", distanceMm).put("feed", feed).put("hold", hold).toString()

    /** The body of a test fire, naming the hold. */
    fun fireBody(powerPct: Double, seconds: Double, hold: String): String =
        JSONObject().put("power_pct", powerPct).put("seconds", seconds).put("hold", hold).toString()
}
