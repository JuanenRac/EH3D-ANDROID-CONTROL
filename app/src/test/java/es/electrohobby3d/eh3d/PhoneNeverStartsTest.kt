// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PhoneNeverStartsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - a phone sends a job held, of a Bungard machine or of the general queue: no screen authorizes it, starts it, answers its question or resumes it, and stop, pause and cancel stay. GPL-3.0-or-later.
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
        val order = Regex("""\bmodel\s*\.\s*(start|startPrepared|confirm|resume|startWorkJob|authorizeWorkJob)\s*\(""")
        assertEquals(emptyList<String>(), sources.filter { order.containsMatchIn(it.readText(Charsets.UTF_8)) }.map { it.name })
    }

    @Test fun theGeneralQueueIsNeitherStartedNorAuthorized() {
        val call = Regex("""\.\s*(startWorkJob|authorizeWorkJob)\s*\(""")
        assertEquals(emptyList<String>(), sources.filter { call.containsMatchIn(it.readText(Charsets.UTF_8)) }.map { it.name })
        val card = source("PluginScreens.kt")
        for (label in listOf("Empezar", "Autorizar", "INICIAR", "AUTORIZAR")) assertTrue(label, !card.contains("tr(\"$label\")"))
        assertTrue(card.contains("model.cancelWorkJob(job.id)"))
        assertTrue(card.contains("model.emergencyStopWork(w)"))
    }

    @Test fun thePreparedJobIsOnlyCreated() {
        val model = source("Eh3dViewModel.kt")
        val send = model.substringAfter("fun sendPrepared(").substringBefore("private fun prepareError(")
        assertTrue(send.contains("api.createJob("))
        assertTrue(!send.contains("api.start"))
        assertTrue(source("PrepareScreens.kt").contains("model.sendPrepared(machineId)"))
    }

    @Test fun noStopIsKeptFromALoginThatMayOnlyView() {
        for (file in listOf("HomeScreens.kt", "MachineScreens.kt")) for (line in source(file).lines()) {
            if (line.contains("askStop = true") || line.contains("askAll = true")) assertTrue(line.trim(), !line.contains("canOperate"))
        }
    }

    @Test fun stopPauseAndCancelStay() {
        val screens = source("MachineScreens.kt")
        for (order in listOf("model.emergencyStop(id)", "model.pause(active.id)", "model.pause(s.id)", "model.emergencyStop(it)")) assertTrue(order, screens.contains(order))
    }
}
