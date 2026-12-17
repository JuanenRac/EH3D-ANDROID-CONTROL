// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/LaserAdjust.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the live adjustment of a laser job that runs or is held (`POST /work/machines/{id}/laser/adjust`, docs/MACHINE_PLUGINS.md and docs/CLIENT_SYNC.md of EH3D-SERVER): what the
// machine says about it (`detail.live_adjust`), the whole percents a person may type and the answer. The bounds are the ones the server gives and nothing is sent outside them; the server decides in
// the end (`422 laser_adjust_limit`). The phone has a ceiling of its own that is lower than the server's: it never asks for more power than was planned (100 %) nor for a slower head (100 %), because
// both burn more; raising the power or slowing the head is done in EH3D-STUDIO. The iPhone app has the same rules (LaserAdjust.swift). Simulator only: nothing was tried on a laser.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONException
import org.json.JSONObject

/** The lowest and the highest whole percent of one value. */
data class AdjustBound(val min: Int, val max: Int)

/**
 * What a laser machine says about adjusting the job that runs on it: [enabled] is `laser_live_adjust` in server.cfg; [job], [powerPct] and [speedPct] are the active job and what it is set to now;
 * [power] and [speed] are the bounds in force (null when there is no job or the server did not say).
 */
data class LiveAdjust(val enabled: Boolean, val job: String, val powerPct: Int?, val speedPct: Int?, val power: AdjustBound?, val speed: AdjustBound?) {
    /** The phone offers the adjustment only while the server has it on and a job is active. */
    val offered: Boolean get() = enabled && job.isNotEmpty() && (power != null || speed != null)

    companion object {
        const val FLOOR = 10
        const val CEIL = 200

        /** The ceiling the phone keeps for itself: the power as planned and the speed as planned, never more power or a slower head. */
        const val PHONE_POWER_MAX = 100
        const val PHONE_SPEED_MIN = 100

        private fun bound(value: JSONObject?): AdjustBound? {
            if (value == null) return null
            val min = (value.opt("min") as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: return null
            val max = (value.opt("max") as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: return null
            if (min > max) return null
            val low = Math.ceil(min).toInt().coerceAtLeast(FLOOR)
            val high = Math.floor(max).toInt().coerceAtMost(CEIL)
            return if (low > high) null else AdjustBound(low, high)
        }

        private fun whole(value: Any?): Int? = (value as? Number)?.toDouble()?.takeIf { it.isFinite() }?.let { Math.round(it).toInt() }

        /** `detail.live_adjust` of a machine; null when the machine says nothing about it (a server from before the adjustment). */
        fun from(detail: JSONObject?): LiveAdjust? {
            val live = detail?.optJSONObject("live_adjust") ?: return null
            val bounds = live.optJSONObject("bounds")
            val now = live.optJSONObject("now")
            return LiveAdjust(
                enabled = live.opt("enabled") == true, job = (live.opt("job") as? String).orEmpty(),
                powerPct = whole(now?.opt("power_pct")), speedPct = whole(now?.opt("speed_pct")),
                power = bound(bounds?.optJSONObject("power_pct")), speed = bound(bounds?.optJSONObject("speed_pct")),
            )
        }

        /** A whole percent as a person typed it (digits only), else null. */
        fun percent(text: String): Int? {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.length > 3 || !trimmed.all { it in '0'..'9' }) return null
            return trimmed.toInt()
        }

        /** What the answer of the server says was applied: the job, the two percents now in force and where. A text that is not an adjustment is null. */
        fun parseAnswer(text: String): Adjusted? {
            val root = try { JSONObject(text) } catch (e: JSONException) { return null }
            val job = root.opt("job") as? String ?: return null
            return Adjusted(job, whole(root.opt("power_pct")), whole(root.opt("speed_pct")), root.opt("applied_to") as? String ?: "")
        }
    }
}

/** What the server answered to an adjustment. */
data class Adjusted(val job: String, val powerPct: Int?, val speedPct: Int?, val appliedTo: String)

/** What became of the percents a person typed. */
sealed class AdjustCheck {
    /** Both texts are empty. */
    object Empty : AdjustCheck()

    /** One of the values is not a whole number, or is below or above what is allowed ([field] is `power` or `speed`). */
    data class Refused(val field: String, val problem: String) : AdjustCheck()

    /** The body to send: only the values a person typed. */
    data class Ready(val body: String) : AdjustCheck()
}

/** Checks what a person typed against the bounds the server gave and the ceiling of the phone; nothing outside them is ever sent. */
fun checkAdjust(powerText: String, speedText: String, live: LiveAdjust): AdjustCheck {
    val wantsPower = powerText.isNotBlank()
    val wantsSpeed = speedText.isNotBlank()
    if (!wantsPower && !wantsSpeed) return AdjustCheck.Empty
    val body = JSONObject()
    if (wantsPower) {
        val bound = live.power ?: return AdjustCheck.Refused("power", "no_bounds")
        val value = LiveAdjust.percent(powerText) ?: return AdjustCheck.Refused("power", "not_whole")
        if (value < bound.min) return AdjustCheck.Refused("power", "below")
        if (value > bound.max.coerceAtMost(LiveAdjust.PHONE_POWER_MAX)) return AdjustCheck.Refused("power", "above")
        body.put("power_pct", value)
    }
    if (wantsSpeed) {
        val bound = live.speed ?: return AdjustCheck.Refused("speed", "no_bounds")
        val value = LiveAdjust.percent(speedText) ?: return AdjustCheck.Refused("speed", "not_whole")
        if (value < bound.min.coerceAtLeast(LiveAdjust.PHONE_SPEED_MIN)) return AdjustCheck.Refused("speed", "below")
        if (value > bound.max) return AdjustCheck.Refused("speed", "above")
        body.put("speed_pct", value)
    }
    return AdjustCheck.Ready(body.toString())
}
