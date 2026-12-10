// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PhoneNeverStartsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - a phone sends a job of a Bungard machine held: no screen starts it, answers its question or resumes it (the server refuses it), and stop, pause and cancel stay. GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PhoneNeverStartsTest {
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()
    private fun source(name: String) = sources.single { it.name == name }.readText(Charsets.UTF_8)

    @Test fun noScreenCallsTheRoutesThatSetAMachineGoing() {
        val call = Regex("""\bapi\s*\.\s*(start|confirm|resume)\s*\(""")
        val found = sources.filter { call.containsMatchIn(it.readText(Charsets.UTF_8)) }.map { it.name }
        assertEquals(emptyList<String>(), found)
        val order = Regex("""\bmodel\s*\.\s*(start|startPrepared|confirm|resume)\s*\(""")
        assertEquals(emptyList<String>(), sources.filter { order.containsMatchIn(it.readText(Charsets.UTF_8)) }.map { it.name })
    }

    @Test fun thePreparedJobIsOnlyCreated() {
        val model = source("Eh3dViewModel.kt")
        val send = model.substringAfter("fun sendPrepared(").substringBefore("private fun prepareError(")
        assertTrue(send.contains("api.createJob("))
        assertTrue(!send.contains("api.start"))
        assertTrue(source("PrepareScreens.kt").contains("model.sendPrepared(machineId)"))
    }

    @Test fun stopPauseAndCancelStay() {
        val screens = source("MachineScreens.kt")
        for (order in listOf("model.emergencyStop(id)", "model.pause(active.id)", "model.pause(s.id)", "model.cancel(id)")) assertTrue(order, screens.contains(order))
    }
}
