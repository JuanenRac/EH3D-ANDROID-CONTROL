// =============================================================================
// EH3D-ANDROID-CONTROL - ObscuredTouchPolicy.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import android.view.MotionEvent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import java.util.concurrent.ConcurrentHashMap

/**
 * Protection against a touch given to a button that another app hides (clickjacking). While the switch is on, a touch that reaches the window while another window draws over it is dropped,
 * so Resume, Confirm and the orders to a Bambu printer cannot be pressed through an overlay; from Android 12 the overlays of other apps are also hidden while this app is in front. The STOP
 * buttons are never dropped: an overlay that steals a stop only makes the machine safer. The switch is on by default; it can be turned off in Settings for an overlay that is harmless
 * (a screen filter) and blocks the buttons.
 */
object ObscuredTouchPolicy {
    const val ENABLED_BY_DEFAULT = true
    const val SWITCH = "filter_obscured_touches"

    /** A rectangle on the screen, in pixels (plain numbers, so the rule is tested without Android). */
    data class Zone(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun contains(x: Float, y: Float): Boolean = x >= left && x < right && y >= top && y < bottom
    }

    /** True when a touch with these MotionEvent [flags] is dropped: the window is covered (wholly or in part) and the switch is on. */
    fun drops(flags: Int, enabled: Boolean): Boolean =
        enabled && (flags and (MotionEvent.FLAG_WINDOW_IS_OBSCURED or FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0

    // Where the STOP buttons are on screen. A touch on one is never dropped, so the stop stays reachable even through a covered window.
    private val stopZones = ConcurrentHashMap<Any, Zone>()

    fun setStopZone(key: Any, bounds: Zone) {
        stopZones[key] = bounds
    }

    fun clearStopZone(key: Any) {
        stopZones.remove(key)
    }

    /** True when the touch at ([x], [y]) is dropped: covered window, switch on and the point is not on a STOP button. */
    fun dropsOutsideStop(flags: Int, enabled: Boolean, x: Float, y: Float): Boolean =
        drops(flags, enabled) && stopZones.values.none { it.contains(x, y) }

    /** Marks the composable as a STOP button for [dropsOutsideStop]. */
    fun Modifier.stopTouchZone(): Modifier = composed {
        val key = remember { Any() }
        DisposableEffect(key) { onDispose { clearStopZone(key) } }
        onGloballyPositioned {
            val b = it.boundsInWindow()
            setStopZone(key, Zone(b.left, b.top, b.right, b.bottom))
        }
    }

    /** MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED (API 29); the value is the same where the flag is never set. */
    private const val FLAG_WINDOW_IS_PARTIALLY_OBSCURED = 0x2

    /**
     * Decides, gesture by gesture, whether the touches of one window are dropped: the verdict is taken at the first touch of the gesture and kept until it ends, so a gesture is never cut in half.
     * [action] is the MotionEvent action (masked). Plain numbers, so it is tested without Android. The window of the activity and the window of each dialog each keep their own filter.
     */
    class GestureFilter {
        private var dropping = false

        /** True when this touch is dropped (the caller answers "handled" and does not pass it on). */
        fun shouldDrop(action: Int, flags: Int, enabled: Boolean, x: Float, y: Float): Boolean {
            if (action == ACTION_DOWN) dropping = dropsOutsideStop(flags, enabled, x, y)
            val result = dropping
            if (action == ACTION_UP || action == ACTION_CANCEL) dropping = false
            return result
        }
    }

    private const val ACTION_DOWN = 0
    private const val ACTION_UP = 1
    private const val ACTION_CANCEL = 3
}

/** Whether the protection is on, for the windows of the dialogs (a dialog is a window of its own and does not pass through the touch filter of the activity). */
val LocalFilterObscured = androidx.compose.runtime.compositionLocalOf { ObscuredTouchPolicy.ENABLED_BY_DEFAULT }

/**
 * Put it at the start of the content of an AlertDialog that is not a STOP question: the window of the dialog drops the touches given while another app draws over it
 * and, from Android 12, hides the overlays of other apps while the dialog is in front, as long as the protection is on (see [ObscuredTouchPolicy]). It draws nothing.
 */
@androidx.compose.runtime.Composable
fun ObscuredDialogGuard() {
    val enabled = LocalFilterObscured.current
    val view = androidx.compose.ui.platform.LocalView.current
    val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    DisposableEffect(window, enabled) {
        val previous = window?.callback
        if (window != null && previous != null) {
            val filter = ObscuredTouchPolicy.GestureFilter()
            window.callback = object : android.view.Window.Callback by previous {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean =
                    if (filter.shouldDrop(event.actionMasked, event.flags, enabled, event.rawX, event.rawY)) true else previous.dispatchTouchEvent(event)
            }
            if (android.os.Build.VERSION.SDK_INT >= 31) window.setHideOverlayWindows(enabled)
        }
        onDispose { if (window != null && previous != null) window.callback = previous }
    }
}

/** What happens with an order behind the phone's own lock: it runs at once, it waits for the unlock, or (a phone with no lock) it waits for a confirmation on the screen. */
enum class LockGate { Run, Ask, Confirm }

/**
 * The phone's own unlock (fingerprint, face, PIN, pattern or password) asked before what releases a stop latch, moves a machine by hand, test-fires a laser, changes a setting of safety or orders a
 * Bambu printer. On by default, and switching it off asks for it too. A phone with no screen lock is warned and asked to confirm on the screen instead. A stop is never asked.
 */
object PhoneLock {
    const val ASK_BY_DEFAULT = true
    const val SWITCH = "ask_phone_lock"

    fun gate(enabled: Boolean, deviceSecure: Boolean): LockGate = if (!enabled) LockGate.Run else if (deviceSecure) LockGate.Ask else LockGate.Confirm
}
