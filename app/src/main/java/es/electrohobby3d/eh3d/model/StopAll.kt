// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/StopAll.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the report of the stop of every machine (`POST /stop-all`): how each machine ended, as the server says it. Nothing is called stopped unless the server says `stopped`,
// and an outcome this app does not know is read as a failure. Pure rules with no screen in them, so they are tested; the iPhone app has the same rules.
package es.electrohobby3d.eh3d.model

import es.electrohobby3d.eh3d.tr
import org.json.JSONException
import org.json.JSONObject

/** One machine of the report. */
data class MachineStop(val id: String, val name: String, val outcome: String, val evidence: String, val detail: String) {
    /** True when the person has nothing to do about this machine: it ended, or the server had no work on it. */
    val fine: Boolean get() = outcome == "stopped" || outcome == "idle"
}

data class StopAllReport(val machines: List<MachineStop>) {
    val needsAttention: Boolean get() = machines.any { !it.fine }
}

private val OUTCOMES = setOf("stopped", "idle", "asked", "not_reached", "refused", "error", "no_answer")

/** The report of the server, or null when the text is not one. */
fun parseStopAll(text: String): StopAllReport? = try {
    val list = JSONObject(text).getJSONArray("machines")
    StopAllReport((0 until list.length()).map { index ->
        val m = list.getJSONObject(index)
        val id = m.getString("id")
        val outcome = m.optString("outcome")
        MachineStop(id, m.optString("name").ifBlank { id }, if (outcome in OUTCOMES) outcome else "error", m.optString("evidence"), if (m.isNull("detail")) "" else m.optString("detail"))
    })
} catch (_: JSONException) { null }

/** What the screen says of one machine. */
fun stopWord(machine: MachineStop): String = when (machine.outcome) {
    "stopped" -> if (machine.evidence == "simulator") tr("Detenida (solo en la simulación)") else tr("Detenida (confirmado)")
    "idle" -> tr("Sin trabajo en marcha según el servidor")
    "asked" -> tr("Parada pedida, sin confirmar")
    "not_reached" -> tr("La orden NO ha llegado a la máquina")
    "refused" -> tr("El servidor no puede parar esta máquina")
    "no_answer" -> tr("Sin respuesta a tiempo")
    else -> tr("La parada ha fallado")
}
