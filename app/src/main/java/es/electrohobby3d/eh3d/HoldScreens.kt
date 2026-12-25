// EH3D-ANDROID-CONTROL - moving a CNC machine by hand and the test fire of a laser from the phone: the person first confirms apart, then each move or pulse goes only while a
// finger stays on its button (a hold that the phone beats; the server stops the machine when the finger leaves, the beats stop or the longest time is over).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
package es.electrohobby3d.eh3d

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.HoldSettings
import es.electrohobby3d.eh3d.model.HoldToRun
import es.electrohobby3d.eh3d.model.WorkMachine

/** A button that acts only while it is held: `down` when the finger lands on it, `up` when it leaves (or the gesture is taken away). */
@Composable
fun HeldButton(label: String, enabled: Boolean, active: Boolean, modifier: Modifier = Modifier, down: () -> Unit, up: () -> Unit) {
    val color = if (!enabled) Forge.Dim else if (active) Forge.Danger else Forge.Amber
    Box(
        modifier
            .background(color, RoundedCornerShape(10.dp))
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(onPress = {
                    down()
                    try { tryAwaitRelease() } finally { up() }
                })
            }
            .padding(vertical = 14.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (enabled && active) Forge.OnHeld else Forge.OnAccent) }
}

/** The settings of the hold-to-run in the page More: the three steps and the feed of a jog and the power and length of a test fire, with their defaults. */
@Composable
fun HoldSettingsCard(model: Eh3dViewModel) {
    val now = model.holdSettings
    var steps by remember(now) { mutableStateOf(now.stepsText()) }
    var feed by remember(now) { mutableStateOf(HoldSettings.number(now.feed)) }
    var pct by remember(now) { mutableStateOf(HoldSettings.number(now.firePct)) }
    var seconds by remember(now) { mutableStateOf(HoldSettings.number(now.fireSeconds)) }
    var said by remember { mutableStateOf("") }
    val context = LocalContext.current
    Card {
        Title(tr("Mover a mano y disparo de prueba"))
        Text(tr("El servidor limita cada movimiento y cada disparo con sus propios topes."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(steps, { steps = it }, label = { Text(tr("Pasos del movimiento a mano (mm, tres valores)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(feed, { feed = it }, label = { Text(tr("Avance del movimiento a mano (mm/min)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pct, { pct = it }, label = { Text(tr("Potencia del disparo de prueba (%)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(seconds, { seconds = it }, label = { Text(tr("Duración del disparo de prueba (s)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                val next = HoldSettings.of(steps, feed, pct, seconds)
                if (next == null) said = tr("Algún valor no es válido: tres pasos de 0,001 a 1000 mm, avance de 1 a 30000 mm/min, duración de 0,01 a 10 s y potencia de 0,1 a 100 %.")
                else context.withPhoneLock(model) { model.chooseHoldSettings(next); said = tr("Ajustes guardados.") }
            }) { Text(tr("Guardar los ajustes")) }
            TextButton({ context.withPhoneLock(model) { model.chooseHoldSettings(HoldSettings()); said = tr("Ajustes guardados.") } }) { Text(tr("Valores por defecto")) }
        }
        if (said.isNotEmpty()) Text(said, color = Forge.Amber, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The block of a machine that moves by hand (CNC: the six directions and the step) or fires a test pulse (laser), for an operator, with no latch. Nothing is shown before the person confirms
 * apart; the confirmation lasts while the card is on the screen, and it is asked every time the control is armed. With the switch of the server off the block only says so.
 */
@Composable
fun HoldBlock(w: WorkMachine, model: Eh3dViewModel) {
    val jog = HoldToRun.jogs(w.plugin)
    val fire = HoldToRun.fires(w.plugin)
    if ((!jog && !fire) || !model.canOperate || w.latched) return
    val context = LocalContext.current
    val confirmed = w.id in model.handUnlocked
    DisposableEffect(w.id) { onDispose { model.lockHand(w.id) } }
    LaunchedEffect(w.id) { model.readHandMotion() }
    var asking by remember(w.id) { mutableStateOf(false) }
    val hs = model.holdSettings
    var step by remember(w.id, hs) { mutableStateOf(hs.stepsMm[1]) }
    val held = model.holding == w.id
    val free = model.holding == null && model.canOrder
    Title(if (jog) tr("Mover a mano") else tr("Disparo de prueba"))
    if (model.handMotionOff) {
        Text(tr("El movimiento a mano y el disparo de prueba están apagados en este servidor. Un administrador puede activarlos en los ajustes de seguridad (hand_motion_enabled)."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        return
    }
    if (!confirmed) {
        OutlinedButton({ asking = true }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(if (jog) tr("Mover a mano") else tr("Disparo de prueba")) }
    } else {
        Text(tr("Mantenga pulsado el botón: la máquina solo se mueve mientras lo pulsa y se para al soltarlo."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (jog) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Paso (mm)"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                hs.stepsMm.forEach { mm -> TextButton({ step = mm }, enabled = !held) { Text((if (mm == step) "• " else "") + HoldSettings.number(mm), color = if (mm == step) Forge.Amber else Forge.Text) } }
            }
            listOf("x", "y", "z").forEach { axis ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-1.0, 1.0).forEach { sign ->
                        HeldButton(
                            (if (sign < 0) "−" else "+") + axis.uppercase(), enabled = free || held, active = held, modifier = Modifier.weight(1f),
                            down = { model.holdDown(w, HoldToRun.JOG_ROUTE) { hold -> HoldToRun.jogBody(axis, sign * step, hs.feed, hold) } },
                            up = { model.holdUp() },
                        )
                    }
                }
            }
        } else {
            Text(trf("Pulso de %s %% durante %s s.", HoldSettings.number(hs.firePct), HoldSettings.number(hs.fireSeconds)), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            HeldButton(
                tr("Mantener para disparar"), enabled = free || held, active = held, modifier = Modifier.fillMaxWidth(),
                down = { model.holdDown(w, HoldToRun.FIRE_ROUTE) { hold -> HoldToRun.fireBody(hs.firePct, hs.fireSeconds, hold) } },
                up = { model.holdUp() },
            )
        }
        TextButton({ model.holdUp(); model.lockHand(w.id) }) { Text(tr("Terminar")) }
    }
    if (asking) {
        AskAgain(
            if (jog) tr("Mover a mano") else tr("Disparo de prueba"),
            if (jog) tr("¿Mover la máquina a mano desde el móvil? Compruebe que nadie está en la zona de trabajo y que ve la máquina.") else tr("¿Disparar el láser desde el móvil? Compruebe que la tapa está cerrada, que el aire funciona y que ve la máquina."),
            tr("CONFIRMAR"), tr("Cancelar"), true,
            onConfirm = { asking = false; context.withPhoneLock(model) { model.unlockHand(w.id) } }, onDismiss = { asking = false },
        )
    }
}
