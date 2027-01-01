// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/update/AppUpdateViewModel.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - Lifecycle-aware application update state.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import es.electrohobby3d.eh3d.tr
import es.electrohobby3d.eh3d.network.Eh3dApi
import es.electrohobby3d.eh3d.trf
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The update UI never reports an update as installed: Android owns that final step. */
sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val update: AvailableUpdate) : AppUpdateState
    data class Downloading(val update: AvailableUpdate, val progress: Int?) : AppUpdateState
    data class InstallPermissionRequired(val update: AvailableUpdate) : AppUpdateState
    data object Installing : AppUpdateState
    data class Failed(val message: String) : AppUpdateState
}

/** The version the person's own server offers. Nothing is downloaded until the person accepts it. */
sealed interface ServerUpdateState {
    data object Idle : ServerUpdateState
    data object Checking : ServerUpdateState
    data object UpToDate : ServerUpdateState
    data class Available(val app: ServerApp) : ServerUpdateState
    data class Downloading(val app: ServerApp, val progress: Int?) : ServerUpdateState
    data class InstallPermissionRequired(val app: ServerApp) : ServerUpdateState
    data object Installing : ServerUpdateState
    data class Failed(val message: String) : ServerUpdateState
}

/**
 * What is shown once the app is in front again after the installer of Android was opened: an app that was replaced does not come back, so an installer still
 * "open" was closed without installing and the same version is offered again.
 */
fun afterInstaller(state: ServerUpdateState, offered: ServerApp?): ServerUpdateState =
    if (state != ServerUpdateState.Installing) state else offered?.let { ServerUpdateState.Available(it) } ?: ServerUpdateState.Idle

