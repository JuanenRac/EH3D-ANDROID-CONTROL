// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LotResultsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The results of the lots as the phone reads them (simulated answers: no real server, factory or board).
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.parseLotResults
import es.electrohobby3d.eh3d.model.parseStoreEh3dFiles
import es.electrohobby3d.eh3d.model.parseStoreProjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LotResultsTest {
    @Test fun theLotsAreReadInOrderAndEverythingButPassCountsAsFailed() {
        val results = parseLotResults("""{"branch":"production","encrypted":false,"exists":true,"lots":{"lot-2":{"record":{"quantity":3},"units":[{"serial":"A","result":"pass"},{"serial":"B","result":"fail","operator":"OP-1"},{"serial":"C","result":"odd"}],"issues":[{"code":"solder","serial":"B"}]},"lot-1":{"record":{"quantity":1,"prototype":true,"release":"1.0"},"units":[],"issues":[]}}}""")!!
        assertEquals(listOf("lot-1", "lot-2"), results.lots.map { it.lot })
        assertTrue(results.lots[0].prototype)
        assertEquals("1.0", results.lots[0].release)
        val second = results.lots[1]
        assertEquals(3L, second.quantity)
        assertEquals(3, second.units)
        assertEquals(2, second.failed)
        assertEquals(listOf("B", "C"), second.failedSerials)
        assertEquals("solder", second.issues.single().code)
    }

    @Test fun anotherBranchOrAnotherAnswerIsNotAListOfLots() {
        assertNull(parseLotResults("{}"))
        assertNull(parseLotResults("""{"branch":"code","encrypted":false}"""))
        assertEquals(0, parseLotResults("""{"branch":"production","encrypted":true}""")!!.lots.size)
    }

    @Test fun onlyTheEh3dFilesOfAProjectAreOffered() {
        assertEquals(listOf("a.EH3D"), parseStoreEh3dFiles("""{"files":[{"name":"a.EH3D"},{"name":"b.txt"}]}"""))
        assertEquals("p1", parseStoreProjects("""{"items":[{"id":"p1"},{"name":"no id"}]}""")!!.single().name)
        assertNull(parseStoreProjects("{}"))
    }
}
