// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/ServerFeaturesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.MachineSafety
import es.electrohobby3d.eh3d.model.noticeSentence
import es.electrohobby3d.eh3d.model.parseNotices
import es.electrohobby3d.eh3d.model.parseRestartWaiting
import es.electrohobby3d.eh3d.model.parseWorkMachines
import es.electrohobby3d.eh3d.model.restartBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Switching a heater off, the notice of a heater left on and the restart of the server that waits for a person. */
class ServerFeaturesTest {
    private fun machine(plugin: String, detail: String) =
        parseWorkMachines("{\"machines\":[{\"id\":\"m\",\"name\":\"M\",\"plugin\":\"$plugin\",\"state\":\"idle\",\"detail\":$detail}]}").first()

    @Test fun aHeaterLeftOnOrWithAnUnknownTargetCanBeSwitchedOffAlsoOnALatchedMachine() {
        val detail = "{\"latched\":true,\"temperatures\":[{\"name\":\"hotend\",\"current_c\":180,\"target_c\":200},{\"name\":\"bed\",\"current_c\":30,\"target_c\":0},{\"name\":\"chamber\",\"current_c\":30}]}"
        assertEquals(listOf("hotend", "chamber"), MachineSafety.heatersToSwitchOff(true, machine("printer3d", detail)))
        assertEquals(emptyList<String>(), MachineSafety.heatersToSwitchOff(false, machine("printer3d", detail)))
        assertEquals(emptyList<String>(), MachineSafety.heatersToSwitchOff(true, machine("cnc", detail)))
        val body = JSONObject(MachineSafety.heaterOffBody("hotend"))
        assertEquals("hotend", body.getString("heater"))
        assertEquals(0, body.getInt("target_c"))
    }

    @Test fun aHeaterTheServerSwitchedOffIsToldAndOneItCouldNotToo() {
        val read = parseNotices("{\"notifications\":[{\"id\":1,\"kind\":\"printer.heaters_off\",\"data\":{\"sent\":true}},{\"id\":2,\"kind\":\"printer.heaters_off\",\"data\":{\"sent\":false}}]}")!!
        assertEquals("Un calentador que quedó encendido se ha apagado.", noticeSentence(read[0].kind, read[0].sent))
        assertEquals("No se ha podido apagar un calentador que quedó encendido: revise la impresora.", noticeSentence(read[1].kind, read[1].sent))
    }

    @Test fun aRestartThatWaitsSaysWhatItDiscardsAndTheConfirmationNamesTheJobsShown() {
        val shown = parseRestartWaiting(
            "{\"restart\":{\"id\":\"r1\",\"why\":\"old\",\"mark_jobs\":2,\"mark_age_s\":600,\"discards\":{\"jobs_known\":true,\"logins_end\":false,\"jobs\":[{\"id\":\"j1\",\"machine\":\"cnc\",\"name\":\"part\",\"state\":\"running\"}]}}}",
        )!!
        assertEquals("old", shown.why)
        assertEquals(2L, shown.markJobs)
        assertTrue(shown.jobsKnown)
        assertFalse(shown.loginsEnd)
        assertEquals("part", shown.jobs.single().name)
        val body = JSONObject(restartBody(shown))
        assertEquals("r1", body.getString("id"))
        assertEquals("j1", body.getJSONArray("jobs").getString(0))
        assertTrue(body.getBoolean("confirm"))
    }

    @Test fun noRestartIsShownWhenNoneWaitsAndWhatIsNotSaidCountsForTheWorse() {
        assertNull(parseRestartWaiting("{\"restart\":null}"))
        assertNull(parseRestartWaiting("{\"enabled\":false}"))
        assertNull(parseRestartWaiting("not json"))
        val bare = parseRestartWaiting("{\"restart\":{\"id\":\"r2\"}}")!!
        assertEquals("damaged", bare.why)
        assertNull(bare.markJobs)
        assertFalse(bare.jobsKnown)
        assertTrue(bare.loginsEnd)
    }
}
