// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/BambuState.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the state of a machine of the plugin `bambu` (`GET /work/machines/{id}/state`, document `eh3d.bambu.state/1`), read only. What the printer did not say stays null, never zero;
// a field of the wrong kind is dropped and a list is cut. The iPhone app has the same rules (Sources/Eh3dCore/BambuState.swift) and both walk the same file of cases.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONObject

const val BAMBU_STATE_SCHEMA = "eh3d.bambu.state/1"
/** The phone never asks again sooner than this, whatever the server says (the least interval of the server). */
const val BAMBU_MIN_WAIT_S = 5L
private const val MAX_ROWS = 32

data class BambuTray(val unit: Long, val slot: Long, val material: String, val remainPct: Double?, val active: Boolean)

/** [evidence] is `simulator`, `capture` or `network`; [linkError] is empty, `lost`, `untrusted`, `refused`, `certificate_changed` or `other`; [fresh] false: the server answered what it already had. */
data class BambuReading(
    val state: String, val health: String, val evidence: String, val fresh: Boolean, val ageS: Long?, val waitS: Long, val linkError: String,
    val temperatures: List<PrinterTemperature>, val jobName: String, val progressPct: Double?, val remainingS: Long?, val layer: Long?, val layers: Long?,
    val fanPartPct: Double?, val fanAuxPct: Double?, val fanChamberPct: Double?, val nozzleMm: Double?, val wifiDbm: Double?,
    val trays: List<BambuTray>, val alerts: List<PrinterAlert>,
)

private fun JSONObject.text(key: String): String = cleanPrinterText((opt(key) as? String).orEmpty())
private fun JSONObject.real(key: String): Double? = (opt(key) as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() }
private fun JSONObject.whole(key: String): Long? = real(key)?.takeIf { it >= 0 && it <= 1e12 && it == Math.floor(it) }?.toLong()
private fun JSONArray?.rows(): List<JSONObject> = if (this == null) emptyList() else (0 until minOf(length(), MAX_ROWS)).mapNotNull { optJSONObject(it) }

/** The answer of the state route, or null when it is not one the app understands. */
fun parseBambuReading(text: String): BambuReading? {
    val answer = runCatching { JSONObject(text) }.getOrNull() ?: return null
    val state = answer.optJSONObject("state") ?: return null
    if (state.opt("schema") != BAMBU_STATE_SCHEMA) return null
    val health = answer.text("health").takeIf { it in listOf("ok", "ended", "no_report", "source_error") } ?: "source_error"
    val sourceError = answer.optJSONObject("read")?.text("source_error").orEmpty()
    val linkError = when (sourceError) {
        "" -> ""
        "bambu-link-lost" -> "lost"
        "bambu-link-untrusted" -> "untrusted"
        "bambu-link-refused" -> "refused"
        "bambu-certificate-changed" -> "certificate_changed"
        else -> "other"
    }
    val job = state.optJSONObject("job")
    val fans = state.optJSONObject("fans")
    val ams = state.optJSONObject("ams")
    val active = ams?.optJSONObject("active_tray")
    val trays = ArrayList<BambuTray>()
    for (unit in ams?.optJSONArray("units").rows()) {
        for (tray in unit.optJSONArray("trays").rows()) {
            val u = unit.whole("id")
            val s = tray.whole("id")
            if (u == null || s == null || trays.size >= MAX_ROWS) continue
            val inUse = active != null && active.opt("kind") == "slot" && active.whole("unit") == u && active.whole("slot") == s
            trays.add(BambuTray(u, s, tray.text("material"), tray.real("remain_pct"), inUse))
        }
    }
    val temperatures = state.optJSONArray("temperatures").rows()
        .filter { it.text("name") in PRINTER_TEMPERATURES }
        .map { PrinterTemperature(it.text("name"), it.real("current_c"), it.real("target_c")) }
    val alerts = state.optJSONArray("alerts").rows().filter { it.text("code").isNotEmpty() }
        .map { PrinterAlert(it.text("severity").takeIf { s -> s in listOf("error", "warning", "info") } ?: "warning", it.text("code"), "") }
    return BambuReading(
        state.text("state").takeIf { it in PRINTER_STATES } ?: "unknown", health, answer.text("evidence").ifEmpty { "unvalidated" }, answer.opt("fresh") == true,
        answer.whole("age_s"), maxOf(BAMBU_MIN_WAIT_S, answer.whole("next_read_in_s") ?: 0L), linkError,
        temperatures, job?.text("name").orEmpty(), job?.real("progress_pct"), job?.whole("remaining_s"), job?.whole("layer"), job?.whole("layers"),
        fans?.real("part_pct"), fans?.real("aux_pct"), fans?.real("chamber_pct"), state.real("nozzle_diameter_mm"), state.real("wifi_dbm"),
        trays, alerts,
    )
}

/** What is wrong with the reading, as the key of the tables of languages; null while the server says it is all right. */
fun bambuHealthSentence(health: String, linkError: String): String? = when {
    linkError == "lost" -> "Se perdió la conexión del servidor con la impresora."
    linkError == "untrusted" -> "El servidor no se fía del certificado de la impresora."
    linkError == "refused" -> "La impresora rechazó la conexión del servidor."
    linkError == "certificate_changed" -> "La impresora muestra otro certificado que el recordado."
    linkError == "other" || health == "source_error" -> "El servidor no puede leer la impresora."
    health == "no_report" -> "La impresora todavía no ha dicho nada."
    health == "ended" -> "La grabación ha terminado."
    else -> null
}
