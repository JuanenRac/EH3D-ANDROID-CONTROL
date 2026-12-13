// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/CncPositionTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.CncPosition
import es.electrohobby3d.eh3d.model.Xyz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The position of a CNC machine as the server says it: what is missing stays unknown, and an answer that is not a position is refused. Nothing here has talked to a machine. */
class CncPositionTest {
    @Test fun aFullAnswerIsRead() {
        val body = "{\"machine_mm\":{\"x\":1.5,\"y\":-2,\"z\":10},\"work_mm\":{\"x\":0,\"y\":0.25,\"z\":3},\"state\":\"Run\",\"spindle_rpm\":12000,\"overrides\":{\"feed_pct\":100,\"rapid_pct\":50,\"spindle_pct\":110},\"latched\":true}"
        val p = CncPosition.parse(body)!!
        assertEquals(Xyz(1.5, -2.0, 10.0), p.machine)
        assertEquals(Xyz(0.0, 0.25, 3.0), p.work)
        assertEquals("Run", p.state)
        assertEquals(12000.0, p.spindleRpm!!, 0.0)
        assertEquals(110.0, p.spindlePct!!, 0.0)
        assertTrue(p.latched)
    }

    @Test fun whatTheMachineDidNotSayIsUnknownNeverZero() {
        val p = CncPosition.parse("{\"machine_mm\":{\"x\":1,\"y\":\"2\"}}")!!
        assertEquals(Xyz(1.0, null, null), p.machine)
        assertEquals(Xyz(null, null, null), p.work)
        assertNull(p.spindleRpm)
        assertNull(p.feedPct)
        assertFalse(p.latched)
        assertEquals("-", CncPosition.mm(p.machine.y))
        assertEquals("-", CncPosition.whole(p.spindleRpm))
    }

    @Test fun anAnswerThatIsNotAPositionIsRefused() {
        for (body in listOf("", "not json", "[]", "{}", "{\"machine_mm\":5}", "{\"work_mm\":{\"x\":1}}")) assertNull(body, CncPosition.parse(body))
        assertNotNull(CncPosition.parse("{\"machine_mm\":{}}"))
    }

    @Test fun theStateTextIsCleanedAndOnlyATrueLatchCounts() {
        val p = CncPosition.parse("{\"machine_mm\":{},\"state\":\"Al\\u202Earm\\n\",\"latched\":\"true\"}")!!
        assertEquals("Alarm", p.state)
        assertFalse(p.latched)
    }

    @Test fun numbersAreShownWithThreeDecimalsAndWholePercents() {
        assertEquals("1.500", CncPosition.mm(1.5))
        assertEquals("-0.001", CncPosition.mm(-0.0006))
        assertEquals("110", CncPosition.whole(109.6))
    }
}
