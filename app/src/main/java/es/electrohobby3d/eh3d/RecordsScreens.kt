// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/RecordsScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the pages of the revisions of the projects and of the records of the server, and the blocks of the outputs of a head node (switching off only) and of the files of a Bambu Lab printer.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.HEAD_ACTUATORS
import es.electrohobby3d.eh3d.model.MaterialTest
import es.electrohobby3d.eh3d.model.PnpNode
import es.electrohobby3d.eh3d.model.PrinterFile
import es.electrohobby3d.eh3d.model.Revision
import es.electrohobby3d.eh3d.model.SharedProject
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.mayWithdraw
import es.electrohobby3d.eh3d.model.safeFileName
import java.text.DateFormat
import java.util.Date

/** A withdrawal or a restore that waits for the second touch. */
private data class RevisionAsk(val number: Long, val withdraw: Boolean)

@Composable
fun RevisionsScreen(model: Eh3dViewModel) {
    val state = model.revisions
    var asked by remember { mutableStateOf<RevisionAsk?>(null) }
    LaunchedEffect(Unit) { model.revisionsList() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Revisiones de proyectos"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Text(tr("Retirar una revisión no borra su archivo y se puede restaurar. Solo su propietario o un administrador."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (state.loading) Text(tr("Buscando…"), color = Forge.Dim)
        state.error?.let { Text(it, color = Forge.Orange) }
        state.projects?.let { projects ->
            if (projects.isEmpty()) Text(tr("No hay proyectos en el servidor."), color = Forge.Dim)
            projects.forEach { p -> OutlinedButton({ model.revisionsOpen(p.id) }) { Text(if (state.open?.id == p.id) "• " + p.name else p.name) } }
        }
        state.open?.let { project ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(trf("Mostrar las retiradas (%d)", project.withdrawnCount), Modifier.weight(1f), color = Forge.Text)
                Switch(state.showWithdrawn, { model.revisionsShowWithdrawn(it) })
            }
            project.revisions.forEach { revision -> RevisionCard(model, project, revision) { withdraw -> asked = RevisionAsk(revision.number, withdraw) } }
        }
    }
    val ask = asked
    if (ask != null) {
        val question = if (ask.withdraw) trf("¿Retirar la revisión %d? Nada nuevo se podrá hacer con su archivo hasta restaurarla.", ask.number) else trf("¿Restaurar la revisión %d?", ask.number)
        AskAgain(
            tr("Revisiones de proyectos"), question, tr("ENVIAR"), tr("No enviar"), ask.withdraw,
            onConfirm = { asked = null; model.revisionChange(ask.number, ask.withdraw) }, onDismiss = { asked = null },
        )
    }
}

