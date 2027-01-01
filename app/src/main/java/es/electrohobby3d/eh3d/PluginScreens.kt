// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/PluginScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the machines of the plugins of the server (laser, pick-and-place, board station, CNC, Gerber, CAM, 3D printer, vision, CAD) and the switches of the server: what each machine says of
// itself, a badge when it has only run against a simulator, the interlocks in red, the emergency stop with one touch and no question, the release of a latch (administrators, asked twice), the queue
// of its jobs (the phone shows and cancels them; it never authorizes or starts one) and the limits of temperature of a printer. The rules are in model/WorkSafety.kt; EH3D-STUDIO shows the same.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.Interlock
import es.electrohobby3d.eh3d.model.MachineSafety
import es.electrohobby3d.eh3d.model.NodeVersion
import es.electrohobby3d.eh3d.model.PnpNode
import es.electrohobby3d.eh3d.model.JobAuth
import es.electrohobby3d.eh3d.model.WorkCheck
import es.electrohobby3d.eh3d.model.WorkChecks
import es.electrohobby3d.eh3d.model.WorkJob
import es.electrohobby3d.eh3d.model.WorkMachine

/** What a button of the card asks a second time before it does anything. */
private enum class Ask { Release, Cancel, HeaterOff }

/** The question that waits for the second touch: what is asked and, for a job or a heater, which one. */
private data class Pending(val ask: Ask, val job: WorkJob? = null, val heater: String = "")

/** The word of an interlock that holds a machine. */
fun interlockWord(interlock: Interlock): String = when (interlock) {
    Interlock.Latched -> tr("Enclavada")
    Interlock.EstopLatched -> tr("Parada de emergencia enclavada")
    Interlock.Alarm -> tr("Alarma")
}

/** The word of the state of a job of the queue, with how far it is when it runs. */
fun workJobWord(job: WorkJob): String = when (job.state) {
    "running" -> tr("En marcha") + " · " + job.percent + " %"
    "paused" -> tr("En pausa")
    "stopping" -> tr("Parando")
    else -> tr("En cola")
}

/** What a switch of the server does when it is on; all four are off by default. */
fun switchNote(key: String): String = when (key) {
    "mdns_announce" -> tr("Apagado por defecto. Encendido: el servidor se anuncia en la red local.")
    "compat_api" -> tr("Apagado por defecto. Encendido: las rutas de Moonraker y OctoPrint responden lecturas en la raíz de la dirección.")
    "compat_write" -> tr("Apagado por defecto. Encendido: esas rutas también pueden escribir (pausar, cancelar, subir un archivo a la cola). Nada arranca solo.")
    "slice_enabled" -> tr("Apagado por defecto. Encendido: el servidor puede laminar mallas a G-code.")
    else -> ""
}

/**
 * A machine of a plugin of the server: its state, the badge of the simulator, its interlocks in red, what the plugin says of it, the emergency stop (any login: one touch, no question), the release of a
 * latch (an administrator: asked twice) and the jobs of its queue (an operator cancels one; they are started in Studio or on the panel of the machine).
 */
