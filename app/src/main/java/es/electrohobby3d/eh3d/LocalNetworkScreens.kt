// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/LocalNetworkScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - asks for the permission of the local network, saying first what it is for, and says while it is missing. Nothing is held back by it: a server on the Internet or through a
// VPN does not need it, so the action asked for goes on whatever the person answers. Nothing here has run on a phone.
package es.electrohobby3d.eh3d

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import es.electrohobby3d.eh3d.model.LocalNetwork

/** True while the system wants the permission for [address] and has not given it. */
fun localNetworkMissing(context: Context, address: String): Boolean =
    LocalNetwork.missing(Build.VERSION.SDK_INT, ContextCompat.checkSelfPermission(context, LocalNetwork.PERMISSION) == PackageManager.PERMISSION_GRANTED, address)

/** The words for a server that could not be reached while the permission is missing. */
fun localNetworkMissingText(): String = tr("Falta el permiso de red local («Dispositivos cercanos»): Android no deja a la app llegar a tu servidor. Concédalo y vuelva a conectar.")

/** What a screen needs of the permission: whether it is missing, whether the system no longer asks, and how to ask before doing something. */
class LocalNetworkAccess(val missing: Boolean, val blocked: Boolean, val ask: () -> Unit, private val askThen: (() -> Unit) -> Unit) {
    /** Runs [action] at once, or after the person has answered the question of the system when the permission is missing. */
    fun before(action: () -> Unit) { if (missing) askThen(action) else action() }
}

private fun Context.activity(): Activity? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

/** [onGranted] runs when the permission is given with nothing waiting for it, here or in the settings of the phone; what was waiting runs instead of it. */
@Composable
fun rememberLocalNetworkAccess(address: String, onGranted: () -> Unit): LocalNetworkAccess {
    val context = LocalContext.current
    var looked by remember { mutableStateOf(0) }
    var blocked by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    val missing = remember(address, looked) { localNetworkMissing(context, address) }
    // what the last look said, out of the composition: the answer of the system arrives just before the screen resumes, and that must not count it twice
    val last = remember(address) { booleanArrayOf(missing) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // no rationale after a refusal: the system will not ask again, only its settings can give it
        blocked = !granted && context.activity()?.shouldShowRequestPermissionRationale(LocalNetwork.PERMISSION) == false
        last[0] = localNetworkMissing(context, address)
        looked++
        val then = waiting
        waiting = null
        if (then != null) then() else if (granted) onGranted()
    }
    // back from the settings of the phone
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = localNetworkMissing(context, address)
        if (now != last[0]) { last[0] = now; looked++; if (!now) onGranted() }
    }
    return LocalNetworkAccess(missing, blocked, { launcher.launch(LocalNetwork.PERMISSION) }, { then -> waiting = then; launcher.launch(LocalNetwork.PERMISSION) })
}

/** What the permission is for and the way to give it; nothing while it is not missing. */
@Composable
fun LocalNetworkCard(access: LocalNetworkAccess, modifier: Modifier = Modifier) {
    if (!access.missing) return
    val context = LocalContext.current
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title(tr("Permiso de red local"))
            Text(tr("Tu servidor EH3D suele estar en la misma red que este teléfono (Wi-Fi). Desde Android 17 la app necesita tu permiso para conectar con él. Sin el permiso no hay conexión, ni estado de las máquinas, ni botón de parada que llegue."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            Text(tr("En los ajustes del teléfono figura como «Dispositivos cercanos». Con una VPN o con un servidor en Internet puede no hacer falta."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            if (access.blocked) {
                TextButton({ context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }) { Text(tr("Abrir los ajustes")) }
            } else {
                TextButton(access.ask) { Text(tr("Permitir")) }
            }
        }
    }
}
