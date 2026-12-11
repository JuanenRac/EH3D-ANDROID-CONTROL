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
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import es.electrohobby3d.eh3d.update.AppUpdateViewModel

class Eh3dActivity : ComponentActivity() {
    private val model: Eh3dViewModel by viewModels()

    private val askNotices = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // the order that waits for the phone's own lock; it runs only when the person unlocked
    private var afterLock: (() -> Unit)? = null
    private val lockScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val go = afterLock
        afterLock = null
        if (result.resultCode == RESULT_OK) go?.invoke()
    }

    /** Runs [action] after the phone's PIN, pattern or password when the switch asks for it and the phone has a lock; a cancelled lock runs nothing. */
    fun withPhoneLock(enabled: Boolean, action: () -> Unit) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!PhoneLock.needed(enabled, keyguard?.isDeviceSecure == true)) { action(); return }
        // the screen of the phone's own lock (PIN, pattern or password): no fingerprint or face is offered
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(tr("Confirmar la orden"), tr("Desbloquee con el PIN, el patrón o la contraseña del móvil.")) ?: return
        afterLock = action
        lockScreen.launch(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tr.init(this)
        if (Build.VERSION.SDK_INT >= 33) askNotices.launch(Manifest.permission.POST_NOTIFICATIONS)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) model.setVisible(true) else if (event == Lifecycle.Event.ON_STOP) model.setVisible(false)
        })
        setContent {
            // from Android 12 the overlays of other apps are hidden while this window is in front, as long as the protection is on
            androidx.compose.runtime.LaunchedEffect(model.filterObscured) { if (Build.VERSION.SDK_INT >= 31) window.setHideOverlayWindows(model.filterObscured) }
            androidx.compose.runtime.CompositionLocalProvider(LocalFilterObscured provides model.filterObscured) { Eh3dTheme { Root(model) } }
        }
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
    if (activity != null) activity.withPhoneLock(model.askPhoneLock, action) else if (!model.askPhoneLock) action()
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
    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        when (model.phase) {
            Phase.Booting -> RestoringScreen()
            Phase.SignedOut, Phase.FirstSetup -> EntryScreen(model)
            Phase.SignedIn -> AppFrame(model)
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
}
