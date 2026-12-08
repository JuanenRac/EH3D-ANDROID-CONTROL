// EH3D-ANDROID-CONTROL - moving a CNC machine by hand and the test fire of a laser from the phone: the person first confirms apart, then each move or pulse goes only while a
// finger stays on its button (a hold that the phone beats; the server stops the machine when the finger leaves, the beats stop or the longest time is over).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
package es.electrohobby3d.eh3d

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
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
    ) { Text(label, color = Color.Black) }
}

/**
 * The block of a machine that moves by hand (CNC: the six directions and the step) or fires a test pulse (laser), for an operator, with no latch. Nothing is shown before the person confirms
 * apart; the confirmation lasts while the card is on the screen.
 */
@Composable
fun HoldBlock(w: WorkMachine, model: Eh3dViewModel) {
    val jog = HoldToRun.jogs(w.plugin)
    val fire = HoldToRun.fires(w.plugin)
    if ((!jog && !fire) || !model.canOperate || w.latched) return
    var confirmed by remember(w.id) { mutableStateOf(false) }
    var asking by remember(w.id) { mutableStateOf(false) }
    var step by remember(w.id) { mutableStateOf(HoldToRun.JOG_STEPS_MM[1]) }
    val held = model.holding == w.id
    val free = model.holding == null && model.canOrder
    Title(if (jog) tr("Mover a mano") else tr("Disparo de prueba"))
    if (!confirmed) {
        OutlinedButton({ asking = true }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(if (jog) tr("Mover a mano") else tr("Disparo de prueba")) }
    } else {
        Text(tr("Mantenga pulsado el botón: la máquina solo se mueve mientras lo pulsa y se para al soltarlo."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (jog) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Paso (mm)"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                HoldToRun.JOG_STEPS_MM.forEach { mm -> TextButton({ step = mm }, enabled = !held) { Text((if (mm == step) "• " else "") + mm.toString(), color = if (mm == step) Forge.Amber else Forge.Text) } }
            }
            listOf("x", "y", "z").forEach { axis ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-1.0, 1.0).forEach { sign ->
                        HeldButton(
                            (if (sign < 0) "−" else "+") + axis.uppercase(), enabled = free || held, active = held, modifier = Modifier.weight(1f),
                            down = { model.holdDown(w, HoldToRun.JOG_ROUTE) { hold -> HoldToRun.jogBody(axis, sign * step, HoldToRun.JOG_FEED, hold) } },
                            up = { model.holdUp() },
                        )
                    }
                }
            }
        } else {
            Text(trf("Pulso de %s %% durante %s s.", HoldToRun.FIRE_POWER_PCT.toString(), HoldToRun.FIRE_SECONDS.toString()), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            HeldButton(
                tr("Mantener para disparar"), enabled = free || held, active = held, modifier = Modifier.fillMaxWidth(),
                down = { model.holdDown(w, HoldToRun.FIRE_ROUTE) { hold -> HoldToRun.fireBody(HoldToRun.FIRE_POWER_PCT, HoldToRun.FIRE_SECONDS, hold) } },
                up = { model.holdUp() },
            )
        }
        TextButton({ model.holdUp(); confirmed = false }) { Text(tr("Terminar")) }
    }
    if (asking) {
        AskAgain(
            if (jog) tr("Mover a mano") else tr("Disparo de prueba"),
            if (jog) tr("¿Mover la máquina a mano desde el móvil? Compruebe que nadie está en la zona de trabajo y que ve la máquina.") else tr("¿Disparar el láser desde el móvil? Compruebe que la tapa está cerrada, que el aire funciona y que ve la máquina."),
            tr("CONFIRMAR"), tr("Cancelar"), true,
            onConfirm = { asking = false; confirmed = true }, onDismiss = { asking = false },
        )
    }
}
