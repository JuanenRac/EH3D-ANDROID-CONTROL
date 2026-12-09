// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/JobHoldTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - holding a drilling or routing job, the radius of the cutter and the settings the server writes in server.cfg: the rules, without a screen. Not tried on a machine.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.Pause
import es.electrohobby3d.eh3d.model.answersWithResume
import es.electrohobby3d.eh3d.model.canWriteSetting
import es.electrohobby3d.eh3d.model.heldWithHeadClear
import es.electrohobby3d.eh3d.model.parseContract
import es.electrohobby3d.eh3d.model.parseLiveContract
import es.electrohobby3d.eh3d.model.parseView
import es.electrohobby3d.eh3d.model.restartRequired
import es.electrohobby3d.eh3d.model.writeBody
import es.electrohobby3d.eh3d.model.writePath
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JobHoldTest {
    private val copy = parseContract(File("src/main/assets/settings-contract.json").readText(Charsets.UTF_8))!!
    private val keepJobs = copy.settings.first { it.key == "keep_jobs" }

    @Test fun theWaitsOfAHeldDrillingJobAreLetGoWithResumeAndAToolChangeIsConfirmed() {
        for (pause in listOf(Pause("hold", null), Pause("resume", null, powerOn = true), Pause("resume", null, plunge = true))) {
            assertTrue(answersWithResume("drill", pause))
            assertTrue(heldWithHeadClear("route", pause))
            assertFalse(heldWithHeadClear("gcode", pause))
        }
        assertFalse(answersWithResume("drill", Pause("tool_change", 2)))
        assertFalse(answersWithResume("route", Pause("spindle_start", null)))
        assertFalse(answersWithResume("drill", null))
        assertTrue(answersWithResume("gcode", null))
        assertFalse(heldWithHeadClear("drill", Pause("tool_change", 2)))
    }

    @Test fun aViewSaysWhetherItsPathsAreMovedByTheCutter() {
        assertTrue(parseView(JSONObject("""{"kind":"route","cutter_applied":true}""")).cutterApplied)
        assertFalse(parseView(JSONObject("""{"kind":"route"}""")).cutterApplied)
    }

    @Test fun aKeyOfServerCfgIsWrittenByItsRouteWithNoConfirmWeakUnlessTheServerSaysNo() {
        assertEquals("api", keepJobs.write.via)
        assertEquals("/settings/values", writePath(keepJobs))
        assertTrue(canWriteSetting("admin", keepJobs))
        assertFalse(canWriteSetting("operator", keepJobs))
        assertFalse(canWriteSetting("admin", keepJobs, mapOf("settings_write" to false)))
        assertTrue(canWriteSetting("admin", keepJobs, mapOf("settings_write" to true)))
        assertFalse(writeBody(keepJobs, 60L, true).contains("confirm_weak"))
        assertTrue(restartRequired("""{"key":"keep_jobs","changed":true,"restart_required":true}""", keepJobs))
        assertFalse(restartRequired("""{"key":"keep_jobs","changed":false,"restart_required":false}""", keepJobs))
    }

    @Test fun theValuesWaitingForARestartAreReadFromTheFullContract() {
        val text = JSONObject(File("src/main/assets/settings-contract.json").readText(Charsets.UTF_8)).put("pending_restart", JSONObject().put("keep_jobs", 60)).toString()
        assertEquals(mapOf<String, Any?>("keep_jobs" to 60L), parseLiveContract(text)!!.pending)
    }
}
