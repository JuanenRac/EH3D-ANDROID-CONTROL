// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Stop.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what happened to a stop after the button was pressed, as the `outcome` of the server says it: only `stopped` is a confirmed stop; the fleet only adds that a machine still works.
// Pure rules with no clock or screen in them, so they are tested; the iPhone app has the same rules and both read the same test cases.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import es.electrohobby3d.eh3d.tr
import es.electrohobby3d.eh3d.trf
import org.json.JSONException
import org.json.JSONObject

/** What the server says of one stop: `stopped` (read back), `idle` (nothing to stop, nothing sent), sent and not confirmed, or one of the ways in which it did not arrive or may not have. */
enum class StopKind { Stopped, Idle, Sent, NoAnswer, Refused, NotReached }

data class StopAnswer(val kind: StopKind, val evidence: String = "", val detail: String = "") {
    /** The stop did not arrive or may not have: the person has to use the button of the machine. */
    val failed: Boolean get() = kind == StopKind.NoAnswer || kind == StopKind.Refused || kind == StopKind.NotReached
}

/**
 * The answer of a stop of one machine. `outcome` decides; the older `stopped` is never read. An outcome this app does not know is read as a failure. A server without `outcome` confirms nothing: the
 * stop is sent, unless it says that the controller or the printer was not reached.
 */
fun parseStopAnswer(text: String): StopAnswer {
    val json = try { JSONObject(text) } catch (_: JSONException) { return StopAnswer(StopKind.Sent) }
    fun word(from: JSONObject, key: String) = if (from.isNull(key)) "" else from.optString(key).take(200)
    if (!json.has("outcome")) {
        val controller = json.optJSONObject("controller")
        return when {
            controller?.opt("sent") == false -> StopAnswer(StopKind.NotReached, detail = word(controller, "detail"))
            json.opt("printer_reached") == false -> StopAnswer(StopKind.NotReached, detail = word(json, "why"))
            else -> StopAnswer(StopKind.Sent)
        }
    }
    val kind = when (json.optString("outcome")) {
        "stopped" -> StopKind.Stopped
        "idle" -> StopKind.Idle
        "asked" -> StopKind.Sent
        "no_answer" -> StopKind.NoAnswer
        "refused" -> StopKind.Refused
        else -> StopKind.NotReached
    }
    return StopAnswer(kind, word(json, "evidence"), word(json, "detail").ifEmpty { word(json, "why") })
}

/** The red line of a stop that did not arrive or may not have; null when there is nothing to warn of. */
fun stopLostText(machineName: String, answer: StopAnswer): String? {
    val text = when (answer.kind) {
        StopKind.NotReached -> trf("PARADA NO ENTREGADA: la parada de emergencia de %s no ha llegado al controlador de la máquina. Puede seguir moviéndose o disparando: use la parada física de la máquina o córtele la corriente.", machineName)
        StopKind.NoAnswer -> trf("PARADA SIN RESPUESTA: la parada de %s puede no haber llegado a la máquina. Use la parada física de la máquina.", machineName)
        StopKind.Refused -> trf("PARADA NO ADMITIDA: el servidor no puede parar %s. Use la parada física de la máquina.", machineName)
        else -> return null
    }
    return if (answer.detail.isEmpty()) text else "$text (${answer.detail})"
}

/** The red line of a stop whose request failed: with no answer, an error of the server, another service on that address or a session that ended, the machine may still move. */
fun stopFailureLine(machineName: String, status: Int, unauthorized: Boolean, code: String): String? =
    if (unauthorized || status == 0 || status >= 500 || code == "bad_json") stopLostText(machineName, StopAnswer(StopKind.NoAnswer)) else null

/** How long a stop may take with no answer before the screen says so. */
const val SLOW_STOP_MS = 3_000L

/** The line of a stop that has had no answer for a while. */
fun slowStopText(machineName: String): String = trf("PARADA AÚN SIN RESPUESTA: %s no ha contestado. No espere: use ya la parada física de la máquina.", machineName)

