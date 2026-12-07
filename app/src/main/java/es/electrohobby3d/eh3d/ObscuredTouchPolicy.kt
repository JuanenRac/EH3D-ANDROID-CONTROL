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
}

/**
 * The phone's own lock (PIN, pattern or password; no fingerprint or face) asked before an order that sets a waiting machine going again (Resume, Confirm) or changes a Bambu printer. On by default;
 * when the phone has no lock there is nothing to ask and the order goes on.
 */
object PhoneLock {
    const val ASK_BY_DEFAULT = true
    const val SWITCH = "ask_phone_lock"

    /** Whether the lock is asked: the switch is on and the phone has a PIN, pattern or password. */
    fun needed(enabled: Boolean, deviceSecure: Boolean): Boolean = enabled && deviceSecure
}
