// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Schedules.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the jobs scheduled for a time of day (`/work/schedules` of EH3D-SERVER): the phone lists them and can take one away. It never makes one and never starts one: at its time the
// server only puts the job in the queue, held. The iPhone app has the same rules (Sources/Eh3dCore/Schedules.swift) and both walk the same file of cases.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

val SCHEDULE_STATES = listOf("pending", "firing", "queued", "missed", "failed")

/** One scheduled job. [atS] is in seconds since 1970; [reason] says why nothing was queued (`late`, `interrupted`, `owner` or the code of a refusal). */
data class ScheduledJob(val id: String, val machine: String, val name: String, val by: String, val atS: Long, val state: String, val reason: String, val job: String)

/** [enabled] false: scheduled jobs are switched off in the server, so none of the waiting ones will be queued. */
data class ScheduleList(val enabled: Boolean, val items: List<ScheduledJob>)

/** The answer of `GET /work/schedules`, or null when it is not that. One without an id cannot be taken away and is left out; a state this version does not know is `unknown`. */
fun parseSchedules(text: String): ScheduleList? = runCatching {
    val root = JSONObject(text)
    val list = root.getJSONArray("items")
    val items = (0 until list.length()).mapNotNull { index ->
        val entry = list.optJSONObject(index) ?: return@mapNotNull null
        fun word(key: String) = cleanPrinterText((entry.opt(key) as? String).orEmpty())
        val id = (entry.opt("id") as? String).orEmpty()
        if (id.isEmpty()) return@mapNotNull null
        val state = word("state")
        ScheduledJob(id, word("machine"), word("name"), word("by"), (entry.opt("at") as? Number)?.toLong() ?: 0L, if (state in SCHEDULE_STATES) state else "unknown", word("reason"), word("job"))
    }
    ScheduleList(root.opt("enabled") == true, items)
}.getOrNull()

/** Taking one away is offered to an operator, and not while its job is being made; the server decides again. */
fun mayRemoveSchedule(operator: Boolean, item: ScheduledJob): Boolean = operator && item.state != "firing"

/** The state as the key of the tables of languages. */
fun scheduleStateSentence(state: String): String = when (state) {
    "pending" -> "Esperando su hora"
    "firing" -> "Poniéndose en la cola"
    "queued" -> "En la cola, retenido"
    "missed" -> "Se perdió su hora"
    "failed" -> "No se pudo poner en la cola"
    else -> "desconocido"
}

/** Why nothing was queued, as the key of the tables of languages; null when [reason] is a code of the server, which has its own sentence. */
fun scheduleReasonSentence(reason: String): String? = when (reason) {
    "late" -> "Su hora pasó sin que el servidor pudiera ponerlo en la cola."
    "interrupted" -> "El servidor se paró mientras lo ponía en la cola."
    "owner" -> "Quien lo programó ya no puede preparar trabajos."
    else -> null
}
