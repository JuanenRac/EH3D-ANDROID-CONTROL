// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/CncPosition.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - where a CNC machine of the server is (`GET /work/machines/{id}/position`), read only: the phone shows it and has no way to move anything through it. What the machine did not say is
// null, never zero, and a text is cleaned like the texts of the printers. The same rules as the position card of EH3D-STUDIO; the iPhone app has the same file (CncPosition.swift).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

/** A point of the machine in millimetres; an axis the machine did not say is null. */
data class Xyz(val x: Double?, val y: Double?, val z: Double?)

/** The position of a CNC machine in its own coordinates and in those of the work, with its state, the speed of the spindle and the overrides in percent. */
data class CncPosition(
    val machine: Xyz, val work: Xyz, val state: String, val spindleRpm: Double?,
    val feedPct: Double?, val rapidPct: Double?, val spindlePct: Double?, val latched: Boolean,
) {
    companion object {
        private fun number(value: Any?): Double? = (value as? Number)?.toDouble()?.takeIf { it.isFinite() }

        private fun point(value: JSONObject?): Xyz = Xyz(number(value?.opt("x")), number(value?.opt("y")), number(value?.opt("z")))

        /** The answer of the server, or null when it is not an object with `machine_mm` (the answer is then said to be unreadable). */
        fun parse(text: String): CncPosition? {
            val root = try { JSONObject(text) } catch (e: JSONException) { return null }
            val machine = root.optJSONObject("machine_mm") ?: return null
            val overrides = root.optJSONObject("overrides")
            return CncPosition(
                machine = point(machine), work = point(root.optJSONObject("work_mm")), state = cleanPrinterText(root.opt("state") as? String ?: ""),
                spindleRpm = number(root.opt("spindle_rpm")), feedPct = number(overrides?.opt("feed_pct")), rapidPct = number(overrides?.opt("rapid_pct")),
                spindlePct = number(overrides?.opt("spindle_pct")), latched = root.opt("latched") == true,
            )
        }

        /** A coordinate with three decimals, or a dash when the machine did not say it. */
        fun mm(value: Double?): String = if (value == null) "-" else String.format(Locale.ROOT, "%.3f", value)

        /** A whole percentage or speed, or a dash. */
        fun whole(value: Double?): String = if (value == null) "-" else Math.round(value).toString()
    }
}
