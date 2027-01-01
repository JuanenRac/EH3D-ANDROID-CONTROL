// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PhoneGuardsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import androidx.core.app.NotificationCompat
import es.electrohobby3d.eh3d.network.API_MAX_BYTES
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.PinDecision
import es.electrohobby3d.eh3d.network.PinStore
import es.electrohobby3d.eh3d.network.RenewedCertificate
import es.electrohobby3d.eh3d.network.readAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

/** The guards of the phone: the cap on the answers of the server, the pins of a secure server, the touches through an overlay, the phone's lock and what a notice shows on the locked screen. */
class PhoneGuardsTest {
    private val pinA = "A".repeat(43) + "="
    private val pinB = "B".repeat(43) + "="
    private val pinC = "C".repeat(43) + "="

    private fun store(): Pair<PinStore, MutableMap<String, String>> {
        val map = mutableMapOf<String, String>()
        return PinStore({ map[it] }, { k, v -> map[k] = v }, { map.remove(it) }) to map
    }

    @Test fun anAnswerUpToTheCapIsReadAndALongerOneIsRefused() {
        assertEquals("", readAnswer(null, 200))
        assertEquals("{}", readAnswer(ByteArrayInputStream("{}".toByteArray()), 200))
        assertEquals(API_MAX_BYTES, readAnswer(ByteArrayInputStream(ByteArray(API_MAX_BYTES) { 'a'.code.toByte() }), 200).length)
        try {
            readAnswer(ByteArrayInputStream(ByteArray(API_MAX_BYTES + 1)), 200)
            fail("a longer answer must be refused")
        } catch (error: ApiException) {
            assertEquals("download_too_big", error.code)
            assertEquals(200, error.status)
        }
    }

    @Test fun aPinIsWellFormedOnlyAsTheBase64OfASha256() {
        assertTrue(PinStore.isWellFormed(pinA))
        assertFalse(PinStore.isWellFormed("abc="))
        assertFalse(PinStore.isWellFormed("A".repeat(44)))
        assertFalse(PinStore.isWellFormed("Á".repeat(43) + "="))
    }

    @Test fun aServerKeepsAtMostFourPinsTheNewestLast() {
        val (pins, _) = store()
        for (p in listOf(pinA, pinB, pinC, "D".repeat(43) + "=", "E".repeat(43) + "=")) pins.add(p, "Host")
        assertEquals(listOf(pinB, pinC, "D".repeat(43) + "=", "E".repeat(43) + "="), pins.pins("host"))
        pins.add(pinB, "host")
        assertEquals(pinB, pins.pins("host").last())
        pins.add("bad", "host")
        assertEquals(4, pins.pins("host").size)
        pins.clear("HOST")
        assertTrue(pins.pins("host").isEmpty())
    }

    @Test fun theFirstTimeAPublicChainPinsTheIssuerOfTheLeafAndALoneServerItsOwnKey() {
        val (pins, _) = store()
        assertEquals(PinDecision.FirstUse(pinB), pins.decide("h", listOf(pinA, pinB, pinC), systemTrusts = true))
        assertEquals(PinDecision.FirstUse(pinA), pins.decide("h", listOf(pinA), systemTrusts = true))
    }

    @Test fun aPrivateAuthorityNobodyPairedIsRefused() {
        val (pins, _) = store()
        assertEquals(PinDecision.UnknownAuthority(pinB), pins.decide("h", listOf(pinA, pinB), systemTrusts = false))
        assertEquals(PinDecision.UnknownAuthority(pinA), pins.decide("h", listOf(pinA), systemTrusts = false))
        assertEquals(PinDecision.Mismatch, pins.decide("h", emptyList(), systemTrusts = true))
    }

    @Test fun aKeptPinMustBeInTheChainAndProvedWhenTheSystemDoesNotTrustIt() {
        val (pins, _) = store()
        pins.add(pinA, "h")
        assertEquals(PinDecision.Trusted, pins.decide("h", listOf(pinB, pinA), systemTrusts = true))
        assertEquals(PinDecision.Mismatch, pins.decide("h", listOf(pinB, pinC), systemTrusts = true))
        assertEquals(PinDecision.Mismatch, pins.decide("h", listOf(pinB, pinA), systemTrusts = false, verifiedPins = emptyList()))
        assertEquals(PinDecision.Trusted, pins.decide("h", listOf(pinB, pinA), systemTrusts = false, verifiedPins = listOf(pinA)))
    }

