// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/Eh3dActivity.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the one activity: the theme, the language, the back button and what to show (the address and sign-in, or the app).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.Manifest
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import es.electrohobby3d.eh3d.update.AppUpdateViewModel

class Eh3dActivity : ComponentActivity() {
    private val model: Eh3dViewModel by viewModels()

    private val askNotices = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // the order that waits for the phone's own lock; it runs only when the person unlocked
    private var afterLock: ((Boolean) -> Unit)? = null
    private val lockScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val go = afterLock
        afterLock = null
        go?.invoke(result.resultCode == RESULT_OK)
    }

    /** Runs [action] after the phone's own unlock when [PhoneLock] asks for it; a cancelled unlock runs nothing and says so; a phone with no screen lock is warned and asked to confirm. */
    fun withPhoneLock(model: Eh3dViewModel, action: () -> Unit) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        when (PhoneLock.gate(model.askPhoneLock, keyguard?.isDeviceSecure == true)) {
            LockGate.Run -> action()
            LockGate.Confirm -> model.askWithoutLock(action)
            LockGate.Ask -> unlock(model, keyguard, action)
        }
    }

    private fun unlock(model: Eh3dViewModel, keyguard: KeyguardManager?, action: () -> Unit) {
        val title = tr("Confirmar la orden")
        val text = tr("Confirme con el desbloqueo del móvil.")
        // from Android 11 the system's own question offers the fingerprint or the face, and always the PIN, pattern or password
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricPrompt.Builder(this).setTitle(title).setDescription(text)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build().authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { action() }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { model.lockNotConfirmed() }
                })
            return
        }
        // before that: the screen of the phone's own lock (PIN, pattern or password)
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(title, text)
        if (intent == null) { model.lockNotConfirmed(); return }
        afterLock = { ok -> if (ok) action() else model.lockNotConfirmed() }
        lockScreen.launch(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tr.init(this)
        Forge.init(this)
        if (Build.VERSION.SDK_INT >= 33) askNotices.launch(Manifest.permission.POST_NOTIFICATIONS)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) model.setVisible(true) else if (event == Lifecycle.Event.ON_STOP) model.setVisible(false)
        })
        setContent {
            // from Android 12 the overlays of other apps are hidden while this window is in front, as long as the protection is on
            androidx.compose.runtime.LaunchedEffect(model.filterObscured) { if (Build.VERSION.SDK_INT >= 31) window.setHideOverlayWindows(model.filterObscured) }
            // the bars of the system and the window behind the screens take the background of the theme, with dark icons on a light one
            androidx.compose.runtime.LaunchedEffect(Forge.theme) { paintWindow() }
            androidx.compose.runtime.CompositionLocalProvider(LocalFilterObscured provides model.filterObscured) { Eh3dTheme { Root(model) } }
        }
    }

    @Suppress("DEPRECATION")   // Android 15 and later draws the bars over the window: there these two colours are ignored
    private fun paintWindow() {
        val background = Forge.Background.toArgb()
        window.setBackgroundDrawable(ColorDrawable(background))
        window.statusBarColor = background
        window.navigationBarColor = background
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = Forge.theme.light
        bars.isAppearanceLightNavigationBars = Forge.theme.light
    }

    private var droppingGesture = false

    /** A touch that reaches the window while another app draws over it is dropped (except on a STOP button), as long as the protection is on: see [ObscuredTouchPolicy]. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            droppingGesture = ObscuredTouchPolicy.dropsOutsideStop(ev.flags, model.filterObscured, ev.rawX, ev.rawY)
        }
        if (droppingGesture) {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP || ev.actionMasked == android.view.MotionEvent.ACTION_CANCEL) droppingGesture = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }
}

/** Runs [action] after the phone's own lock when the switch of [model] asks for it (see [PhoneLock]); outside the activity of the app nothing runs while the lock is asked. */
fun Context.withPhoneLock(model: Eh3dViewModel, action: () -> Unit) {
    var context: Context? = this
    while (context is ContextWrapper && context !is Eh3dActivity) context = context.baseContext
    val activity = context as? Eh3dActivity
    if (activity != null) activity.withPhoneLock(model, action) else if (!model.askPhoneLock) action()
}

@Composable
private fun Root(model: Eh3dViewModel) {
    val updates: AppUpdateViewModel = viewModel()
    BackHandler(enabled = model.phase == Phase.SignedIn && model.stack.size > 1) { model.back() }
    // the mark first, as in the apps of the other programs, and then what the phase of the app asks for
    var splash by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
    if (splash) {
        Eh3dSplash { splash = false }
        return
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // a kept session connects by itself: the permission is offered here too (the entry screen has its own card, for the address being typed)
        if (model.phase == Phase.Booting || model.phase == Phase.SignedIn) LocalNetworkCard(rememberLocalNetworkAccess(model.origin) { model.localNetworkGranted() }, Modifier.padding(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (model.phase) {
                Phase.Booting -> RestoringScreen()
                Phase.SignedOut, Phase.FirstSetup -> EntryScreen(model)
                Phase.SignedIn -> AppFrame(model)
            }
        }
    }
    // the update is only looked for, never installed, without the person asking
    androidx.compose.runtime.LaunchedEffect(model.phase) {
        if (model.phase == Phase.SignedIn) {
            updates.checkForUpdate()
            if (model.checkServerApp) updates.checkServer(model.serverClient)
        }
    }
    if (model.phase == Phase.SignedIn) ServerUpdateNotice(model, updates)
    model.renewedCertificate?.let { shown ->
        val context = LocalContext.current
        AskAgain(
            tr("El servidor muestra un certificado nuevo"),
            trf("El certificado de %s ha cambiado y el sistema del teléfono confía en el nuevo. Puede ser una renovación normal. Clave nueva: %s", shown.host, shown.pin) + "\n\n" +
                tr("Hasta que lo acepte no se envía nada a este servidor, tampoco una parada de emergencia: use la parada física de la máquina. Acéptelo solo si sabe que el certificado se ha renovado."),
            tr("ACEPTAR EL CERTIFICADO"), tr("No aceptar"), true,
            onConfirm = { context.withPhoneLock(model) { model.acceptRenewedCertificate(shown) } }, onDismiss = { model.declineRenewedCertificate() },
        )
    }
    // a phone with no screen lock: the order waits for this confirmation instead of the unlock
    model.withoutLock?.let { action ->
        AskAgain(tr("Sin bloqueo de pantalla"), tr("Este móvil no tiene bloqueo de pantalla (PIN, patrón, huella o cara): cualquiera que lo coja puede hacer esto. Se recomienda poner uno en los ajustes del móvil. ¿Continuar de todos modos?"), tr("CONFIRMAR"), tr("Cancelar"), true, onConfirm = { model.dismissWithoutLock(); action() }, onDismiss = { model.dismissWithoutLock() })
    }
}
