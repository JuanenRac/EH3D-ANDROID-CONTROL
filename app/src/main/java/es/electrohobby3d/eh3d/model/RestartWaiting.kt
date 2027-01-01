// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/RestartWaiting.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - a restart of the server that waits for a person (`restart` of `GET /updates`, confirmed with `POST /updates/restart`). Pure rules; the iPhone app has the same ones.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONObject

data class RestartJob(val id: String, val machine: String, val name: String, val state: String)

/** [why] is `damaged` or `old`; [markJobs] and [markAgeS] are what the last word about the jobs said and how long ago; [jobsKnown] false: any job may be running. */
data class RestartWaiting(
    val id: String, val why: String, val markJobs: Long?, val markAgeS: Long?, val jobsKnown: Boolean, val jobs: List<RestartJob>, val loginsEnd: Boolean,
)

/** The restart that waits, or null when none does (or the answer says none). What the answer does not say counts for the worse: the jobs unknown, the logins ended. */
fun parseRestartWaiting(updatesAnswer: String): RestartWaiting? {
    val restart = runCatching { JSONObject(updatesAnswer).optJSONObject("restart") }.getOrNull() ?: return null
    val id = (restart.opt("id") as? String).orEmpty()
    if (id.isEmpty()) return null
    val discards = restart.optJSONObject("discards") ?: JSONObject()
    val list = discards.optJSONArray("jobs") ?: JSONArray()
    val jobs = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { job ->
        fun word(key: String) = (job.opt(key) as? String).orEmpty()
        if (word("id").isEmpty()) null else RestartJob(word("id"), word("machine"), word("name"), word("state"))
    }
    fun number(key: String) = (restart.opt(key) as? Number)?.toLong()
    return RestartWaiting(
        id, if (restart.opt("why") == "old") "old" else "damaged", number("mark_jobs"), number("mark_age_s"),
        discards.opt("jobs_known") == true, jobs, discards.opt("logins_end") != false,
    )
}

/** The body of the confirmation: the restart and the jobs that were on the screen, so the server refuses when there is another one. */
fun restartBody(shown: RestartWaiting): String = JSONObject().put("id", shown.id).put("jobs", JSONArray(shown.jobs.map { it.id })).put("confirm", true).toString()
