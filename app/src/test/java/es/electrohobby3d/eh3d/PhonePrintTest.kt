// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PhonePrintTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the job made from a file of the phone: it is always held, and only a text program is sent. GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.heldPrintBody
import es.electrohobby3d.eh3d.model.isTextProgram
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhonePrintTest {
    @Test fun theJobOfAFileIsHeldAndOnlyTextIsSent() {
        val body = JSONObject(heldPrintBody("r1", "part.gcode", "G28\n"))
        assertEquals("r1", body.getString("machine"))
        assertTrue(body.getBoolean("hold"))
        assertEquals("print", body.getJSONObject("request").getString("kind"))
        assertEquals("G28\n", body.getJSONObject("request").getString("text"))
        assertTrue(isTextProgram("G28\n"))
        assertFalse(isTextProgram("  \n"))
        assertFalse(isTextProgram("PK\u0003\u0004\u0000"))
    }
}
