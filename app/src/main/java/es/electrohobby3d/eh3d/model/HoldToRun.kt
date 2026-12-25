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

/**
 * The settings of the hold-to-run of this phone: the three steps of a jog (mm), its feed (mm/min) and the power (%) and length (s) of a test fire. The defaults are
 * 0.1 / 1 / 10 mm, 600 mm/min and 1 % for 0.2 s; the server still holds every jog and every fire to its own tops (`jog_max_mm`, `jog_max_feed`, `test_fire_max_pct`).
 */
data class HoldSettings(
    val stepsMm: List<Double> = listOf(0.1, 1.0, 10.0),
    val feed: Double = 600.0,
    val firePct: Double = 1.0,
    val fireSeconds: Double = 0.2,
) {
    /** Whether every value is inside its range: three steps of 0.001 to 1000 mm, a feed of 1 to 30000 mm/min, a power of 0.1 to 100 % and 0.01 to 10 s. */
    fun valid(): Boolean =
        stepsMm.size == 3 && stepsMm.all { it.isFinite() && it in 0.001..1000.0 } &&
            feed.isFinite() && feed in 1.0..30000.0 && firePct.isFinite() && firePct in 0.1..100.0 && fireSeconds.isFinite() && fireSeconds in 0.01..10.0

    /** The steps as the person writes them: `0.1, 1, 10`. */
    fun stepsText(): String = stepsMm.joinToString(", ") { number(it) }

    companion object {
        const val KEY_STEPS = "hold_jog_steps_mm"
        const val KEY_FEED = "hold_jog_feed"
        const val KEY_FIRE_PCT = "hold_fire_pct"
        const val KEY_FIRE_SECONDS = "hold_fire_seconds"

        /** A number as it is shown: no `.0` at the end of a whole one. */
        fun number(v: Double): String = if (v == Math.floor(v) && kotlin.math.abs(v) < 1e9) v.toLong().toString() else v.toString()

        /** A number the person wrote, with a point or a comma as the decimal mark; null when it is not one. */
        fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

        /** Three steps written with `;`, spaces or `, ` between them (a lone comma inside a number is its decimal mark: `0,1; 1; 10`). */
        fun parseSteps(text: String): List<Double>? {
            val parts = if (text.contains(';')) text.split(';') else text.split(Regex(",\\s+|\\s+"))
            val values = parts.map { it.trim() }.filter { it.isNotEmpty() }.map { parseNumber(it) ?: return null }
            return values.takeIf { it.size == 3 }
        }

        /** The settings the person wrote, or null when one of them is not a number or is out of its range. */
        fun of(steps: String, feed: String, firePct: String, fireSeconds: String): HoldSettings? {
            val s = HoldSettings(
                parseSteps(steps) ?: return null,
                parseNumber(feed) ?: return null,
                parseNumber(firePct) ?: return null,
                parseNumber(fireSeconds) ?: return null,
            )
            return s.takeIf { it.valid() }
        }

        /** The settings kept on the phone; a value that is missing or not valid takes its default. */
        fun read(get: (String) -> String?): HoldSettings {
            val d = HoldSettings()
            val kept = HoldSettings(
                get(KEY_STEPS)?.let { parseSteps(it) } ?: d.stepsMm,
                get(KEY_FEED)?.let { parseNumber(it) } ?: d.feed,
                get(KEY_FIRE_PCT)?.let { parseNumber(it) } ?: d.firePct,
                get(KEY_FIRE_SECONDS)?.let { parseNumber(it) } ?: d.fireSeconds,
            )
            return if (kept.valid()) kept else d
        }

        /** The pairs to keep on the phone. */
        fun pairs(s: HoldSettings): List<Pair<String, String>> = listOf(
            KEY_STEPS to s.stepsMm.joinToString("; ") { number(it) },
            KEY_FEED to number(s.feed),
            KEY_FIRE_PCT to number(s.firePct),
            KEY_FIRE_SECONDS to number(s.fireSeconds),
        )
    }
}

object HoldToRun {
    /** The plugins whose machine moves by hand from the phone, and with which route. */
    const val JOG_ROUTE = "jog"
    const val FIRE_ROUTE = "laser/test-fire"

    /** The beat of the server when the answer does not say it (`phone_deadman_ms`, 500 by default), and the bounds the server allows. */
    const val DEFAULT_BEAT_MS = 500L
    const val DEFAULT_MAX_S = 60L

    /** The steps of a jog the screen offers by default, in mm, and the feed in mm/min (settings of the app, [HoldSettings]); the server still holds every jog to `jog_max_mm` and `jog_max_feed`. */
    val JOG_STEPS_MM: List<Double> = HoldSettings().stepsMm
    val JOG_FEED: Double = HoldSettings().feed

    /** The test fire by default: a short pulse at low power (1 % is the default top of the server, `test_fire_max_pct`; it refuses it with the enclosure open). */
    val FIRE_POWER_PCT: Double = HoldSettings().firePct
    val FIRE_SECONDS: Double = HoldSettings().fireSeconds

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

    /** The answer of `GET /auth/motion-unlock`: false only when the server says that moving by hand is switched off (`hand_motion_enabled`); a server that does not say has no such switch. */
    fun parseEnabled(text: String): Boolean = runCatching { JSONObject(text).opt("enabled") }.getOrNull() != false

    /** The body of the request that asks for a hold: the person confirmed apart. */
    fun askBody(): String = JSONObject().put("confirm", true).toString()

    /** The body of a jog of one axis (`x`, `y` or `z`) by `distanceMm` (negative: the other way), naming the hold. */
    fun jogBody(axis: String, distanceMm: Double, feed: Double, hold: String): String =
        JSONObject().put("axis", axis).put("distance_mm", distanceMm).put("feed", feed).put("hold", hold).toString()

    /** The body of a test fire, naming the hold. */
    fun fireBody(powerPct: Double, seconds: Double, hold: String): String =
        JSONObject().put("power_pct", powerPct).put("seconds", seconds).put("hold", hold).toString()
}
