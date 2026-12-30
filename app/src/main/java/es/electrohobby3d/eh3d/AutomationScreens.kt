// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/AutomationScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the page of the scheduled jobs (list and take away) and the block of the state of a Bambu Lab printer, read only.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.BambuReading
import es.electrohobby3d.eh3d.model.PrinterAlert
import es.electrohobby3d.eh3d.model.ScheduledJob
import es.electrohobby3d.eh3d.model.ServerErrors
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.bambuHealthSentence
import es.electrohobby3d.eh3d.model.mayRemoveSchedule
import es.electrohobby3d.eh3d.model.printerDegrees
import es.electrohobby3d.eh3d.model.printerNumber
import es.electrohobby3d.eh3d.model.printerPercent
import es.electrohobby3d.eh3d.model.printerTimeLeft
import es.electrohobby3d.eh3d.model.scheduleReasonSentence
import es.electrohobby3d.eh3d.model.scheduleStateSentence
import java.text.DateFormat
import java.util.Date

@Composable
fun SchedulesScreen(model: Eh3dViewModel) {
    val state = model.schedules
    var asked by remember { mutableStateOf<ScheduledJob?>(null) }
    LaunchedEffect(Unit) { model.schedulesLoad() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Trabajos programados"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Text(tr("A su hora, el servidor solo pone el trabajo en la cola, retenido: nada se inicia. Se programan en EH3D-STUDIO."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (state.loading) Text(tr("Buscando…"), color = Forge.Dim)
        state.error?.let { Text(it, color = Forge.Orange) }
        state.list?.let { list ->
            if (!list.enabled) Text(tr("Los trabajos programados están apagados en el servidor."), color = Forge.Orange)
            if (list.items.isEmpty()) Text(tr("No hay ninguno guardado."), color = Forge.Dim)
            list.items.forEach { item ->
                Card(accent = if (item.state == "missed" || item.state == "failed") Forge.Orange else Forge.Amber) {
                    Title(item.name.ifEmpty { item.id })
                    Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.atS * 1000)), color = Forge.Text)
                    Text(listOf(item.machine, item.by).filter { it.isNotEmpty() }.joinToString(" · "), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                    Text(tr(scheduleStateSentence(item.state)), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
                    if (item.reason.isNotEmpty()) {
                        val why = scheduleReasonSentence(item.reason)?.let { tr(it) } ?: ServerErrors.text(item.reason, Tr.language) ?: item.reason
                        Text(why, color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
                    }
                    if (mayRemoveSchedule(model.canOperate, item)) OutlinedButton({ asked = item }, enabled = !state.loading) { Text(tr("Quitar")) }
                }
            }
        }
        OutlinedButton({ model.schedulesLoad() }, enabled = !state.loading) { Text(tr("Leer otra vez")) }
    }
    val item = asked
    if (item != null) {
        AskAgain(
            tr("Trabajos programados"), trf("¿Quitar «%s»? Un trabajo que ya se puso en la cola se queda allí.", item.name.ifEmpty { item.id }), tr("Quitar"), tr("Cancelar"), true,
            onConfirm = { asked = null; model.scheduleRemove(item.id) }, onDismiss = { asked = null },
        )
    }
}

/** The state of a `bambu` machine, asked only when the person presses the button. */
@Composable
fun BambuStateBlock(w: WorkMachine, model: Eh3dViewModel) {
    val state = model.bambuStates[w.id]
    OutlinedButton({ model.bambuStateRead(w.id) }, enabled = state?.loading != true) { Text(if (state?.reading == null) tr("Estado de la impresora") else tr("Leer otra vez")) }
    state?.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    if (state?.loading == true) Text(tr("Buscando…"), color = Forge.Dim)
    state?.reading?.let { BambuReadingLines(it) }
}

@Composable
private fun BambuReadingLines(r: BambuReading) {
    val unknown = tr("desconocido")
    @Composable
    fun line(text: String) = Text(text, color = Forge.Text, style = MaterialTheme.typography.bodySmall)
    when (r.evidence) {
        "simulator" -> Pill(tr("SOLO SIMULADOR"), Forge.Orange)
        "capture" -> Pill(tr("Leído de una grabación"), Forge.Orange)
        else -> Pill(tr("Sin validar en hardware"), Forge.Dim)
    }
    bambuHealthSentence(r.health, r.linkError)?.let { Text(tr(it), color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    if (!r.fresh) r.ageS?.let { line(trf("dicho hace %d s", it)) }
    line(trf("Estado: %s", printerStateWord(r.state)))
    if (r.jobName.isNotEmpty()) line(r.jobName)
    line(trf("Progreso: %s", printerPercent(r.progressPct, unknown)))
    r.remainingS?.let {
        val (hours, minutes) = printerTimeLeft(it)
        line(trf("Tiempo restante: %s", if (hours > 0) trf("%d h %d min", hours, minutes) else trf("%d min", minutes)))
    }
    line(trf("Capa: %s de %s", printerNumber(r.layer, unknown), printerNumber(r.layers, unknown)))
    r.temperatures.forEach {
        val name = when (it.name) { "nozzle" -> tr("Boquilla"); "bed" -> tr("Cama"); else -> tr("Cámara cerrada") }
        line(trf("%s: %s (objetivo %s)", name, printerDegrees(it.currentC, unknown), printerDegrees(it.targetC, unknown)))
    }
    line(trf("Ventiladores: pieza %s · auxiliar %s · cámara %s", printerPercent(r.fanPartPct, unknown), printerPercent(r.fanAuxPct, unknown), printerPercent(r.fanChamberPct, unknown)))
    r.nozzleMm?.let { line(trf("Boquilla de %s mm", it.toString())) }
    r.wifiDbm?.let { line("Wi-Fi " + it.toInt() + " dBm") }
    r.trays.forEach {
        val tray = trf("AMS %d, bandeja %d: %s · queda %s", it.unit + 1, it.slot + 1, it.material.ifEmpty { unknown }, printerPercent(it.remainPct, unknown))
        line(if (it.active) "• $tray" else tray)
    }
    if (r.alerts.isEmpty()) line(tr("Sin alertas"))
    else r.alerts.forEach { line(alertLine(it)) }
}

@Composable
private fun alertLine(a: PrinterAlert): String {
    val word = when (a.severity) { "error" -> tr("Error"); "info" -> tr("Información"); else -> tr("Aviso") }
    return "$word: ${a.code}"
}