fun afterInstaller(state: AppUpdateState, offered: AvailableUpdate?): AppUpdateState =
    if (state != AppUpdateState.Installing) state else offered?.let { AppUpdateState.Available(it) } ?: AppUpdateState.Idle

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {
    private var serverInstalling: ServerApp? = null
    private var installing: AvailableUpdate? = null
    private val updater = GitHubReleaseUpdater(application.applicationContext)
    private val mutableState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    private val downloading = java.util.concurrent.atomic.AtomicBoolean(false)
    val state: StateFlow<AppUpdateState> = mutableState.asStateFlow()
    private val mutableServer = MutableStateFlow<ServerUpdateState>(ServerUpdateState.Idle)
    val server: StateFlow<ServerUpdateState> = mutableServer.asStateFlow()

    /**
     * Asks the server whether it has a newer version; it only reads, never downloads. The check made when the app is opened ([asked] false) says nothing when there is
     * none or when the server cannot be asked (an older server has no such route); the one the person asks for says what happened.
     */
    fun checkServer(api: Eh3dApi, asked: Boolean = false) {
        val now = mutableServer.value
        if (now is ServerUpdateState.Checking || now is ServerUpdateState.Downloading) return
        viewModelScope.launch {
            mutableServer.value = ServerUpdateState.Checking
            mutableServer.value = try {
                val found = updater.checkServer(api)
                if (found != null) ServerUpdateState.Available(found) else if (asked) ServerUpdateState.UpToDate else ServerUpdateState.Idle
            } catch (error: java.io.IOException) {
                if (asked) ServerUpdateState.Failed(trf("No se pudo preguntar a su servidor por la app: %s", error.message ?: "error de red")) else ServerUpdateState.Idle
            }
        }
    }

    /** Called only after the person accepts the version of the server. */
    fun installFromServer(api: Eh3dApi, app: ServerApp) {
        if (!downloading.compareAndSet(false, true)) return
        mutableServer.value = ServerUpdateState.Downloading(app, null)
        viewModelScope.launch {
            val result = try {
                updater.downloadFromServer(api, app) { progress -> mutableServer.value = ServerUpdateState.Downloading(app, progress) }
            } finally { downloading.set(false) }
            when (result) {
                is UpdateDownloadResult.Failed -> mutableServer.value = ServerUpdateState.Failed(result.message)
                is UpdateDownloadResult.ReadyToInstall -> {
                    if (updater.canRequestPackageInstalls()) {
                        serverInstalling = app
                        mutableServer.value = ServerUpdateState.Installing
                        updater.launchSystemInstaller(result.apk)
                    } else {
                        mutableServer.value = ServerUpdateState.InstallPermissionRequired(app)
                    }
                }
            }
        }
    }

    /** "Not now": the offer is put away until the app is opened again or the person asks. */
    fun dismissServer() {
        mutableServer.value = ServerUpdateState.Idle
    }

    /** Back from the permission screen of Android with a version of the server waiting: checked again, then the installer. */
    fun resumeServerInstall() {
        mutableServer.value = afterInstaller(mutableServer.value, serverInstalling)
        val waiting = mutableServer.value as? ServerUpdateState.InstallPermissionRequired ?: return
        if (!updater.canRequestPackageInstalls()) return
        val apk = updater.cachedServerApk(waiting.app)
        if (apk == null) {
            mutableServer.value = ServerUpdateState.Failed(tr("La actualización descargada ya no está disponible o no es válida. Vuelve a comprobar si hay actualizaciones."))
            return
        }
        serverInstalling = waiting.app
        mutableServer.value = ServerUpdateState.Installing
        updater.launchSystemInstaller(apk)
    }

    /** Safe to call at startup: it only reads release metadata, never downloads an APK. */
    fun checkForUpdate() {
        if (mutableState.value is AppUpdateState.Checking) return
        viewModelScope.launch {
            mutableState.value = AppUpdateState.Checking
            mutableState.value = when (val result = updater.checkForUpdate()) {
                UpdateCheckResult.UpToDate -> AppUpdateState.UpToDate
                is UpdateCheckResult.Available -> AppUpdateState.Available(result.update)
                is UpdateCheckResult.Failed -> AppUpdateState.Failed(result.message)
            }
        }
    }

    /** Called only after the operator explicitly chooses "Descargar e instalar". */
    fun downloadAndInstall(update: AvailableUpdate) {
        // A second tap while a download runs would start another one over the same file: the first claim is made at once, before the first byte arrives.
        if (!downloading.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                updater.download(update) { progress -> mutableState.value = AppUpdateState.Downloading(update, progress) }
            } finally { downloading.set(false) }
            when (result) {
                is UpdateDownloadResult.Failed -> mutableState.value = AppUpdateState.Failed(result.message)
                is UpdateDownloadResult.ReadyToInstall -> {
                    if (updater.canRequestPackageInstalls()) {
                        installing = update
                        mutableState.value = AppUpdateState.Installing
                        updater.launchSystemInstaller(result.apk)
                    } else {
                        mutableState.value = AppUpdateState.InstallPermissionRequired(update)
                    }
                }
            }
        }
    }

    fun openInstallPermissionSettings() = updater.openInstallPermissionSettings()

    /**
     * Called when EH3D Control returns to the foreground after its
     * per-app unknown-sources permission screen. The APK was verified before
     * that screen was opened and is verified again here before launch.
     */
    fun resumeInstallAfterPermissionApproval() {
        mutableState.value = afterInstaller(mutableState.value, installing)
        val permissionState = mutableState.value as? AppUpdateState.InstallPermissionRequired ?: return
        if (!updater.canRequestPackageInstalls()) return
        val apk = updater.cachedInstallableApk()
        if (apk == null) {
            mutableState.value = AppUpdateState.Failed(
                tr("La actualización descargada ya no está disponible o no es válida. Vuelve a comprobar si hay actualizaciones."),
            )
            return
        }
        installing = permissionState.update
        mutableState.value = AppUpdateState.Installing
        updater.launchSystemInstaller(apk)
    }

    /** Hides a startup prompt; Settings can always issue a new explicit check. */
    fun dismiss() {
        mutableState.value = AppUpdateState.Idle
    }
}
