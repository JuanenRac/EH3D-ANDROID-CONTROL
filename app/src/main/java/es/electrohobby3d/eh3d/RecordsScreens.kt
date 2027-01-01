// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/RecordsScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the pages of the revisions of the projects and of the records of the server, and the blocks of the outputs of a head node and of the files of a Bambu Lab printer.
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.HEAD_ACTUATORS
import es.electrohobby3d.eh3d.model.HeadOn
import es.electrohobby3d.eh3d.model.MaterialTest
import es.electrohobby3d.eh3d.model.PnpNode
import es.electrohobby3d.eh3d.model.PrinterFile
import es.electrohobby3d.eh3d.model.Revision
import es.electrohobby3d.eh3d.model.SharedProject
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.dispenserPhaseText
import es.electrohobby3d.eh3d.model.headFailureText
import es.electrohobby3d.eh3d.model.mayWithdraw
import es.electrohobby3d.eh3d.model.safeFileName
import es.electrohobby3d.eh3d.model.headPowerValid
import es.electrohobby3d.eh3d.model.skippedMark
import es.electrohobby3d.eh3d.model.timedOutMark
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
 * A head that moves no nozzle until a person says that they are parked: the button is there only while the node says so. The person is asked to look at the head, and
 * types the password again; nothing sends it by itself.
 */
