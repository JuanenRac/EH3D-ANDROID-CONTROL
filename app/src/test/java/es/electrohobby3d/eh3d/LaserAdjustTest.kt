// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LaserAdjustTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.AdjustBound
import es.electrohobby3d.eh3d.model.AdjustCheck
import es.electrohobby3d.eh3d.model.LiveAdjust
import es.electrohobby3d.eh3d.model.checkAdjust
import es.electrohobby3d.eh3d.model.parseWorkMachines
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The live adjustment of a laser job as the phone offers it: what the machine says, the percents it lets a person send and the answer. Stand-in data; nothing here has talked to a laser. */
class LaserAdjustTest {
    private val detail = "{\"live_adjust\":{\"enabled\":true,\"job\":\"job-7\",\"now\":{\"power_pct\":100,\"speed_pct\":100},\"bounds\":{\"power_pct\":{\"min\":10,\"max\":100},\"speed_pct\":{\"min\":100,\"max\":150}}}}"
    private fun live(text: String = detail): LiveAdjust = LiveAdjust.from(JSONObject(text))!!
    private fun machine(plugin: String, detail: String) = "{\"machines\":[{\"id\":\"m1\",\"name\":\"Bench\",\"plugin\":\"$plugin\",\"state\":\"busy\",\"detail\":$detail}]}"

    @Test fun theMachineSaysWhetherItIsOnWhichJobAndTheBounds() {
        val l = live()
        assertTrue(l.enabled); assertTrue(l.offered)
        assertEquals("job-7", l.job)
        assertEquals(100, l.powerPct); assertEquals(100, l.speedPct)
        assertEquals(AdjustBound(10, 100), l.power); assertEquals(AdjustBound(100, 150), l.speed)
    }

    @Test fun nothingIsOfferedWhenItIsOffWhenNoJobIsActiveOrWhenTheServerSaysNothing() {
        assertNull(LiveAdjust.from(JSONObject("{}")))
        assertNull(LiveAdjust.from(null))
        assertFalse(live("{\"live_adjust\":{\"enabled\":false,\"job\":null,\"now\":null,\"bounds\":null}}").offered)
        assertFalse(live("{\"live_adjust\":{\"enabled\":true,\"job\":null,\"now\":null,\"bounds\":null}}").offered)
        assertFalse(live("{\"live_adjust\":{\"enabled\":false,\"job\":\"j\",\"bounds\":{\"power_pct\":{\"min\":10,\"max\":100}}}}").offered)
    }

    @Test fun theBoundsNeverGoOutsideWhatTheServerTakes() {
        val wide = live("{\"live_adjust\":{\"enabled\":true,\"job\":\"j\",\"bounds\":{\"power_pct\":{\"min\":1,\"max\":900},\"speed_pct\":{\"min\":50,\"max\":5}}}}")
        assertEquals(AdjustBound(10, 200), wide.power)
        assertNull(wide.speed)
    }

    @Test fun onlyALaserMachineCarriesTheAdjustment() {
        assertNotNull(parseWorkMachines(machine("laser", detail)).single().liveAdjust)
        assertNull(parseWorkMachines(machine("cnc", detail)).single().liveAdjust)
        assertNull(parseWorkMachines(machine("laser", "{}")).single().liveAdjust)
    }

    @Test fun theBodyHasOnlyWhatThePersonTypedAndNoConfirm() {
        assertEquals("{\"power_pct\":60}", (checkAdjust("60", "", live()) as AdjustCheck.Ready).body)
        assertEquals("{\"speed_pct\":120}", (checkAdjust("", " 120 ", live()) as AdjustCheck.Ready).body)
        val both = JSONObject((checkAdjust("80", "110", live()) as AdjustCheck.Ready).body)
        assertEquals(setOf("power_pct", "speed_pct"), both.keys().asSequence().toSet())
    }

    @Test fun nothingOutsideTheBoundsOrThatIsNotWholeIsSent() {
        assertEquals(AdjustCheck.Empty, checkAdjust("", "  ", live()))
        for (bad in listOf("12.5", "abc", "-5", "1000", "6 0")) assertEquals(bad, AdjustCheck.Refused("power", "not_whole"), checkAdjust(bad, "", live()))
        assertEquals(AdjustCheck.Refused("power", "below"), checkAdjust("9", "", live()))
        assertEquals(AdjustCheck.Refused("power", "above"), checkAdjust("101", "", live()))
        assertEquals(AdjustCheck.Refused("speed", "below"), checkAdjust("", "99", live()))
        assertEquals(AdjustCheck.Refused("speed", "above"), checkAdjust("", "151", live()))
    }

    @Test fun thePhoneNeverAsksForMorePowerOrASlowerHeadEvenWhenTheServerWouldAllowIt() {
        val loose = live("{\"live_adjust\":{\"enabled\":true,\"job\":\"j\",\"bounds\":{\"power_pct\":{\"min\":10,\"max\":150},\"speed_pct\":{\"min\":50,\"max\":150}}}}")
        assertEquals(AdjustCheck.Refused("power", "above"), checkAdjust("120", "", loose))
        assertEquals(AdjustCheck.Refused("speed", "below"), checkAdjust("", "80", loose))
        assertTrue(checkAdjust("100", "100", loose) is AdjustCheck.Ready)
    }

    @Test fun aValueWithoutBoundsIsNotSent() {
        val none = live("{\"live_adjust\":{\"enabled\":true,\"job\":\"j\",\"bounds\":null}}")
        assertEquals(AdjustCheck.Refused("power", "no_bounds"), checkAdjust("50", "", none))
    }

    @Test fun theAnswerIsReadAndATextThatIsNotAnAdjustmentIsNot() {
        val done = LiveAdjust.parseAnswer("{\"job\":\"job-7\",\"power_pct\":60,\"speed_pct\":100,\"was\":{\"power_pct\":100,\"speed_pct\":100},\"applied_to\":\"simulator\"}")!!
        assertEquals("job-7", done.job); assertEquals(60, done.powerPct); assertEquals("simulator", done.appliedTo)
        assertNull(LiveAdjust.parseAnswer("{\"ok\":true}"))
        assertNull(LiveAdjust.parseAnswer("not json"))
    }

    @Test fun everyTextOfTheAdjustmentHasItsPlaceInTheTables() {
        // TrTest keeps every phrase of the source in the seven tables with the same holes; this one names the ones of this panel so that deleting one fails here too
        val english = JSONObject(java.io.File("src/main/assets/i18n/en.json").readText(Charsets.UTF_8))
        for (phrase in listOf("Ajuste del trabajo láser", "Ajustar el trabajo", "Potencia (%s)", "Velocidad (%s)", "Trabajo ajustado: potencia %s %%, velocidad %s %%.")) assertTrue(phrase, english.has(phrase))
    }
}