@Composable
fun WorkMachineCard(w: WorkMachine, model: Eh3dViewModel) {
    val busy = w.state == "busy"
    val color = if (w.latched) Forge.Danger else if (busy) Forge.Amber else Forge.Green
    val word = if (w.latched) tr("Bloqueada") else if (busy) tr("Trabajando") else tr("Libre")
    var pending by remember { mutableStateOf<Pending?>(null) }
    val context = LocalContext.current
    Card(accent = color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Light(color, live = busy && !w.latched)
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(w.plugin, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            }
            Pill(word, color)
        }
        if (w.simulatorOnly) {
            Pill(tr("SOLO SIMULADOR"), Forge.Orange)
            Text(tr("Esta máquina solo ha funcionado contra un simulador: aún no hay prueba en una máquina real."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        w.interlocks.forEach { interlock -> Pill(interlockWord(interlock), Forge.Danger) }
        if (w.autoStart) Pill(tr("Arranca los trabajos sola"), Forge.Danger)
        val limits = w.limits
        if (limits != null) {
            Text(
                trf("Límites de temperatura (°C): boquilla %s · cama %s · cámara %s", MachineSafety.limitText(limits.hotendC), MachineSafety.limitText(limits.bedC), MachineSafety.limitText(limits.chamberC)),
                color = Forge.Text, style = MaterialTheme.typography.bodySmall,
            )
        }
        if (w.heaters.isNotEmpty()) Text(trf("Temperaturas (°C): %s", w.heaters.joinToString(" · ") { MachineSafety.heaterText(it) }), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        MachineSafety.heatersToSwitchOff(model.canOperate, w).forEach { heater ->
            // with nothing running it goes at once; in the middle of a print it is asked once, because the print is lost
            OutlinedButton({ if (busy) pending = Pending(Ask.HeaterOff, heater = heater) else model.heaterOff(w, heater) }, modifier = Modifier.fillMaxWidth()) { Text(trf("Apagar calentador %s", heater)) }
        }
        MachineSafety.facts(w).forEach { (key, value) -> Text("$key: $value", color = Forge.Dim, style = MaterialTheme.typography.bodySmall) }
        if (MachineSafety.stopOnlyWithAll(model.canOperate, w)) Text(tr("Su usuario no puede cancelar el trabajo de esta máquina: use PARAR TODAS LAS MÁQUINAS."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        if (MachineSafety.canStop(model.canOperate, w)) {
            Button({ model.emergencyStopWork(w) }, modifier = Modifier.fillMaxWidth().then(with(ObscuredTouchPolicy) { Modifier.stopTouchZone() }), colors = ButtonDefaults.buttonColors(containerColor = Forge.Danger, contentColor = Forge.OnSignal)) { Text(tr("PARADA DE EMERGENCIA")) }
        }
        if (MachineSafety.canRelease(model.canAdmin, w)) {
            OutlinedButton({ pending = Pending(Ask.Release) }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(tr("Soltar el enclavamiento")) }
        } else if (w.interlocks.isNotEmpty() && !model.canAdmin) {
            Text(tr("Solo un administrador puede soltar el enclavamiento de una máquina."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        if (w.plugin == "bambu") {
            BambuStateBlock(w, model)
            BambuOrdersBlock(w, model)
            BambuCertificateBlock(w, model)
            PrinterFilesBlock(w, model)
        }
        // where a CNC machine is, read only and only when the person asks
        if (w.plugin == "cnc") CncPositionBlock(w, model)
        // moving a CNC machine by hand or a test fire of a laser: confirmed apart, then only while a finger holds the button
        HoldBlock(w, model)
        // the adjustment of a laser job that runs, only while the server has it on and a job is active
        if (w.plugin == "laser") LaserAdjustBlock(w, model)
        // the settings of single objects of a laser job: an operator only; the server only checks the changes
        if (w.plugin == "laser" && model.canOperate) {
            OutlinedButton({ model.openLaserObjects(w.id) }, modifier = Modifier.fillMaxWidth()) { Text(lo("lo_title")) }
        }
        // a file of the phone for a 3D printer; not for a machine that starts its queue by itself
        if (w.plugin == "printer3d" && model.canOperate && !w.autoStart) {
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.sendPrintFile(w.id, uri) }
            OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(tr("Enviar un archivo G-code")) }
            Text(tr("El servidor comprueba el archivo y lo deja retenido. Desde el móvil no se puede iniciar."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        // a program file for a CNC or laser machine, only while the server offers it: it stays held and no phone starts it
        if (MachineSafety.canSendFile(model.canOperate, w)) {
            val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.sendMachineFile(w.id, uri) }
            OutlinedButton({ filePicker.launch(arrayOf("*/*")) }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(tr("Enviar un archivo G-code")) }
            Text(tr("El servidor comprueba el archivo y lo deja retenido. Desde el móvil no se puede iniciar."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        val queue = MachineSafety.activeJobs(model.workJobs, w.id)
        if (queue.isNotEmpty()) {
            Title(tr("Trabajos en la cola"))
            // no phone sets a machine going, whatever its plugin: there is no button to start or authorize a job
            Text(tr("Desde el móvil no se puede iniciar. El trabajo queda retenido hasta que se inicie en Studio o en el panel de la máquina."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            queue.take(5).forEach { job ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(job.name.ifBlank { job.id }, color = Forge.Text)
                        Text(workJobWord(job), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                        CheckLines(model.workChecks[job.id])
                        if (job.fromPhone) Text(tr("Enviado desde un móvil: solo se inicia en Studio o en el panel de la máquina."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
                        if (job.toolpathSha256.isNotEmpty()) {
                            Text(trf("Código del trabajo: %s", MachineSafety.shortHash(job.toolpathSha256)), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                            AuthBadge(MachineSafety.authOf(job))
                        }
                    }
                    if (MachineSafety.canCancelJob(model.canOperate, job)) TextButton({ pending = Pending(Ask.Cancel, job) }) { Text(tr("Cancelar")) }
                }
            }
        }
        // the last finished check of a board stays on the card while it has something to warn of
        WorkChecks.lastCheck(model.workJobs, w.id)?.let { job ->
            val check = model.workChecks[job.id]
            if (check?.warns == true) {
                Text(trf("Última comprobación: %s", job.name.ifBlank { job.id }), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
                CheckLines(check)
            }
        }
    }
    val ask = pending
    if (ask != null) {
        val job = ask.job
        when (ask.ask) {
            Ask.HeaterOff -> AskAgain(
                trf("Apagar calentador %s", ask.heater), tr("¿Apagar este calentador? La máquina está trabajando y la impresión puede estropearse."), tr("APAGAR"), tr("No apagar"), true,
                onConfirm = { pending = null; model.heaterOff(w, ask.heater) }, onDismiss = { pending = null },
            )
            Ask.Release -> AskAgain(
                tr("Soltar el enclavamiento"), tr("¿Soltar el enclavamiento de esta máquina? Compruebe antes que es seguro volver a trabajar."), tr("SOLTAR"), tr("No soltar"), true,
                onConfirm = { pending = null; context.withPhoneLock(model) { model.releaseWork(w) } }, onDismiss = { pending = null },
            )
            Ask.Cancel -> AskAgain(
                tr("Cancelar"), tr("¿Cancelar este trabajo?") + (job?.let { j -> "\n\n" + j.name.ifBlank { j.id } } ?: ""), tr("Cancelar"), tr("No cancelar"), true,
                onConfirm = { pending = null; if (job != null) model.cancelWorkJob(job.id) }, onDismiss = { pending = null },
            )
        }
    }
}

/** The warnings of the travel check and of the loosened rules of a job. */
@Composable
private fun CheckLines(check: WorkCheck?) {
    check?.let { c -> WorkChecks.lines(c).forEach { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) } }
}

/** The badge of the authorization of a job: green when the present hash is authorized, orange when nobody has authorized it or the authorization is for another hash. */
@Composable
private fun AuthBadge(auth: JobAuth) {
    when (auth) {
        JobAuth.Authorized -> Pill(tr("Autorizado"), Forge.Green)
        JobAuth.Stale -> Pill(tr("Caducado"), Forge.Danger)
        JobAuth.None -> Pill(tr("Sin autorizar"), Forge.Orange)
    }
}

/** The word of the kind of a node of a pick-and-place machine. */
fun pnpKindWord(kind: String): String = if (kind == "head") tr("Cabezal") else tr("Alimentador")

/**
 * A node of a pick-and-place machine: its kind, address and machine, whether the server counts it ready (green) or not (red; a node that is switched off is grey), its health as the server says it,
 * the last error of its poll and the numbers it said last. The token is never shown (the phone never reads it). The nodes are registered and changed in EH3D-STUDIO.
 */
@Composable
fun PnpNodeCard(n: PnpNode, model: Eh3dViewModel) {
    val color = if (!n.enabled) Forge.Dim else if (n.ready) Forge.Green else Forge.Danger
    Card(accent = color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Light(color, live = n.ready)
            Column(Modifier.weight(1f)) {
                Text(n.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(pnpKindWord(n.kind) + " · " + n.address + (if (n.machine.isNotEmpty()) " · " + n.machine else ""), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            }
            Pill(if (n.ready) tr("Listo") else tr("No listo"), color)
        }
        if (n.simulatorOnly) Pill(tr("SOLO SIMULADOR"), Forge.Orange)
        Text("health: " + n.health + (if (n.lastError.isNotEmpty()) " · " + n.lastError else ""), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        n.slow?.let { slow ->
            Text(trf("Consultado demasiado despacio: el servidor lo consulta cada %d s y pasa a su estado seguro tras %d ms sin consultas.", slow.pollS, slow.linkLostMs), color = Forge.Danger, style = MaterialTheme.typography.bodySmall)
            if (!slow.declared) Text(tr("El nodo no ha dicho su tiempo: se usa el valor por defecto de su contrato."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Text(tr("Baje pnp_node_poll_s en server.cfg (1 por defecto) y reinicie el servidor. Un nodo ajustado a menos de 1000 ms no se puede mantener atendido con este ajuste."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        n.facts.forEach { (key, value) -> Text("$key: $value", color = Forge.Dim, style = MaterialTheme.typography.bodySmall) }
        HeadParkedBlock(n, model)
        HeadOutputsBlock(n, model)
    }
}

/** The firmware version of one node, the one the server expects and how they compare. Read only: a node is updated at its own panel. */
@Composable
fun NodeVersionCard(n: NodeVersion) {
    val color = when (n.state) {
        "current" -> Forge.Green
        "behind" -> Forge.Danger
        "unknown" -> Forge.Orange
        else -> Forge.Dim
    }
    val kind = when (n.kind) {
        "feeder" -> tr("Nodo de alimentadores")
        "head" -> tr("Nodo de cabezal")
        else -> tr("Nodo del cabezal de taladrado")
    }
    val state = when (n.state) {
        "unchecked" -> tr("sin juzgar")
        "behind" -> tr("antigua")
        "current" -> tr("la esperada")
        "ahead" -> tr("más nueva que la esperada")
        else -> tr("no se puede leer")
    }
    Card(accent = color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(n.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(kind, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            }
            Pill(state, color)
        }
        Text(trf("Versión %s, esperada %s", n.version ?: tr("desconocida"), n.expected ?: tr("desconocida")), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        if (n.notice) Text(tr("Revisa este nodo"), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
    }
}

/** The second touch: a question with a button that does it and a button that leaves things as they are. */
@Composable
internal fun AskAgain(title: String, text: String, confirm: String, dismiss: String, danger: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit, fields: (@Composable () -> Unit)? = null, ready: Boolean = true) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { ObscuredDialogGuard(); Text(title, color = if (danger) Forge.Danger else Forge.Amber) },
        text = { if (fields == null) Text(text) else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(text); fields() } },
        confirmButton = {
            Button(onConfirm, enabled = ready, colors = ButtonDefaults.buttonColors(containerColor = if (danger) Forge.Danger else Forge.Amber, contentColor = if (danger) Forge.OnSignal else Forge.OnAccent)) { Text(confirm) }
        },
        dismissButton = { TextButton(onDismiss) { Text(dismiss) } },
        containerColor = Forge.Panel,
    )
}

/** The switches of security of the server that the app explains, for an administrator: whether each is on and what it does. They are changed in EH3D-STUDIO. */
@Composable
fun ServerSwitchesCard(model: Eh3dViewModel) {
    Card {
        Title(tr("Interruptores del servidor"))
        model.switches.forEach { switch ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(switch.key, Modifier.weight(1f), color = Forge.Text)
                Pill(if (switch.on) tr("Encendido") else tr("Apagado"), if (switch.safe) Forge.Green else Forge.Orange)
            }
            Text(switchNote(switch.key), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        Text(tr("Se cambian en EH3D-STUDIO. Los cuatro vienen apagados por defecto."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    }
}