@Composable
private fun RevisionCard(model: Eh3dViewModel, project: SharedProject, revision: Revision, ask: (Boolean) -> Unit) {
    val gone = revision.withdrawnBy != null
    Card(accent = if (gone) Forge.Dim else if (revision.number == project.head) Forge.Green else Forge.Amber) {
        Title(trf("Revisión %d", revision.number))
        Text(revision.by + " · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(revision.at * 1000)), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        revision.withdrawnBy?.let { Text(trf("Retirada por %s", it), color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
        if (mayWithdraw(project, model.login?.name.orEmpty(), model.canOperate, model.canAdmin)) {
            OutlinedButton({ ask(!gone) }, enabled = !model.revisions.loading) { Text(if (gone) tr("Restaurar") else tr("Retirar")) }
        }
    }
}

@Composable
fun ServerRecordsScreen(model: Eh3dViewModel) {
    val state = model.records
    LaunchedEffect(Unit) { model.recordsLoad() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Procesos y pruebas de material"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Text(tr("Solo lectura: se cambian en EH3D-STUDIO y en los programas."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (state.loading) Text(tr("Buscando…"), color = Forge.Dim)
        state.error?.let { Text(it, color = Forge.Orange) }
        state.processes?.let { list ->
            Title(tr("Procesos de placas pick-and-place"))
            if (list.isEmpty()) Text(tr("No hay ninguno guardado."), color = Forge.Dim)
            list.forEach { process ->
                Card(accent = Forge.Amber) {
                    Title(process.name)
                    if (process.job.isNotEmpty()) Text(process.job, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                    process.phases.forEach { phase ->
                        val word = when (phase.state) { "done" -> tr("hecha"); "going" -> tr("en curso"); "pending" -> tr("pendiente"); else -> phase.state }
                        Text(phase.name + " · " + word + " · " + phase.tasks.joinToString(", "), color = if (phase.state == "going") Forge.Amber else Forge.Text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        state.tests?.let { list ->
            Title(tr("Pruebas de material del láser"))
            if (list.isEmpty()) Text(tr("No hay ninguno guardado."), color = Forge.Dim)
            list.forEach { MaterialTestCard(it) }
        }
    }
}

@Composable
private fun MaterialTestCard(t: MaterialTest) {
    fun plain(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    Card(accent = Forge.Amber) {
        Title(t.material + (t.thicknessMm?.let { " · " + plain(it) + " mm" } ?: ""))
        val parts = listOfNotNull(
            t.powerPct?.let { plain(it) + " %" }, t.speedMmMin?.let { plain(it) + " mm/min" }, t.passes?.let { trf("Pasadas: %d", it) },
            t.intervalMm?.let { trf("Intervalo: %s mm", plain(it)) }, t.kerfMm?.let { "kerf " + plain(it) + " mm" },
        )
        Text(parts.joinToString(" · "), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        Text(listOf(t.kind, t.machine, t.note).filter { it.isNotEmpty() }.joinToString(" · "), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The dispenser and the actuators of a head node. The phone only stops and switches off: the buttons are there even when the state cannot be read, and no button switches anything on.
 */
@Composable
fun HeadOutputsBlock(n: PnpNode, model: Eh3dViewModel) {
    if (n.kind != "head" || !n.enabled) return
    val state = model.headOutputs[n.id]
    if (state == null) {
        OutlinedButton({ model.headRead(n.id) }) { Text(tr("Dosificador y actuadores")) }
        return
    }
    Text(tr("Este teléfono solo apaga y para: para encender, use EH3D-STUDIO o un panel."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    state.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    state.outputs?.let { outputs ->
        Text(trf("Dosificador: %s", if (outputs.dispenserConfigured) outputs.dispenserPhase else tr("sin configurar")), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        outputs.actuators.filter { it.configured }.forEach { Text(trf("Actuador %d: %d %%", it.id, it.percent), color = if (it.percent > 0) Forge.Orange else Forge.Text, style = MaterialTheme.typography.bodySmall) }
    }
    OutlinedButton({ model.headDispenserStop(n.id) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Parar el dosificador")) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..HEAD_ACTUATORS).forEach { number -> OutlinedButton({ model.headActuatorOff(n.id, number) }) { Text(trf("Apagar %d", number)) } }
    }
    OutlinedButton({ model.headRead(n.id) }, enabled = !state.loading) { Text(tr("Leer otra vez")) }
}

/** The `.3mf` files of a Bambu Lab printer read over the network: list and save a copy on the phone. Nothing is uploaded, deleted or printed. */
@Composable
fun PrinterFilesBlock(w: WorkMachine, model: Eh3dViewModel) {
    if (w.plugin != "bambu" || !model.canOperate || w.detail.none { it.first == "source" && it.second == "network" }) return
    val state = model.printerFiles[w.id]
    var chosen by remember { mutableStateOf<PrinterFile?>(null) }
    val place = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val file = chosen
        chosen = null
        if (uri != null && file != null) model.printerFileSave(w.id, file, uri)
    }
    OutlinedButton({ model.printerFilesList(w.id) }, enabled = state?.loading != true) { Text(tr("Archivos de la impresora")) }
    state?.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    if (state?.loading == true) Text(tr("Buscando…"), color = Forge.Dim)
    state?.files?.let { list ->
        if (list.files.isEmpty()) Text(tr("La impresora no tiene archivos .3mf."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        list.files.forEach { file ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(file.name, color = Forge.Text, style = MaterialTheme.typography.bodySmall)
                    Text(trf("%d KB", file.bytes / 1024), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton({ chosen = file; place.launch(safeFileName(file.name)) }) { Text(tr("Guardar")) }
            }
        }
    }
}