    @Test fun aRenewedPublicCertificateWaitsForThePersonAndNeedsNoPairing() {
        val (pins, _) = store()
        pins.add(pinB, "h")
        pins.markPublic("h")
        // another issuer, trusted by the system: not a mismatch, and not taken by itself either
        assertEquals(PinDecision.Renewed(pinC), pins.decide("H", listOf(pinA, pinC), systemTrusts = true))
        assertEquals(PinDecision.Renewed(pinA), pins.decide("h", listOf(pinA), systemTrusts = true))
    }

    @Test fun nothingOfARenewedCertificateIsKeptUntilThePersonAcceptsIt() {
        val (pins, _) = store()
        pins.add(pinB, "h")
        pins.markPublic("h")
        val decision = pins.decide("h", listOf(pinA, pinC), systemTrusts = true)
        assertFalse(pins.take("h", decision, systemTrusts = true))
        assertEquals(listOf(pinB), pins.pins("h"))
        pins.accept(RenewedCertificate("h", pinC))
        assertEquals(PinDecision.Trusted, pins.decide("h", listOf(pinA, pinC), systemTrusts = true))
    }

    @Test fun aCertificateTheSystemDoesNotTrustNeverReplacesAKeptKey() {
        val (pins, _) = store()
        pins.add(pinB, "h")
        pins.markPublic("h")
        assertEquals(PinDecision.Mismatch, pins.decide("h", listOf(pinA, pinC), systemTrusts = false, verifiedPins = emptyList()))
        assertEquals(PinDecision.Mismatch, pins.decide("h", emptyList(), systemTrusts = true))
    }

    @Test fun aServerNeverSeenWithAPublicChainKeepsItsKeyAndForgettingDropsTheMark() {
        val (pins, map) = store()
        // a key paired for the installation's own authority: a public chain that does not carry it is refused
        pins.add(pinB, "h")
        assertFalse(pins.isPublic("h"))
        assertEquals(PinDecision.Mismatch, pins.decide("h", listOf(pinA, pinC), systemTrusts = true))
        pins.markPublic("H")
        assertTrue(pins.isPublic("h"))
        pins.clear("h")
        assertTrue(map.isEmpty())
    }

    @Test fun theQrCodeOfStudioCarriesAPinAndOptionallyAHost() {
        assertEquals(null to pinA, PinStore.parseQr("eh3d-pin:$pinA"))
        assertEquals("10.20.30.40:18200" to pinA, PinStore.parseQr(" eh3d-pin:10.20.30.40:18200:$pinA "))
        assertNull(PinStore.parseQr("pin:$pinA"))
        assertNull(PinStore.parseQr("eh3d-pin::$pinA"))
        assertNull(PinStore.parseQr("eh3d-pin:host:bad"))
    }

    @Test fun aTouchThroughAnOverlayIsDroppedExceptOnAStop() {
        assertTrue(ObscuredTouchPolicy.ENABLED_BY_DEFAULT)
        assertTrue(ObscuredTouchPolicy.drops(android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED, enabled = true))
        assertTrue(ObscuredTouchPolicy.drops(0x2, enabled = true))
        assertFalse(ObscuredTouchPolicy.drops(android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED, enabled = false))
        assertFalse(ObscuredTouchPolicy.drops(0, enabled = true))
        val key = Any()
        ObscuredTouchPolicy.setStopZone(key, ObscuredTouchPolicy.Zone(10f, 10f, 100f, 60f))
        try {
            assertFalse(ObscuredTouchPolicy.dropsOutsideStop(android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED, true, 50f, 30f))
            assertTrue(ObscuredTouchPolicy.dropsOutsideStop(android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED, true, 500f, 300f))
        } finally {
            ObscuredTouchPolicy.clearStopZone(key)
        }
        assertTrue(ObscuredTouchPolicy.dropsOutsideStop(android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED, true, 50f, 30f))
    }