@Composable
fun HeadParkedBlock(n: PnpNode, model: Eh3dViewModel) {
    if (n.kind != "head" || !n.enabled || !n.needsParked) return
    val context = LocalContext.current
    var asked by remember(n.id) { mutableStateOf(false) }
    Text(tr("El cabezal no mueve ninguna boquilla hasta que una persona confirme que están aparcadas."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ asked = true }, enabled = model.canOrder && n.id !in model.parkedSending, modifier = Modifier.fillMaxWidth()) { Text(tr("Boquillas aparcadas")) }
    if (!asked) return
    // typed again for this one order; forgotten with the question
    var password by remember { mutableStateOf("") }
    AskAgain(
        n.id, tr("Mire el cabezal antes de confirmar: todas las boquillas arriba y todos los giros a cero. El servidor no puede comprobarlo."), tr("CONFIRMAR"), tr("Cancelar"), true,
        onConfirm = {
            val typed = password
            if (typed.isNotEmpty()) {
                asked = false
                context.withPhoneLock(model) { model.headParked(n.id, typed) }
            }
        },
        onDismiss = { asked = false },
        fields = {
            OutlinedTextField(
                password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Contraseña")) },
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        },
    )
}

/**
 * The dispenser, the actuators and the check of a head node. Stopping and switching off are sent at once, and their buttons are there even when the state cannot be read.
 * Switching on and the check are asked first, with the password typed again and the lock of the phone; the server takes them only while it allows phones to.
 */
@Composable
fun HeadOutputsBlock(n: PnpNode, model: Eh3dViewModel) {
    if (n.kind != "head" || !n.enabled) return
    val state = model.headOutputs[n.id]
    if (state == null) {
        OutlinedButton({ model.headRead(n.id) }) { Text(tr("Dosificador y actuadores")) }
        return
    }
    val context = LocalContext.current
    var asked by remember(n.id) { mutableStateOf<HeadAsk?>(null) }
    val mayOrder = model.canOrder && !state.loading
    Text(tr("Encender pide su contraseña cada vez y que el servidor lo permita; parar y apagar se envían al instante."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    state.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    state.outputs?.let { outputs ->
        Text(trf("Dosificador: %s", if (outputs.dispenserConfigured) dispenserPhaseText(outputs.dispenserPhase) else tr("sin configurar")), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        outputs.actuators.filter { it.configured }.forEach { Text(trf("Actuador %d: %d %%", it.id, it.percent) + timedOutMark(it.timedOut), color = if (it.percent > 0 || it.timedOut) Forge.Orange else Forge.Text, style = MaterialTheme.typography.bodySmall) }
    }
    OutlinedButton({ model.headDispenserStop(n.id) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Parar el dosificador")) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..HEAD_ACTUATORS).forEach { number -> OutlinedButton({ model.headActuatorOff(n.id, number) }) { Text(trf("Apagar %d", number)) } }
    }
    state.outputs?.let { outputs ->
        outputs.actuators.filter { it.configured }.forEach {
            OutlinedButton({ asked = HeadAsk.Actuator(it.id) }, enabled = mayOrder) { Text(trf("Encender %d", it.id)) }
        }
        if (outputs.dispenserConfigured) {
            OutlinedButton({ asked = HeadAsk.Pulse }, enabled = mayOrder) { Text(tr("Dosificar un pulso")) }
            OutlinedButton({ asked = HeadAsk.Prime }, enabled = mayOrder) { Text(tr("Cebar el dosificador")) }
        }
    }
    OutlinedButton({ asked = HeadAsk.Check }, enabled = mayOrder) { Text(tr("Comprobar el cabezal")) }
    state.check?.let { check ->
        if (check.passed) Text(tr("Comprobación del cabezal superada."), color = Forge.Green, style = MaterialTheme.typography.bodySmall)
        else Text(trf("Comprobación del cabezal no superada: %s", check.failed.joinToString(", ") { headFailureText(it) }), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
    }
    OutlinedButton({ model.headRead(n.id) }, enabled = !state.loading) { Text(tr("Leer otra vez")) }

    val ask = asked
    if (ask != null) {
        // typed again for this one order; forgotten with the question
        var password by remember(ask) { mutableStateOf("") }
        var percent by remember(ask) { mutableStateOf("") }
        val question = when (ask) {
            is HeadAsk.Actuator -> trf("¿Encender el actuador %d del cabezal? Compruebe que nadie tiene las manos en la máquina y que la ve.", ask.id)
            HeadAsk.Pulse -> tr("¿Dosificar un pulso de pasta? Compruebe que nadie tiene las manos en la máquina y que la ve.")
            HeadAsk.Prime -> tr("¿Cebar el dosificador? Saldrá pasta. Compruebe que nadie tiene las manos en la máquina y que la ve.")
            HeadAsk.Check -> tr("¿Comprobar el cabezal? La comprobación abre las válvulas. Compruebe que nadie tiene las manos en la máquina y que la ve.")
        }
        AskAgain(
            n.id, question, tr("CONFIRMAR"), tr("Cancelar"), true,
            onConfirm = {
                val order = when (ask) {
                    is HeadAsk.Actuator -> percent.trim().toIntOrNull()?.takeIf { headPowerValid(percent) }?.let { HeadOn.Actuator(ask.id, it) }
                    HeadAsk.Pulse -> HeadOn.Pulse
                    HeadAsk.Prime -> HeadOn.Prime
                    HeadAsk.Check -> HeadOn.Check
                }
                val typed = password
                if (order != null && typed.isNotEmpty()) {
                    asked = null
                    context.withPhoneLock(model) { model.headSwitchOn(n.id, typed, order) }
                }
            },
            onDismiss = { asked = null },
            fields = {
                if (ask is HeadAsk.Actuator) OutlinedTextField(
                    percent, { percent = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Potencia (1 a 100 %)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Contraseña")) },
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            },
            // confirming is offered only when there is something that can be sent: a button that does nothing says nothing
            ready = password.isNotEmpty() && (ask !is HeadAsk.Actuator || headPowerValid(percent)),
        )
    }
}

/** The order of switching on that waits for the yes of the person. */
private sealed interface HeadAsk {
    data class Actuator(val id: Int) : HeadAsk
    data object Pulse : HeadAsk
    data object Prime : HeadAsk
    data object Check : HeadAsk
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
        // files of the printer that the server left out of the list
        if (list.skipped > 0) Text(skippedMark(list.skipped), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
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
