// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/WorkChecks.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what a person has to know of a job of a CAM, CNC or board station before trusting it: a program that was not compared with the travel of the machine (`travel_check` is
// `off` or `partial`) and a check of a board that asked for rules looser than the ones of the machine (`rules_looser`), so a `pass` is only a pass by the rules of the request. Read from the view
// of `GET /work/jobs/{id}`. Pure rules with no screen in them, so they are tested; the iPhone app has the same rules.
package es.electrohobby3d.eh3d.model

import es.electrohobby3d.eh3d.tr
import es.electrohobby3d.eh3d.trf
import org.json.JSONException
import org.json.JSONObject

/** [travel] is empty (nothing to say), `off` or `partial`; [looser] are the names of the loosened rules; [passed] is true when the verdict is `pass`. */
data class WorkCheck(val travel: String = "", val looser: List<String> = emptyList(), val passed: Boolean = false) {
    val warns: Boolean get() = travel.isNotEmpty() || looser.isNotEmpty()
}

object WorkChecks {
    /** The plugins whose jobs carry one of the two answers. */
    private val PLUGINS: Set<String> = setOf("cam", "cnc", "pcb", "gerber")

    /** The plugins that check a board: their finished check is still worth reading. */
    private val BOARD_PLUGINS: Set<String> = setOf("pcb", "gerber")

    /** As many active jobs as the card of a machine shows. */
    private const val SHOWN = 5

    /** The check of a job from the text of `GET /work/jobs/{id}`, or null when the text is not one. A travel word that is not known is read as `partial`: it is not `on`. */
    fun parse(text: String): WorkCheck? = try {
        val job = JSONObject(text)
        val view = job.optJSONObject("view")
        if (view == null) WorkCheck() else {
            val travel = when (val word = view.optString("travel_check")) { "", "on" -> ""; "off" -> word; else -> "partial" }
            val rules = view.optJSONArray("rules_looser")
            WorkCheck(travel, (0 until (rules?.length() ?: 0)).map { rules!!.optString(it) }.filter { it.isNotEmpty() }, view.optString("verdict") == "pass")
        }
    } catch (_: JSONException) { null }

    /** The last finished check of a board station, or null; the list of the server has the newest first. */
    fun lastCheck(jobs: List<WorkJob>, machineId: String): WorkJob? = jobs.firstOrNull { it.machine == machineId && it.state == "done" && it.plugin in BOARD_PLUGINS }

    /** The jobs of a machine whose view is worth asking for: the active ones the card shows and the last finished check of a board. */
    fun wanted(jobs: List<WorkJob>, machineId: String): List<WorkJob> =
        MachineSafety.activeJobs(jobs, machineId).take(SHOWN).filter { it.plugin in PLUGINS } + listOfNotNull(lastCheck(jobs, machineId))

    /** The warnings of a check in the words of the screen; empty when there is nothing to say. */
    fun lines(check: WorkCheck): List<String> {
        val out = ArrayList<String>()
        if (check.travel == "off") out.add(tr("Programa hecho sin recorrido configurado en la máquina: no se ha comprobado que quepa en X ni en Y."))
        if (check.travel == "partial") out.add(tr("La máquina no tiene configurados los dos recorridos: no se ha comprobado que el programa quepa en los dos ejes."))
        if (check.looser.isNotEmpty()) {
            val names = check.looser.joinToString(", ")
            out.add(if (check.passed) trf("Aprobada solo según las reglas de la petición, menos exigentes que las de la máquina: %s", names) else trf("La petición puso reglas menos exigentes que las de la máquina: %s", names))
        }
        return out
    }
}
