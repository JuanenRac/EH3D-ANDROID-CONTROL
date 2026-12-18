// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/PrinterAccess.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what a printer says in plain words (GET /printers/{id}/access?lang=, contract `eh3d.printers.access/1`) and how its last prints went (GET /printers/{id}/history?limit=, contract
// `eh3d.printers.history/1`) of EH3D-SERVER. Both are read only: the server only turns what the printers already said into words and keeps a bounded list of how the prints ended; nothing is asked of a
// printer. The words come from the server in the language asked for, so the phone does not rewrite them: it reads them field by field, cuts what is long and drops what is of another kind. The server says
// what is worth a sound or a voice (`sound`, `speak`, `large_text`) and the phone decides what to do with it. The iPhone app has the same rules (Sources/Eh3dCore/PrinterAccess.swift) and both walk the same
// file of cases (shared-cases/printer_access_cases.json). Simulator only: nothing here has talked to a real printer.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONException
import org.json.JSONObject

const val PRINTER_ACCESS_SCHEMA = "eh3d.printers.access/1"
const val PRINTER_HISTORY_SCHEMA = "eh3d.printers.history/1"

val ACCESS_URGENCIES = listOf("none", "info", "attention", "urgent")
val ACCESS_SOUNDS = listOf("none", "soft", "alarm")
val HISTORY_KINDS = listOf("started", "paused", "resumed", "finished", "failed", "cancelled", "error", "emergency")

/** How many events the phone asks for (the server keeps 200 and cuts what is asked above that). */
const val HISTORY_ASK = 50
const val HISTORY_KEPT_MAX = 200
const val ACCESS_MAX_ALERTS = 32
private const val MAX_SENTENCE = 400
private const val MAX_SPEAK = 1000
private const val MAX_NAME = 128
private const val MAX_CODE = 64

data class AccessAlert(val code: String, val urgency: String, val sound: String, val plain: String, val detail: String)

/** The plain words of one printer. [speak] is empty when nothing is worth a voice; [reviewed] is false while no native speaker has reviewed the words of the server. */
data class PrinterAccess(
    val printer: String, val name: String, val lang: String, val state: String, val summary: String,
    val urgency: String, val sound: String, val speak: String, val largeText: Boolean, val reviewed: Boolean, val alerts: List<AccessAlert>,
)

data class HistoryEvent(val atUnix: Long, val kind: String, val job: String, val alerts: List<String>)

data class PrinterHistory(val printer: String, val kept: Long, val events: List<HistoryEvent>)

/** What the phone has for a printer: the words and the history, each null when the server did not give it (an older server has neither route). */
data class PrinterWords(val access: PrinterAccess?, val history: PrinterHistory?)

/** A text of the server: no control characters nor the ones that turn the reading order around, cut to [max] characters (code points). */
fun cleanAccessText(text: String, max: Int): String {
    val out = StringBuilder()
    var kept = 0
    var i = 0
    while (i < text.length && kept < max) {
        val c = text.codePointAt(i)
        i += Character.charCount(c)
        if (c < 0x20 || c in 0x7F..0x9F || c in 0x200B..0x200F || c in 0x202A..0x202E || c in 0x2066..0x2069) continue
        out.appendCodePoint(c)
        kept++
    }
    return out.toString()
}

private fun JSONObject.text(name: String, max: Int): String = (opt(name) as? String)?.let { cleanAccessText(it, max) }.orEmpty()

private fun parseObject(text: String): JSONObject? = try { JSONObject(text) } catch (_: JSONException) { null }

/** The words of an answer, or null when the answer is not the contract: an empty text must not be taken for "nothing to say". */
fun parsePrinterAccess(text: String): PrinterAccess? {
    val root = parseObject(text) ?: return null
    if (root.opt("schema") != PRINTER_ACCESS_SCHEMA) return null
    val alerts = ArrayList<AccessAlert>()
    val list = root.optJSONArray("alerts")
    if (list != null) {
        for (i in 0 until minOf(list.length(), ACCESS_MAX_ALERTS)) {
            val a = list.optJSONObject(i) ?: continue
            alerts.add(
                AccessAlert(
                    code = a.text("code", MAX_CODE),
                    // an urgency that is not known is not taken as calm
                    urgency = a.text("urgency", 16).let { if (it in ACCESS_URGENCIES) it else "attention" },
                    sound = a.text("sound", 16).let { if (it in ACCESS_SOUNDS) it else "none" },
                    plain = a.text("plain", MAX_SENTENCE), detail = a.text("detail", MAX_NAME),
                ),
            )
        }
    }
    return PrinterAccess(
        printer = root.text("printer", MAX_NAME), name = root.text("name", MAX_NAME), lang = root.text("lang", 8), state = root.text("state", 32),
        summary = root.text("summary", MAX_SENTENCE),
        urgency = root.text("urgency", 16).let { if (it in ACCESS_URGENCIES) it else "attention" },
        sound = root.text("sound", 16).let { if (it in ACCESS_SOUNDS) it else "none" },
        speak = root.text("speak", MAX_SPEAK), largeText = root.opt("large_text") == true, reviewed = root.opt("translations_reviewed") == true, alerts = alerts,
    )
}

/** The history of an answer, the newest first as the server sends it; null when the answer is not the contract or has no list of events. */
fun parsePrinterHistory(text: String): PrinterHistory? {
    val root = parseObject(text) ?: return null
    if (root.opt("schema") != PRINTER_HISTORY_SCHEMA) return null
    val list = root.optJSONArray("events") ?: return null
    val events = ArrayList<HistoryEvent>()
    for (i in 0 until minOf(list.length(), HISTORY_KEPT_MAX)) {
        val e = list.optJSONObject(i) ?: continue
        val at = (e.opt("at_unix") as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0 } ?: continue
        val kind = e.opt("kind") as? String ?: continue
        // an event of a kind this version does not know is not shown as another kind
        if (kind !in HISTORY_KINDS) continue
        val codes = e.optJSONArray("alerts")?.let { a -> (0 until minOf(a.length(), ACCESS_MAX_ALERTS)).mapNotNull { n -> (a.opt(n) as? String)?.let { cleanAccessText(it, MAX_CODE) }?.takeIf { it.isNotEmpty() } } }.orEmpty()
        events.add(HistoryEvent(Math.floor(at).toLong(), kind, e.text("job_name", MAX_NAME), codes))
    }
    val kept = (root.opt("kept") as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0 }?.let { Math.floor(it).toLong() } ?: 0L
    return PrinterHistory(root.text("printer", MAX_NAME), kept, events)
}

/** Whether the failure of one of the two routes is only that the server does not have them (an older server): 404 that does not say the printer is unknown, or 501 with another code than "the list is off". */
fun accessMissing(status: Int, code: String): Boolean = (status == 404 && code != "unknown_printer") || (status == 501 && code != "printers_off")

/** The color word of an urgency, for the card: calm, for your information, needs attention, urgent. */
fun urgencyRank(urgency: String): Int = ACCESS_URGENCIES.indexOf(urgency).let { if (it < 0) 2 else it }
