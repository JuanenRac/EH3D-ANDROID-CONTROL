// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Notices.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the notices the server keeps (`GET /notifications`, `POST /notifications/read`). Pure rules; the iPhone app has the same ones and both read `notice_cases.json`.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONObject

/** One notice of the server: what happened to a job, and whether this person has read it. [at] is in seconds since 1970. */
data class ServerNotice(val id: Long, val at: Long, val kind: String, val name: String, val machine: String, val read: Boolean, val sent: Boolean = true)

/** What the page of the notices holds. [absent]: the server has no such list, or this login may not read it. */
data class NoticeList(val items: List<ServerNotice> = emptyList(), val loaded: Boolean = false, val absent: Boolean = false) {
    val unread: List<Long> get() = items.filter { !it.read }.map { it.id }

    fun markedRead(ids: List<Long>): NoticeList = copy(items = items.map { if (it.id in ids) it.copy(read = true) else it })
}

/** The notices of an answer of `GET /notifications`, or null when it is not that. A notice with no id cannot be marked and is left out. */
fun parseNotices(text: String): List<ServerNotice>? = runCatching {
    val list = JSONObject(text).getJSONArray("notifications")
    (0 until list.length()).mapNotNull { index ->
        val entry = list.optJSONObject(index) ?: return@mapNotNull null
        val id = entry.optLong("id", 0)
        if (id <= 0) return@mapNotNull null
        val data = entry.optJSONObject("data") ?: JSONObject()
        fun word(key: String) = (data.opt(key) as? String).orEmpty()
        ServerNotice(id, entry.optLong("at", 0), entry.optString("kind"), word("name"), word("machine"), entry.optBoolean("read"), data.opt("sent") != false)
    }
}.getOrNull()

/** The body of `POST /notifications/read`: only the notices that were on the screen, never "all", so one that arrived meanwhile stays unread. */
fun readNoticesBody(ids: List<Long>): String = JSONObject().put("ids", JSONArray(ids)).toString()

/** The sentence of a kind of notice, as the key of the tables of languages (the server writes its title in English only). */
fun noticeSentence(kind: String, sent: Boolean = true): String = when (kind) {
    "printer.heaters_off" -> if (sent) "Un calentador que quedó encendido se ha apagado." else "No se ha podido apagar un calentador que quedó encendido: revise la impresora."
    "job.waiting" -> "Un trabajo espera al operario."
    "job.done" -> "Un trabajo ha terminado."
    "job.failed" -> "Un trabajo ha fallado."
    "job.cancelled" -> "La máquina ha detenido un trabajo."
    "job.paused" -> "Un trabajo está en pausa."
    "schedule.queued" -> "Un trabajo programado está en la cola, retenido: no se ha iniciado."
    "schedule.missed" -> "Un trabajo programado se ha perdido: pasó su hora."
    "schedule.failed" -> "Un trabajo programado no se pudo poner en la cola."
    "node.certificate_changed" -> "El certificado de un nodo ha cambiado: revisa EH3D-STUDIO."
    else -> "El servidor tiene un aviso."
}
