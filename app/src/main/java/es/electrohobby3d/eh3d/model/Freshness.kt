// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Freshness.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - when what is on the screen may no longer be shown as current, and the notices of the jobs and alarms of the machines of the plugins.
// Pure rules with no clock or screen in them, so they are tested; the iPhone app has the same rules.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

/** Seconds without a good answer after which the data is old even though nothing has failed. */
const val QUIET_STALE_S = 15L
/** Seconds without a new picture after which the camera is said to be stopped. */
const val VIDEO_STALL_S = 3L
/** Seconds after which a reading of the head is no longer told as current. */
const val READING_OLD_S = 10L

/** Seconds the camera has been without a new picture, or null while it is live (or never gave one). [cut]: the stream has ended. */
fun stalledVideoS(lastFrameMs: Long, nowMs: Long, cut: Boolean): Long? {
    if (lastFrameMs <= 0) return null
    val s = ((nowMs - lastFrameMs) / 1000).coerceAtLeast(0)
    return if (cut || s >= VIDEO_STALL_S) s else null
}

/** True when a reading may not be shown as current: the last request for it failed, or it has some seconds. */
fun readingIsOld(readAtMs: Long, failed: Boolean, nowMs: Long): Boolean = failed || nowMs - readAtMs >= READING_OLD_S * 1000

/** Whether a refusal of the lists of the plugins means that there is nothing to list; with any other the list that was known stays. */
fun pluginListGone(status: Int): Boolean = status == 403 || status == 404 || status == 501

/** The state of the jobs of the queue and of the machines of the plugins, as their notices compare them. */
fun workStates(jobs: List<WorkJob>, machines: List<WorkMachine>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    jobs.forEach { out["job:" + it.id] = it.state }
    machines.forEach { out["machine:" + it.id] = if (Interlock.Alarm in it.interlocks || it.state == "emergency" || it.state == "error") "alarm" else "ok" }
    return out
}

/** A job that ended or failed and a machine that went into alarm since [before]; nothing when there was nothing to compare with. */
fun workNotices(before: Map<String, String>, jobs: List<WorkJob>, machines: List<WorkMachine>): List<Notice> {
    if (before.isEmpty()) return emptyList()
    val now = workStates(jobs, machines)
    val out = mutableListOf<Notice>()
    for (job in jobs) {
        val was = before["job:" + job.id] ?: continue
        if (was == job.state || was == "done" || was == "failed" || was == "cancelled") continue
        val kind = when (job.state) {
            "done", "cancelled" -> NoticeKind.Ended
            "failed" -> NoticeKind.Failed
            else -> continue
        }
        out.add(Notice(job.id, machines.firstOrNull { it.id == job.machine }?.name ?: job.machine, kind))
    }
    for (m in machines) if (before["machine:" + m.id] == "ok" && now["machine:" + m.id] == "alarm") out.add(Notice(m.id, m.name, NoticeKind.Alarm))
    return out
}
