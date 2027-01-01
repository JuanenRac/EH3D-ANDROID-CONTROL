// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/ServerRecords.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what the server keeps and the phone shows: the revisions of the projects (withdraw and restore), the processes of the pick-and-place boards and the results of the laser
// material tests (read only), the outputs of a head node (the phone only switches them off) and the files of a Bambu Lab printer (list and download).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import es.electrohobby3d.eh3d.tr
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.words(key: String): String = opt(key) as? String ?: ""
private fun JSONObject.number(key: String): Double? = (opt(key) as? Number)?.toDouble()
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** One revision of a project. [withdrawnBy] is null while it is in force. */
data class Revision(val number: Long, val by: String, val at: Long, val withdrawnBy: String?)

data class SharedProject(val id: String, val name: String, val owner: String, val head: Long, val withdrawnCount: Int, val revisions: List<Revision>)

private fun sharedProject(p: JSONObject): SharedProject? {
    val id = p.words("id")
    if (id.isEmpty()) return null
    val revisions = p.optJSONArray("revisions").objects().mapNotNull { r ->
        val number = (r.opt("number") as? Number)?.toLong() ?: return@mapNotNull null
        Revision(number, r.words("by"), (r.opt("at") as? Number)?.toLong() ?: 0L, r.optJSONObject("withdrawn")?.words("by"))
    }.sortedByDescending { it.number }
    return SharedProject(id, p.words("name").ifEmpty { id }, p.words("owner"), (p.opt("head") as? Number)?.toLong() ?: 0L, (p.opt("withdrawn_count") as? Number)?.toInt() ?: 0, revisions)
}

/** The answer of `GET /projects` (a list), or null when it is not that answer. */
fun parseSharedProjects(text: String): List<SharedProject>? = runCatching { JSONArray(text) }.getOrNull()?.objects()?.mapNotNull(::sharedProject)

/** The answer of `GET /projects/{id}`, or null when it is not that answer. */
fun parseSharedProject(text: String): SharedProject? = runCatching { JSONObject(text) }.getOrNull()?.takeIf { it.optJSONArray("revisions") != null }?.let(::sharedProject)

/** Withdraw and restore are offered to the owner of the project and to an administrator, never to a login that only looks; the server decides again. */
fun mayWithdraw(project: SharedProject, user: String, operator: Boolean, admin: Boolean): Boolean = operator && (admin || (user.isNotEmpty() && user == project.owner))

/** A phase of a process: [state] is `pending`, `going` or `done`, and anything else is kept as the server said it. */
data class ProcessPhase(val name: String, val state: String, val tasks: List<String>)

data class BoardProcess(val id: String, val name: String, val job: String, val by: String, val phases: List<ProcessPhase>)

fun parseProcesses(text: String): List<BoardProcess>? {
    val list = runCatching { JSONObject(text) }.getOrNull()?.optJSONArray("processes") ?: return null
    return list.objects().filter { it.words("id").isNotEmpty() }.map { p ->
        val phases = p.optJSONArray("phases").objects().map { phase ->
            val tasks = phase.optJSONArray("tasks")
            ProcessPhase(phase.words("name"), phase.words("state"), if (tasks == null) emptyList() else (0 until tasks.length()).mapNotNull { tasks.opt(it) as? String })
        }
        BoardProcess(p.words("id"), p.words("name").ifEmpty { p.words("id") }, p.words("job"), p.words("by"), phases)
    }
}

/** One result of a material test. A number the server did not give stays null. */
data class MaterialTest(
    val id: String, val material: String, val kind: String, val thicknessMm: Double?, val powerPct: Double?, val speedMmMin: Double?, val passes: Long?,
    val intervalMm: Double?, val kerfMm: Double?, val machine: String, val note: String,
)

fun parseMaterialTests(text: String): List<MaterialTest>? {
    val list = runCatching { JSONObject(text) }.getOrNull()?.optJSONArray("tests") ?: return null
    return list.objects().filter { it.words("id").isNotEmpty() }.map { t ->
        MaterialTest(
            t.words("id"), t.words("material"), t.words("kind"), t.number("thickness_mm"), t.number("power_pct"), t.number("speed_mm_min"), t.number("passes")?.toLong(),
            t.number("interval_mm"), t.number("kerf_mm"), t.words("machine"), t.words("note"),
        )
    }
}

/** The actuators a head node can have (`/pnp/nodes/{id}/actuator`, 1 to 4). */
const val HEAD_ACTUATORS = 4

data class HeadActuator(val id: Int, val configured: Boolean, val percent: Int, val timedOut: Boolean)

/** What a head node says of its outputs; [dispenserPhase] is `idle`, `pulsing`, `retracting` or `priming`. */
data class HeadOutputs(val actuators: List<HeadActuator>, val dispenserConfigured: Boolean, val dispenserPhase: String)

/** Whether the power typed for an actuator of a head can be sent: a whole number from 1 to 100. */
fun headPowerValid(text: String): Boolean = (text.trim().toIntOrNull() ?: 0) in 1..100

/** What follows an actuator that the head switched off by itself because its time ran out. */
fun timedOutMark(timedOut: Boolean): String = if (timedOut) " ⏱" else ""

