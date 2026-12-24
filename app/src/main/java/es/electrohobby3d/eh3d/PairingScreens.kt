// EH3D-ANDROID-CONTROL - pairing the phone with the server by the QR code of Studio (`eh3d-pin:...`): the key of the certificate of the server is kept, and from then on a secure
// connection is accepted only with it (also when the installation uses its own authority). The pinning has a switch, on by default.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
package es.electrohobby3d.eh3d

import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import es.electrohobby3d.eh3d.network.ServerTrust

/** The host of the address of the server (`https://host:port`), or "" when there is none. */
fun hostOf(origin: String): String = runCatching { java.net.URI(origin.trim()).host.orEmpty() }.getOrDefault("")

@Composable
fun PairingCard(model: Eh3dViewModel, host: String = hostOf(model.origin)) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var pinning by remember { mutableStateOf(ServerTrust.pinning) }
    var kept by remember(host) { mutableStateOf(ServerTrust.pinsOf(host)) }
    var said by remember { mutableStateOf("") }
    // the camera reads the code and only fills the box: the person still presses Emparejar, which checks the host
    val scan = rememberLauncherForActivityResult(ScanContract()) { result ->
        val read = result.contents
        if (read.isNullOrBlank()) said = tr("No se leyó ningún código.") else { text = read.trim(); said = "" }
    }
    Card {
        Title(tr("Emparejar con el servidor"))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Anclar el certificado del servidor"), Modifier.weight(1f), color = Forge.Text)
            Switch(pinning, { on -> if (on) { pinning = true; ServerTrust.choosePinning(true) } else context.withPhoneLock(model) { pinning = false; ServerTrust.choosePinning(false) } })
        }
        Text(tr("Activado por defecto. Apagado, el móvil confía en las autoridades del sistema y no guarda la clave del servidor."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (host.isEmpty()) {
            Text(tr("Primero indique la dirección del servidor."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            return@Card
        }
        Text(tr("Escanee el código QR de Studio con la cámara o pegue su texto (eh3d-pin:...). El móvil solo aceptará el certificado del servidor con esa clave."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        OutlinedButton({
            scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(tr("Apunte la cámara al código QR de Studio")).setBeepEnabled(false))
        }, modifier = Modifier.fillMaxWidth()) { Text(tr("Escanear el código QR con la cámara")) }
        OutlinedTextField(text, { text = it }, label = { Text(tr("Texto del código QR")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton({
            context.withPhoneLock(model) {
                if (ServerTrust.pair(host, text)) { said = tr("Emparejado: se aceptará el certificado con esa clave."); text = ""; kept = ServerTrust.pinsOf(host) }
                else said = tr("Ese texto no es un código de emparejamiento de EH3D para este servidor.")
            }
        }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(tr("Emparejar")) }
        if (said.isNotEmpty()) Text(said, color = Forge.Amber, style = MaterialTheme.typography.bodySmall)
        kept.forEach { pin -> Text(pin, color = Forge.Dim, style = MaterialTheme.typography.bodySmall) }
        if (kept.isNotEmpty()) TextButton({ context.withPhoneLock(model) { ServerTrust.forget(host); kept = emptyList() } }) { Text(tr("Olvidar el emparejamiento")) }
    }
}
