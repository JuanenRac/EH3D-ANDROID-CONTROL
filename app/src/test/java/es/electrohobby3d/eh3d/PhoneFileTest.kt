// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PhoneFileTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - a program file for a CNC or laser machine: offered only when the server says so, and a job that came from a phone has no way to be authorized or started here. GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.MachineSafety
import es.electrohobby3d.eh3d.model.parseWorkJobs
import es.electrohobby3d.eh3d.model.parseWorkMachines
import es.electrohobby3d.eh3d.model.phoneFileBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneFileTest {
    @Test fun aJobFromAPhoneIsNeverAuthorizedOrStartedFromThePhone() {
        val jobs = parseWorkJobs("""{"items":[
            {"id":"a","machine":"c1","plugin":"cnc","state":"queued","toolpath_sha256":"abc","held":true,"from_phone":true},
            {"id":"b","machine":"c1","plugin":"cnc","state":"queued","toolpath_sha256":"abc"}]}""")
        assertFalse(MachineSafety.canStartJob(true, jobs[0]))
        assertFalse(MachineSafety.canAuthorize(true, jobs[0]))
        assertTrue(MachineSafety.canCancelJob(true, jobs[0]))
        assertTrue(MachineSafety.canStartJob(true, jobs[1]))
    }

    @Test fun aFileIsOfferedOnlyWhenTheServerSaysSoAndTheQueueDoesNotStartByItself() {
        val machines = parseWorkMachines("""{"machines":[
            {"id":"c1","plugin":"cnc","phone_file":true},{"id":"c2","plugin":"cnc"},{"id":"l1","plugin":"laser","phone_file":true},
            {"id":"l2","plugin":"laser","phone_file":true,"detail":{"auto_start":true}},{"id":"x","plugin":"pnp","phone_file":true}]}""")
        assertEquals(listOf("c1", "l1"), machines.filter { MachineSafety.canSendFile(true, it) }.map { it.id })
        assertTrue(machines.none { MachineSafety.canSendFile(false, it) })
    }

    @Test fun theBodyIsOnlyANameAndAText() {
        val body = JSONObject(phoneFileBody("part.nc", "G0 X1\n"))
        assertEquals(setOf("name", "text"), body.keys().asSequence().toSet())
    }
}