/** The phase of the dispenser of a head in words; a word that is not of the contract is shown as the head said it. */
fun dispenserPhaseText(phase: String): String = when (phase) {
    "idle" -> tr("en reposo")
    "pulsing" -> tr("dosificando")
    "retracting" -> tr("retrayendo")
    "priming" -> tr("cebando")
    else -> phase
}

/** What did not pass in the check of a head, or why it did not run, in words with the code of the node after them; what is not of the contract is shown as the head said it. */
fun headFailureText(code: String): String {
    val words = when (code) {
        "HEAD-T01" -> tr("el sensor en reposo lee un valor erróneo")
        "HEAD-T02" -> tr("la válvula no hace suficiente vacío")
        "HEAD-T03" -> tr("el vacío no cae al cerrar la válvula")
        "HEAD-T04" -> tr("hay una pieza bajo la boquilla")
        "HEAD-T05" -> tr("las luces no obedecen")
        "safe_state" -> return tr("el cabezal está en estado seguro")
        "busy" -> return tr("una boquilla está ocupada")
        "fault" -> return tr("una boquilla está en fallo")
        "stopped" -> return tr("una parada la cortó a medias")
        else -> return code
    }
    return "$words ($code)"
}

/** How many files of a printer the list does not show. */
fun skippedMark(skipped: Long): String = "⚠ +$skipped"

fun parseHeadOutputs(text: String): HeadOutputs? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    val list = root.optJSONArray("actuators") ?: return null
    val dispenser = root.optJSONObject("dispenser") ?: return null
    val actuators = list.objects().mapNotNull { a ->
        val id = (a.opt("id") as? Number)?.toInt() ?: return@mapNotNull null
        val percent = (a.opt("percent") as? Number)?.toInt() ?: return@mapNotNull null
        HeadActuator(id, a.opt("configured") == true, percent, a.opt("timed_out") == true)
    }
    return HeadOutputs(actuators, dispenser.opt("configured") == true, dispenser.words("phase"))
}

/**
 * What a person may switch on at a head from the phone. The server takes it only while its switch `pnp_head_phone_outputs` is on (off by default) and after the password
 * of the login has been typed again; see `Eh3dApi.headSwitchOn`. The check of the head opens its valves, so it counts as switching on.
 */
sealed class HeadOn(val route: String, val body: String?) {
    class Actuator(val id: Int, val percent: Int) : HeadOn("actuator", JSONObject().put("actuator", id).put("percent", percent).toString())
    object Pulse : HeadOn("dispenser", JSONObject().put("action", "pulse").toString())
    object Prime : HeadOn("dispenser", JSONObject().put("action", "prime").toString())
    object Check : HeadOn("selftest", null)
}

/** The answer of the check of a head: passed only when the node says so; [failed] holds the codes of what did not pass, or why it did not run. */
data class HeadCheck(val passed: Boolean, val failed: List<String>)

fun parseHeadCheck(text: String): HeadCheck? {
    val check = runCatching { JSONObject(text).optJSONObject("selftest") }.getOrNull() ?: return null
    val ok = check.opt("ok") as? Boolean ?: return null
    val ran = check.opt("ran") == true
    val nozzles = check.optJSONArray("checks")?.objects().orEmpty().filter { it.opt("ok") != true }.map { it.words("code") }.filter { it.isNotEmpty() }
    // the lights are not one of the nozzles: their code comes apart
    val failed = nozzles + listOf(check.words("lights_code")).filter { check.opt("lights_ok") == false && it.isNotEmpty() && it != "none" }
    val passed = ok && ran && failed.isEmpty()
    return HeadCheck(passed, if (passed || failed.isNotEmpty()) failed else listOf(check.words("why")).filter { it.isNotEmpty() })
}

/** The orders of switching off and stopping: sent at once, with no password and no question. */
object HeadOff {
    fun actuator(id: Int): String = JSONObject().put("actuator", id).put("percent", 0).toString()
    fun dispenser(): String = JSONObject().put("action", "stop").toString()
}

data class PrinterFile(val name: String, val bytes: Long)

data class PrinterFiles(val files: List<PrinterFile>, val skipped: Long, val maxBytes: Long)

fun parsePrinterFiles(text: String): PrinterFiles? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    val list = root.optJSONArray("files") ?: return null
    val files = list.objects().filter { it.words("name").isNotEmpty() }.map { PrinterFile(it.words("name"), (it.opt("bytes") as? Number)?.toLong() ?: 0L) }
    return PrinterFiles(files, (root.opt("skipped") as? Number)?.toLong() ?: 0L, (root.opt("max_bytes") as? Number)?.toLong() ?: 0L)
}

/** The largest file that is read when the server did not say its own limit. */
const val PRINTER_FILE_FALLBACK_MAX = 1024L * 1024L * 1024L

private const val NAME_MAX = 100

/** A name from the printer is text of an unknown origin: only its last part is offered, without the characters a file system refuses, never empty and never a path. */
fun safeFileName(name: String): String {
    val last = name.substringAfterLast('/').substringAfterLast('\\')
    val clean = last.filter { !it.isISOControl() && it !in ":*?\"<>|" }.trim().trim('.').trim()
    if (clean.isEmpty()) return "printer.3mf"
    if (clean.length <= NAME_MAX) return clean
    val end = clean.substringAfterLast('.', "").let { if (it.isNotEmpty() && it.length < 10) ".$it" else "" }
    return clean.take(NAME_MAX - end.length) + end
}
