// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/PrinterWordsScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what a printer says in plain words and how its last prints went, inside the card of the printer (read only: nothing is sent to a printer). The words come from the server in the language
// of the app (`GET /printers/{id}/access`); the phone shows them, marks how urgent they are and, only when the person presses the button, reads them aloud with the voice of the phone. It plays no sound by itself:
// the notices of the system already sound for a machine that needs attention. A server that does not have the routes yet shows nothing. The iPhone app has the same card (App/PrinterWordsViews.swift).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.HistoryEvent
import es.electrohobby3d.eh3d.model.PrinterAccess
import es.electrohobby3d.eh3d.model.PrinterWords
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** How many events of the history the card shows (the server keeps more; the phone asks for 50). */
const val HISTORY_SHOWN = 8

fun accessUrgencyWord(urgency: String): String = when (urgency) {
    "none" -> tr("Tranquilo")
    "info" -> tr("Para su información")
    "urgent" -> tr("Urgente")
    else -> tr("Necesita atención")
}

fun historyKindWord(kind: String): String = when (kind) {
    "started" -> tr("Empezó una impresión")
    "paused" -> tr("Impresión en pausa")
    "resumed" -> tr("La impresión continuó")
    "finished" -> tr("Impresión terminada")
    "failed" -> tr("La impresión falló")
    "cancelled" -> tr("Impresión cancelada")
    "error" -> tr("Error de la impresora")
    else -> tr("Parada de emergencia de la impresora")
}

private fun urgencyColor(urgency: String): Color = when (urgency) {
    "none" -> Forge.Green
    "info" -> Forge.Dim
    "urgent" -> Forge.Danger
    else -> Forge.Orange
}

/** The locale of a language of the app for dates and the voice (`pt` is the Portuguese of Portugal). */
fun printerLocale(code: String): Locale = Locale.forLanguageTag(if (code == "pt") "pt-PT" else code)

/** The moment of an event in the date and time of the person's own language. */
fun printerMoment(atUnix: Long, language: String): String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, printerLocale(language)).format(Date(atUnix * 1000))

/** One line of the history: the moment, what happened, the job when it has a name and the codes of the alerts the printer had. */
fun historyLine(event: HistoryEvent, language: String): String {
    val job = if (event.job.isEmpty()) "" else " (${event.job})"
    val alerts = if (event.alerts.isEmpty()) "" else " - " + trf("alertas: %s", event.alerts.joinToString(", "))
    return "${printerMoment(event.atUnix, language)}: ${historyKindWord(event.kind)}$job$alerts"
}

/** The voice of the phone. It is made when the person first presses the button and let go with the card; the text waits until the engine is ready. */
class PrinterVoice(context: Context) {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: Pair<String, String>? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            val text = waiting
            waiting = null
            if (ready && text != null) say(text.first, text.second)
        }
    }

    fun say(text: String, language: String) {
        val speaker = engine ?: return
        if (!ready) { waiting = Pair(text, language); return }
        speaker.language = printerLocale(language)
        speaker.speak(text, TextToSpeech.QUEUE_FLUSH, null, "eh3d-printer")
    }

    fun close() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}

/** The plain words and the last prints of one printer; nothing when the server gave neither. */
@Composable
fun PrinterWordsBlock(words: PrinterWords?) {
    val access = words?.access
    val history = words?.history
    if (access == null && history == null) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Title(tr("En palabras claras"))
        if (access != null) PrinterAccessLines(access)
        if (history != null) {
            Text(tr("Últimas impresiones"), color = Forge.Dim, style = MaterialTheme.typography.labelSmall)
            if (history.events.isEmpty()) Text(tr("Todavía no se ha visto empezar ni terminar ninguna impresión."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            history.events.take(HISTORY_SHOWN).forEach { Text(historyLine(it, Tr.language), color = Forge.Text, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun PrinterAccessLines(access: PrinterAccess) {
    val context = LocalContext.current
    var voice by remember { mutableStateOf<PrinterVoice?>(null) }
    DisposableEffect(Unit) { onDispose { voice?.close() } }
    val color = urgencyColor(access.urgency)
    Pill(accessUrgencyWord(access.urgency), color)
    // a large text is asked for by the server when the printer is in an emergency
    Text(access.summary, color = Forge.Text, style = if (access.largeText) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium)
    access.alerts.forEach { Text(it.plain, color = urgencyColor(it.urgency), style = MaterialTheme.typography.bodySmall) }
    if (access.speak.isNotEmpty()) TextButton({
        val speaker = voice ?: PrinterVoice(context).also { voice = it }
        speaker.say(access.speak, access.lang.ifEmpty { Tr.language })
    }, modifier = Modifier) { Text(tr("Leer en voz alta")) }
}