/** Why the printer was not restarted when the latch was released, when the answer of the release says so; null otherwise. */
fun printerNotReset(text: String): String? {
    val json = try { JSONObject(text) } catch (_: JSONException) { return null }
    if (json.opt("printer_reset") != false) return null
    return (if (json.isNull("why")) "" else json.optString("why")).take(200)
}

/** What the screen says of a note of a stop. */
fun stopNoteText(note: StopNote): String = when (note.outcome) {
    StopOutcome.Sent -> trf("Parada enviada a %s, sin confirmar: mire la máquina.", note.machineName)
    StopOutcome.Confirmed ->
        if (note.evidence == "simulator") trf("Parada confirmada en la simulación: %s. No se ha confirmado en ninguna máquina real.", note.machineName)
        else trf("Parada confirmada: %s ya no trabaja.", note.machineName)
    StopOutcome.StillWorking -> trf("%s sigue trabajando. Use la parada física de la máquina.", note.machineName)
    StopOutcome.Idle -> trf("%s: el servidor no tenía nada que parar y no ha enviado ninguna orden.", note.machineName)
}

enum class StopOutcome { Sent, Confirmed, StillWorking, Idle }

/** The note of an answer that is no failure. */
fun noteOfStop(machineId: String, machineName: String, atMs: Long, answer: StopAnswer): StopNote = StopNote(
    machineId, machineName, atMs,
    when (answer.kind) { StopKind.Stopped -> StopOutcome.Confirmed; StopKind.Idle -> StopOutcome.Idle; else -> StopOutcome.Sent },
    evidence = answer.evidence,
)

/** A stop that was sent to the server: the machine, when (milliseconds of a steady clock), what the fleet has said since and, once confirmed, when. */
data class StopNote(val machineId: String, val machineName: String, val atMs: Long, val outcome: StopOutcome = StopOutcome.Sent, val resolvedMs: Long? = null, val evidence: String = "")

/** What the fleet says of a machine after a stop that is not confirmed: it still works, or nothing more is known. A machine that looks free, or that left the fleet, confirms nothing. */
fun stopOutcome(machine: FleetMachine?, looked: Boolean): StopOutcome =
    if (looked && machine != null && (machine.job != null || machine.state != "idle")) StopOutcome.StillWorking else StopOutcome.Sent

/**
 * The notes after a look at the fleet that was asked for at [askedMs]: only a look asked for after a stop counts for it. A note that is confirmed by the server, or that had nothing to stop, stays
 * [keepMs] on screen and goes; the others stay until the person closes them. A machine that still shows its job within [graceMs] of the stop is given that time to end it before the note says it still works.
 */
fun followStops(notes: List<StopNote>, fleet: Fleet, askedMs: Long, nowMs: Long, keepMs: Long = 8_000, graceMs: Long = 3_000): List<StopNote> = notes.mapNotNull { n ->
    val settled = n.outcome == StopOutcome.Confirmed || n.outcome == StopOutcome.Idle
    val seen = if (!settled && n.atMs <= askedMs) stopOutcome(fleet.machine(n.machineId), true) else n.outcome
    val outcome = if (seen == StopOutcome.StillWorking && nowMs - n.atMs < graceMs) StopOutcome.Sent else seen
    val resolved = if (settled) n.resolvedMs ?: nowMs else null
    if (resolved != null && nowMs - resolved > keepMs) null else n.copy(outcome = outcome, resolvedMs = resolved)
}

/** A stop that the server refused because the session had ended (401), kept in memory only until the person signs in again. */
data class PendingStop(val machineId: String, val atMs: Long, val origin: String = "")

/** The stops to send again after signing in: only those of the same server and no older than [maxAgeMs], so a late sign-in never stops a job that was started afterwards, nor a machine of another server. */
fun stopsToResend(pending: List<PendingStop>, nowMs: Long, maxAgeMs: Long = 120_000, origin: String = ""): List<String> =
    pending.filter { it.origin == origin && nowMs - it.atMs in 0..maxAgeMs }.map { it.machineId }.distinct()
