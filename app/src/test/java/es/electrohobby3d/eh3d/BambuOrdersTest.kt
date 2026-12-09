// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/BambuOrdersTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.BambuOrders
import es.electrohobby3d.eh3d.model.parseWorkMachines
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The orders of a Bambu machine: what is open and the bodies sent. Nothing here has talked to a printer. */
class BambuOrdersTest {
    @Test fun aMachineSaysItsOpenGroupsAndCeilings() {
        val body = "{\"machines\":[{\"id\":\"a1\",\"plugin\":\"bambu\",\"detail\":{\"open_groups\":[\"temperature\"],\"limits\":{\"nozzle_max_c\":300,\"bed_max_c\":100,\"heat_max_s\":1800}}}]}"
        val state = parseWorkMachines(body).single().bambu
        assertEquals(BambuOrders(temperature = true, nozzleMaxC = 300, bedMaxC = 100, heatMaxS = 1800), state)
        assertEquals(BambuOrders(), BambuOrders.from(null))
    }

    @Test fun onlyWholeNumbersInsideTheCeilingAreTaken() {
        assertEquals(300, BambuOrders.wholeWithin("300", 0, 300))
        listOf("", "301", "-1", "2.5", "x").forEach { assertNull(it, BambuOrders.wholeWithin(it, 0, 300)) }
    }

    @Test fun everyOrderIsConfirmedAndSwitchingAHeaterOffHasNoTime() {
        val off = JSONObject(BambuOrders.temperatureBody("bed", 0, 60))
        assertEquals(true, off.getBoolean("confirm"))
        assertEquals(false, off.has("seconds"))
        assertEquals(60, JSONObject(BambuOrders.temperatureBody("bed", 50, 60)).getInt("seconds"))
        listOf(BambuOrders.lightBody(true), BambuOrders.fanBody(10), BambuOrders.printBody("stop")).forEach { assertEquals(it, true, JSONObject(it).getBoolean("confirm")) }
    }
}
