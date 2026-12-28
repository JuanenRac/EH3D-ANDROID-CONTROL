// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/NodeUpdateScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the firmware updates of the drilling nodes on the More page, for an administrator: the registered nodes, the version one of them runs and the update of one of them.
// The update is two steps: the server checks the image and its signature, and the person confirms that very image with the password (and the code) typed again, behind the phone's lock.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import es.electrohobby3d.eh3d.model.Identity
import es.electrohobby3d.eh3d.model.UpdateNode
import es.electrohobby3d.eh3d.model.NodeUpdateList

@Composable
fun NodeUpdatesCard(model: Eh3dViewModel, list: NodeUpdateList) {
    Card {
        Title(tr("Firmware de los nodos de taladrado"))
        Text(tr("Se actualiza con la imagen y la firma de una versión publicada: el servidor las comprueba y el nodo se reinicia. Los nodos se registran en EH3D-STUDIO."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (list.nodes.isEmpty()) Text(tr("No hay ningún nodo registrado para actualizaciones."), color = Forge.Text)
        list.nodes.forEach { node ->
            Text(node.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
            val kind = when (node.kind) {
                "bungard" -> tr("Nodo de taladrado")
                "aux" -> tr("Nodo auxiliar de taladrado")
                else -> node.kind
            }
            Text(kind + " · " + trf("Placa %s · máquina %s", node.board, node.machine), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            model.updateNodeInfos[node.id]?.let { info ->
                Text(trf("Versión instalada: %s", info.version), color = Forge.Text)
                if (info.takesUpdates) Text(tr("El nodo admite actualizaciones desde el servidor."), color = Forge.Green, style = MaterialTheme.typography.bodySmall)
                else Text(tr("El nodo no admite actualizaciones desde el servidor: actívelas en su panel."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            }
            model.updateNodeErrors[node.id]?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
            OutlinedButton({ model.readUpdateNode(node.id) }, enabled = node.id !in model.updateNodeReading) { Text(tr("Leer la versión")) }
            if (node.changed.isNotEmpty()) Text(trf("Atención: el nodo muestra otro certificado (%s) que el confirmado (%s). No se le ha enviado nada. Si el cambio es suyo, revoque el nodo y regístrelo otra vez en EH3D-STUDIO.", node.changed, node.confirmed), color = Forge.Danger)
            val flash = model.nodeFlash
            if (flash?.node == node.id) { if (node.needsCertificate) NodeCertificateSteps(model, node, flash) else NodeFlashSteps(model, node, flash) }
            else if (node.changed.isEmpty()) OutlinedButton({ model.chooseNodeUpdate(node.id) }, enabled = flash?.busy != true) { Text(tr("Actualizar firmware")) }
        }
    }
}

@Composable
private fun NodeFlashSteps(model: Eh3dViewModel, node: UpdateNode, flash: NodeFlash) {
    val context = LocalContext.current
    val image = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.pickNodeImage(uri) }
    val signature = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.pickNodeSignature(uri) }
    var asking by remember(flash.checked) { mutableStateOf(false) }
    OutlinedButton({ image.launch(arrayOf("*/*")) }, enabled = !flash.busy) { Text(tr("Elegir la imagen (.bin)")) }
    if (flash.imageName.isNotEmpty()) Text(trf("Imagen: %s", flash.imageName), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ signature.launch(arrayOf("*/*")) }, enabled = !flash.busy) { Text(tr("Elegir la firma (.sig)")) }
    if (flash.signatureName.isNotEmpty()) Text(trf("Firma: %s", flash.signatureName), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ model.checkNodeImage() }, enabled = !flash.busy && flash.image != null && flash.signature.isNotEmpty()) { Text(tr("Comprobar la imagen")) }
    flash.checked?.let { checked ->
        Text(trf("Pasa de la versión %s a la %s (placa %s).", checked.fromVersion, checked.version, checked.board), color = Forge.Text)
        Text(tr("El servidor guarda la imagen comprobada diez minutos. Aún no se ha escrito nada en el nodo."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        Button({ asking = true }, enabled = !flash.busy) { Text(tr("Actualizar el nodo")) }
    }
    if (flash.busy) Text(tr("Esperando al servidor: no cierre la app."), color = Forge.Amber, style = MaterialTheme.typography.bodySmall)
    if (flash.done) Text(tr("El nodo se está reiniciando. Lea la versión dentro de un momento para comprobarlo."), color = Forge.Green)
    flash.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    TextButton({ model.chooseNodeUpdate(null) }, enabled = !flash.busy) { Text(tr("Cerrar")) }

    val checked = flash.checked
    if (asking && checked != null) {
        AskIdentity(
            model, node.name, trf("El nodo escribirá la versión %s y se reiniciará. No apague la máquina ni el nodo mientras tanto.", checked.version), tr("Actualizar el nodo"),
            onDismiss = { asking = false },
        ) { identity ->
            asking = false
            context.withPhoneLock(model) { model.sendNodeImage(identity) }
        }
    }
}

/** An `https` node whose certificate nobody has confirmed: its fingerprint is shown whole, and it is trusted only after the person says it is the one of the panel of the node. */
@Composable
private fun NodeCertificateSteps(model: Eh3dViewModel, node: UpdateNode, flash: NodeFlash) {
    val context = LocalContext.current
    var asking by remember(flash.certificate) { mutableStateOf(false) }
    Text(tr("El certificado del nodo aún no está confirmado: compruébelo antes de actualizar."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ model.readNodeCertificate() }, enabled = !flash.busy) { Text(tr("Ver el certificado")) }
    flash.certificate?.let { shown ->
        Text(tr("Huella que muestra el nodo (SHA-256). Compárela con la que muestra el panel del nodo y confírmela solo si es la misma."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        Text(shown, color = Forge.Text)
        Button({ asking = true }, enabled = !flash.busy) { Text(tr("Confirmar el certificado")) }
    }
    flash.error?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
    TextButton({ model.chooseNodeUpdate(null) }, enabled = !flash.busy) { Text(tr("Cerrar")) }
    val shown = flash.certificate
    if (asking && shown != null) {
        AskIdentity(model, node.name, tr("Huella que muestra el nodo (SHA-256). Compárela con la que muestra el panel del nodo y confírmela solo si es la misma.") + "\n\n" + shown, tr("Confirmar el certificado"), onDismiss = { asking = false }) { identity ->
            asking = false
            context.withPhoneLock(model) { model.confirmNodeCertificate(identity) }
        }
    }
}

/** The password of the login, and the code of the second step when the person has it on, typed for this one action and forgotten with the question. */
@Composable
private fun AskIdentity(model: Eh3dViewModel, title: String, text: String, confirm: String, onDismiss: () -> Unit, onTyped: (Identity) -> Unit) {
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val second = model.twoStep.status?.enabled
    val ready = password.isNotEmpty() && (second != true || code.isNotBlank())
    AskAgain(
        title, text, confirm, tr("Cancelar"), true,
        onConfirm = { if (ready) onTyped(Identity(password, code)) },
        onDismiss = onDismiss,
        fields = {
            Text(tr("El servidor pide otra vez la contraseña y, si tiene el segundo paso, un código."), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Contraseña")) },
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            if (second != false) OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Código de la app de autenticación o código de recuperación")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        },
    )
}