    @Test fun theWindowOfADialogKeepsItsVerdictForTheWholeGesture() {
        val covered = android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED
        val filter = ObscuredTouchPolicy.GestureFilter()
        // covered at the first touch: the whole gesture is dropped, even if the cover goes away in the middle
        assertTrue(filter.shouldDrop(0, covered, true, 500f, 300f))
        assertTrue(filter.shouldDrop(2, 0, true, 500f, 300f))
        assertTrue(filter.shouldDrop(1, 0, true, 500f, 300f))
        // the next gesture is judged again
        assertFalse(filter.shouldDrop(0, 0, true, 500f, 300f))
        assertFalse(filter.shouldDrop(2, covered, true, 500f, 300f))
        assertFalse(filter.shouldDrop(3, covered, true, 500f, 300f))
        // protection off: nothing is dropped
        assertFalse(filter.shouldDrop(0, covered, false, 500f, 300f))
        assertFalse(filter.shouldDrop(1, covered, false, 500f, 300f))
    }

    @Test fun everyDialogOfTheAppExceptTheStopQuestionIsGuardedAgainstOverlays() {
        val dir = File("src/main/java/es/electrohobby3d/eh3d")
        val open = Regex("""AlertDialog\(""")
        var found = 0
        for (file in dir.listFiles { f -> f.name.endsWith(".kt") }!!) {
            val text = file.readText(Charsets.UTF_8)
            for (match in open.findAll(text)) {
                found++
                // the title of every dialog starts with the guard, except the STOP question, which is never dropped
                val window = text.substring(match.range.first, minOf(text.length, match.range.first + 400))
                val isStop = file.name == "HomeScreens.kt" && window.contains("PARADA DE EMERGENCIA\"")
                if (!isStop) assertTrue("${file.name} has a dialog without ObscuredDialogGuard", window.contains("ObscuredDialogGuard()"))
            }
        }
        assertEquals(8, found)
    }

    @Test fun thePhonesLockIsAskedByDefaultAndAPhoneWithNoLockIsAskedToConfirm() {
        assertTrue(PhoneLock.ASK_BY_DEFAULT)
        val text = javaClass.classLoader!!.getResource("shared-cases/lock_cases.json")!!.readText()
        val cases = org.json.JSONArray(text)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            assertEquals(c.toString(), c.getString("gate"), PhoneLock.gate(c.getBoolean("enabled"), c.getBoolean("secure")).name.lowercase())
        }
    }

    private fun screenLines(): List<String> = File("src/main/java/es/electrohobby3d/eh3d").listFiles { f -> f.name.endsWith("Screens.kt") || f.name.endsWith("Screen.kt") }!!.flatMap { it.readLines(Charsets.UTF_8) }

    @Test fun everyReleaseMoveByHandAndChangeOfSafetyOnAScreenIsBehindThePhonesLock() {
        val guarded = listOf("model.releaseWork(", "model.unlockHand(", "model.changeSetting(", "model.setSpindle(", "model.chooseHoldSettings(", "model.chooseConfirmStart(false)",
            "model.chooseFilterObscured(false)", "model.chooseAskPhoneLock(false)", "ServerTrust.forget(", "ServerTrust.choosePinning(false)", "model.laserAdjust(", "model.bambuForgetCertificate(", "model.sendNodeImage(", "model.confirmNodeCertificate(")
        val lines = screenLines()
        for (call in guarded) {
            val found = lines.filter { call in it }
            assertTrue("$call is not on any screen", found.isNotEmpty())
            found.forEach { assertTrue("not behind the lock: ${it.trim()}", "withPhoneLock" in it) }
        }
    }

    @Test fun noStopEverAsksForThePhonesLock() {
        val stops = listOf("model.emergencyStop(", "model.emergencyStopAll(", "model.emergencyStopWork(", "model.holdUp(", "model.pause(", "model.cancel(", "model.cancelWorkJob(")
        val lines = screenLines()
        for (call in stops) lines.filter { call in it }.forEach { assertTrue("a stop behind the lock: ${it.trim()}", "withPhoneLock" !in it) }
        assertTrue(lines.any { "model.emergencyStopAll(" in it })
    }

    @Test fun theNoticesStayOffTheLockedScreenByDefaultAndCanBeShownThere() {
        assertTrue(!Notifier.LOCK_SCREEN_BY_DEFAULT)
        assertEquals(NotificationCompat.VISIBILITY_PUBLIC, Notifier.lockScreenVisibility(true))
        assertEquals(NotificationCompat.VISIBILITY_SECRET, Notifier.lockScreenVisibility(false))
    }
}
