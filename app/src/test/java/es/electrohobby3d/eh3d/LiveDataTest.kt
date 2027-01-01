// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LiveDataTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.BambuOrders
import es.electrohobby3d.eh3d.model.LinkState
import es.electrohobby3d.eh3d.model.NoticeKind
import es.electrohobby3d.eh3d.model.OrderGate
import es.electrohobby3d.eh3d.model.PendingStop
import es.electrohobby3d.eh3d.model.Prepare
import es.electrohobby3d.eh3d.model.ServerLink
import es.electrohobby3d.eh3d.model.stopsToResend
import es.electrohobby3d.eh3d.model.WorkJob
import es.electrohobby3d.eh3d.model.parseWorkMachines
import es.electrohobby3d.eh3d.model.pluginListGone
import es.electrohobby3d.eh3d.model.printerNotReset
import es.electrohobby3d.eh3d.model.readingIsOld
import es.electrohobby3d.eh3d.model.slowStopText
import es.electrohobby3d.eh3d.model.stalledVideoS
import es.electrohobby3d.eh3d.model.stopFailureLine
import es.electrohobby3d.eh3d.model.workNotices
import es.electrohobby3d.eh3d.model.workStates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What may no longer be shown as current, the notices of the other machines and the stops and orders with no answer. */
class LiveDataTest {
    @Test fun aPictureThatStopsComingIsToldWithItsAge() {
        assertNull(stalledVideoS(10_000, 11_000, false))
        assertEquals(5L, stalledVideoS(10_000, 15_000, false))
        assertEquals(0L, stalledVideoS(10_000, 10_500, true))
        assertNull(stalledVideoS(0, 15_000, true))
    }

    @Test fun aReadingOfTheHeadIsOldAfterAFailureOrSomeSeconds() {
        assertFalse(readingIsOld(1_000, false, 5_000))
        assertTrue(readingIsOld(1_000, true, 1_500))
        assertTrue(readingIsOld(1_000, false, 11_000))
    }

    @Test fun onlyAnAnswerThatMeansThereAreNoPluginsEmptiesTheirMachines() {
        for (status in listOf(403, 404, 501)) assertTrue("$status", pluginListGone(status))
        for (status in listOf(0, 429, 500, 502, 503)) assertFalse("$status", pluginListGone(status))
    }

    @Test fun theStopOfAPrintIsNotHeldBackByAPauseWithNoAnswer() {
        val gate = OrderGate({ 0L })
        assertTrue(gate.take(BambuOrders.gateKey("b1", "print", BambuOrders.printBody("pause"))))
        assertTrue(gate.take(BambuOrders.gateKey("b1", "print", BambuOrders.printBody("stop"))))
        assertFalse(gate.take(BambuOrders.gateKey("b1", "print", BambuOrders.printBody("resume"))))
    }

    private fun job(id: String, state: String) = WorkJob(id, "p", "printer3d", "part", "me", state, 0, 0)

    @Test fun aJobOfAnotherMachineThatEndsOrFailsIsToldApartAndSoIsAnAlarm() {
        val calm = parseWorkMachines("""{"machines":[{"id":"c","name":"CNC","plugin":"cnc","detail":{}}]}""")
        val alarm = parseWorkMachines("""{"machines":[{"id":"c","name":"CNC","plugin":"cnc","detail":{"state_word":"alarm"}}]}""")
        val before = workStates(listOf(job("a", "running"), job("b", "running")), calm)
        val got = workNotices(before, listOf(job("a", "done"), job("b", "failed")), alarm)
        assertEquals(listOf(NoticeKind.Ended, NoticeKind.Failed, NoticeKind.Alarm), got.map { it.kind })
        assertTrue(workNotices(emptyMap(), listOf(job("a", "done")), alarm).isEmpty())
    }

    @Test fun aStopThatFailedOnTheWayHasARedLineOfItsMachine() {
        assertNotNull(stopFailureLine("CNC", 0, false, ""))
        assertNotNull(stopFailureLine("CNC", 503, false, ""))
        assertNotNull(stopFailureLine("CNC", 200, false, "bad_json"))
        assertNull(stopFailureLine("CNC", 409, false, "x"))
        assertTrue(slowStopText("CNC").contains("CNC"))
    }

    @Test fun aLinkWithNoFailureIsStaleOnceItsLastAnswerIsOld() {
        val link = ServerLink().succeeded(1_000)
        assertEquals(LinkState.Connected, link.state(nowMs = 5_000))
        assertEquals(LinkState.Stale, link.state(nowMs = 3_601_000))
        assertEquals(3_600L, link.ageS(3_601_000))
    }

    @Test fun theDiametersOfAFileInInchesAreToldInMillimetres() {
        val inch = "M48\nINCH,TZ\nT1C0.0315\n%\n"
        assertEquals(0.80, Prepare.declaredDiameters(inch).getValue(1), 0.001)
        assertTrue(Prepare.drillUnitKnown(inch))
        assertEquals(0.8, Prepare.declaredDiameters("M48\nMETRIC\nT1C0.8\n%\n").getValue(1), 1e-9)
        assertFalse(Prepare.drillUnitKnown("T01C0.80\n%\n"))
    }

    @Test fun anotherProgramStartsFromItsFirstLine() {
        assertEquals(0, Prepare.lineAfterPick("G0 X0", 500))
        assertEquals(500, Prepare.lineAfterPick("", 500))
    }

    @Test fun theSummaryStaysOnThePageWhenItIsNotAskedBeforeSending() {
        assertEquals(listOf("plan"), Prepare.summariesOnPage(false, listOf("plan")))
        assertTrue(Prepare.summariesOnPage(true, listOf("plan")).isEmpty())
    }

    @Test fun aKeptStopIsOnlySentAgainToItsOwnServer() {
        val kept = listOf(PendingStop("m1", 1_000, "https://a"))
        assertEquals(listOf("m1"), stopsToResend(kept, 2_000, origin = "https://a"))
        assertEquals(emptyList<String>(), stopsToResend(kept, 2_000, origin = "https://b"))
    }

    @Test fun aPrinterThatWasNotRestartedIsSaid() {
        assertEquals("timeout", printerNotReset("""{"released":true,"printer_reset":false,"why":"timeout"}"""))
        assertNull(printerNotReset("""{"released":true,"printer_reset":true}"""))
        assertNull(printerNotReset("{}"))
        assertNull(printerNotReset("not JSON"))
    }
}
