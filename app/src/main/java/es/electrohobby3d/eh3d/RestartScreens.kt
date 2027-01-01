// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/RestartScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the warning of a restart of the server that waits for a person, with what it discards and its button.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import es.electrohobby3d.eh3d.model.RestartWaiting

private fun jobState(state: String): String = when (state) {
    "running" -> tr("En marcha")
    "waiting_operator" -> tr("Espera al operario")
    "paused" -> tr("En pausa")
    "stopping" -> tr("Parando")
    "queued" -> tr("En cola")
    else -> state
}

/** What the restart discards, one line each. */
private fun discardLines(waiting: RestartWaiting): List<String> = buildList {
    add(tr("Reiniciar detiene:"))
    waiting.jobs.forEach { add("· " + listOf(it.machine, it.name, jobState(it.state)).filter { word -> word.isNotBlank() }.joinToString(" · ")) }
    if (!waiting.jobsKnown) add(tr("No se sabe qué trabajos hay: puede haber cualquiera en marcha."))
    else if (waiting.jobs.isEmpty()) add(tr("El servidor no ve ningún trabajo en marcha."))
    if (waiting.loginsEnd) add(tr("Todos tendrán que iniciar sesión de nuevo."))
    add(tr("Una impresora 3D sigue con su impresión."))
    add(tr("Mire las máquinas antes de confirmar."))
}

@Composable
fun RestartWaitingCard(model: Eh3dViewModel, waiting: RestartWaiting) {
    var asked by remember { mutableStateOf<RestartWaiting?>(null) }
    val context = LocalContext.current
    Card(accent = Forge.Danger) {
        Title(tr("Reinicio del servidor pendiente"))
        Text(tr("La versión nueva está instalada, pero el servidor no se ha reiniciado: no se ha podido saber si hay un trabajo en marcha."), color = Forge.Text)
        Text(if (waiting.why == "old") tr("La marca de los trabajos es antigua.") else tr("La marca de los trabajos está dañada."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        val jobs = waiting.markJobs
        val age = waiting.markAgeS
        if (jobs != null && age != null) Text(trf("Lo último que dijo: %d trabajos en marcha, hace %d min.", jobs, age / 60), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        discardLines(waiting).forEach { Text(it, color = Forge.Dim, style = MaterialTheme.typography.bodySmall) }
        OutlinedButton({ asked = waiting }, enabled = model.canOrder) { Text(tr("Reiniciar el servidor")) }
    }
    // the question keeps the view it was asked about: its jobs are the ones sent, and the server refuses when there is another one
    asked?.let { shown ->
        AskAgain(
            tr("Reiniciar el servidor"), discardLines(shown).joinToString("\n"), tr("REINICIAR"), tr("No reiniciar"), true,
            onConfirm = { asked = null; context.withPhoneLock(model) { model.confirmRestart(shown) } }, onDismiss = { asked = null },
        )
    }
}
