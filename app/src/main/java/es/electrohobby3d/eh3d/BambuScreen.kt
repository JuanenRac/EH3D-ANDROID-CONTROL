// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/BambuScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.BambuOrders
import es.electrohobby3d.eh3d.model.WorkMachine

/** An order that waits for the second touch. */
private data class BambuAsk(val question: String, val name: String, val body: String)

/**
 * The certificate of a Bambu printer that the server remembers, shown only when the machine says there is one. Only an administrator can make the server forget it, after being asked twice and
 * after the lock of the phone; whoever else sees only why the server refuses a printer that shows another certificate.
 */
@Composable
fun BambuCertificateBlock(w: WorkMachine, model: Eh3dViewModel) {
    if (!w.certificateRemembered) return
    val context = androidx.compose.ui.platform.LocalContext.current
    var asking by remember { mutableStateOf(false) }
    if (!model.canAdmin) {
        Text(tr("El servidor recuerda el certificado de esta impresora. Solo un administrador puede hacer que lo olvide."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        return
    }
    Text(
        tr("El servidor recuerda el certificado de esta impresora y rechaza cualquier otro. Olvídalo solo si has cambiado o restablecido la impresora a propósito: se confiará en el siguiente certificado que muestre."),
        color = Forge.Dim, style = MaterialTheme.typography.bodySmall,
    )
    OutlinedButton({ asking = true }, enabled = model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(tr("Olvidar el certificado")) }
    if (asking) {
        AskAgain(
            tr("Olvidar el certificado"), tr("¿Olvidar el certificado de esta impresora? Se confiará en el siguiente que muestre."), tr("OLVIDAR"), tr("No olvidar"), true,
            onConfirm = { asking = false; context.withPhoneLock(model) { model.bambuForgetCertificate(w) } }, onDismiss = { asking = false },
        )
    }
}

/**
 * The orders of a Bambu printer, for an operator: only the groups the server opens are drawn, and heating, pause and stop are asked twice. The server gives them only to its simulated printer so far.
 */
@Composable
fun BambuOrdersBlock(w: WorkMachine, model: Eh3dViewModel) {
    if (!model.canOperate) return
    val context = androidx.compose.ui.platform.LocalContext.current
    // every order but the stop of the print waits for the phone's own lock when it is asked (Settings)
    val send: (String, String) -> Unit = { name, body -> if (body == BambuOrders.printBody("stop")) model.bambuOrder(w, name, body) else context.withPhoneLock(model) { model.bambuOrder(w, name, body) } }
    val state = w.bambu
    if (!state.any) {
        Text(tr("Las órdenes a esta impresora están apagadas en el servidor."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        return
    }
    var fan by remember { mutableStateOf("") }
    var bed by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("") }
    var seconds by remember { mutableStateOf("") }
    var asked by remember { mutableStateOf<BambuAsk?>(null) }
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
    Title(tr("Órdenes Bambu Lab"))
    if (state.lightFan) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ send("light", BambuOrders.lightBody(true)) }, enabled = model.canOrder) { Text(tr("Encender la luz")) }
            OutlinedButton({ send("light", BambuOrders.lightBody(false)) }, enabled = model.canOrder) { Text(tr("Apagar la luz")) }
        }
        val percent = BambuOrders.wholeWithin(fan, 0, 100)
        OutlinedTextField(fan, { fan = it }, label = { Text(tr("Ventilador de pieza (0 a 100 %)")) }, keyboardOptions = numbers, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton({ percent?.let { send("fan", BambuOrders.fanBody(it)) } }, enabled = model.canOrder && percent != null) { Text(tr("Fijar el ventilador")) }
    }
    if (state.temperature) {
        val max = if (bed) state.bedMaxC else state.nozzleMaxC
        val targetC = BambuOrders.wholeWithin(target, 0, max)
        val time = BambuOrders.wholeWithin(seconds, 1, state.heatMaxS)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ bed = false }) { Text(tr("Boquilla"), color = if (bed) Forge.Dim else Forge.Amber) }
            TextButton({ bed = true }) { Text(tr("Cama"), color = if (bed) Forge.Amber else Forge.Dim) }
        }
        OutlinedTextField(target, { target = it }, label = { Text(trf("Temperatura en °C (0 apaga, hasta %d)", max)) }, keyboardOptions = numbers, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(seconds, { seconds = it }, label = { Text(trf("Segundos encendido (hasta %d)", state.heatMaxS)) }, keyboardOptions = numbers, singleLine = true, modifier = Modifier.fillMaxWidth())
        val question = tr("¿Enviar esta temperatura a la impresora?")
        OutlinedButton(
            { targetC?.let { asked = BambuAsk(question, "temperature", BambuOrders.temperatureBody(if (bed) "bed" else "nozzle", it, time ?: 0)) } },
            enabled = model.canOrder && targetC != null && (targetC == 0 || time != null),
        ) { Text(tr("Enviar la temperatura")) }
    }
    if (state.printControl) {
        val pause = tr("¿Pausar la impresión?")
        val stop = tr("¿Detener la impresión? No se puede reanudar.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ asked = BambuAsk(pause, "print", BambuOrders.printBody("pause")) }) { Text(tr("Pausar la impresión")) }
            OutlinedButton({ asked = BambuAsk(stop, "print", BambuOrders.printBody("stop")) }) { Text(tr("Detener la impresión")) }
        }
    }
    val ask = asked
    if (ask != null) {
        AskAgain(
            tr("Órdenes Bambu Lab"), ask.question, tr("ENVIAR"), tr("No enviar"), true,
            onConfirm = { asked = null; send(ask.name, ask.body) }, onDismiss = { asked = null },
        )
    }
}
