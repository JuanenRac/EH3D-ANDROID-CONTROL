// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Bambu.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

/**
 * The few orders a machine of the plugin `bambu` takes (docs/MACHINE_PLUGINS.md of EH3D-SERVER): light, part fan, a temperature held for a time, pause and stop. A group exists only when the machine
 * names it in `detail.open_groups`; every order goes with `confirm: true` and the server decides in the end. What is missing is closed: no group, a ceiling of zero.
 */
data class BambuOrders(val lightFan: Boolean = false, val temperature: Boolean = false, val printControl: Boolean = false, val nozzleMaxC: Int = 0, val bedMaxC: Int = 0, val heatMaxS: Int = 0) {
    val any: Boolean get() = lightFan || temperature || printControl

    companion object {
        fun from(detail: JSONObject?): BambuOrders {
            val list = detail?.optJSONArray("open_groups")
            val open = if (list == null) emptySet() else (0 until list.length()).map { list.optString(it) }.toSet()
            val limits = detail?.optJSONObject("limits")
            fun whole(key: String): Int = ((limits?.opt(key) as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            return BambuOrders("light_fan" in open, "temperature" in open, "print_control" in open, whole("nozzle_max_c"), whole("bed_max_c"), whole("heat_max_s"))
        }

        /** A whole number from [min] to [max] as a person typed it, else null. */
        fun wholeWithin(text: String, min: Int, max: Int): Int? {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.length > 6 || !trimmed.all { it in '0'..'9' }) return null
            return trimmed.toInt().takeIf { it in min..max }
        }

        fun lightBody(on: Boolean): String = JSONObject().put("mode", if (on) "on" else "off").put("confirm", true).toString()

        fun fanBody(percent: Int): String = JSONObject().put("percent", percent).put("confirm", true).toString()

        /** A target of 0 switches the heater off; the time is not sent then. */
        fun temperatureBody(heater: String, targetC: Int, seconds: Int): String {
            val body = JSONObject().put("heater", heater).put("target_c", targetC).put("confirm", true)
            if (targetC != 0) body.put("seconds", seconds)
            return body.toString()
        }

        fun printBody(action: String): String = JSONObject().put("action", action).put("confirm", true).toString()
    }
}
