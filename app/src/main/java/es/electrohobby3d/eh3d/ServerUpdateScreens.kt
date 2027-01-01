// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/ServerUpdateScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - a newer version of the app offered by the person's own server: the notice and the block of the More page.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import es.electrohobby3d.eh3d.update.AppUpdateViewModel
import es.electrohobby3d.eh3d.update.ServerUpdateState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** The notice shown when the app finds, on opening, that its server has a newer version: install it or not now. */
@Composable
fun ServerUpdateNotice(model: Eh3dViewModel, updates: AppUpdateViewModel) {
    val state by updates.server.collectAsState()
    var closed by remember { mutableStateOf(false) }
    val offer = (state as? ServerUpdateState.Available)?.app
    LaunchedEffect(offer?.versionCode) { if (offer != null) closed = false }
    // back from the permission screen of Android, or from an installer that was closed
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.resumeServerInstall(); updates.resumeInstallAfterPermissionApproval() }
    if (offer == null || closed) return
    AlertDialog(
        onDismissRequest = { closed = true },
        title = { ObscuredDialogGuard(); Text(tr("Actualización desde su servidor")) },
        text = { Text(trf("Su servidor tiene una versión nueva de la app: %s", offer.version)) },
        confirmButton = { Button({ closed = true; updates.installFromServer(model.serverClient, offer); model.tab(Page.More) }) { Text(tr("Descargar e instalar")) } },
        dismissButton = { TextButton({ closed = true }) { Text(tr("Ahora no")) } },
    )
}

/** The same on the More page: look for it, accept it, and how it goes. */
@Composable
fun ServerUpdateBlock(model: Eh3dViewModel, updates: AppUpdateViewModel) {
    val state by updates.server.collectAsState()
    val look = { updates.checkServer(model.serverClient, asked = true) }
    when (val now = state) {
        ServerUpdateState.Idle -> OutlinedButton({ look() }) { Text(tr("Buscar en el servidor")) }
        ServerUpdateState.Checking -> Text(tr("Buscando…"), color = Forge.Dim)
        ServerUpdateState.UpToDate -> { Text(tr("Su servidor no tiene una versión más nueva."), color = Forge.Green); OutlinedButton({ look() }) { Text(tr("Buscar de nuevo")) } }
        is ServerUpdateState.Available -> {
            Text(trf("Su servidor tiene una versión nueva de la app: %s", now.app.version), color = Forge.Amber)
            Button({ updates.installFromServer(model.serverClient, now.app) }) { Text(tr("Descargar e instalar")) }
        }
        is ServerUpdateState.Downloading -> Text(trf("Descargando… %s", now.progress?.let { "$it %" } ?: ""), color = Forge.Amber)
        is ServerUpdateState.InstallPermissionRequired -> {
            Text(tr("Android pide permitir la instalación desde esta aplicación (una sola vez)."), color = Forge.Text)
            Button({ updates.openInstallPermissionSettings() }) { Text(tr("Abrir el ajuste")) }
        }
        ServerUpdateState.Installing -> Text(tr("Abriendo el instalador de Android…"), color = Forge.Amber)
        is ServerUpdateState.Failed -> { Text(now.message, color = Forge.Danger, style = MaterialTheme.typography.bodyMedium); OutlinedButton({ look() }) { Text(tr("Reintentar")) } }
    }
}
