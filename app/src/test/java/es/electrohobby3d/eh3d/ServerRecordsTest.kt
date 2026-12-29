// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/ServerRecordsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the revisions, processes, material tests, head outputs and printer files as the phone reads them (answers written for the test; nothing here has talked to a real server, head or
// printer), and that the phone has no order that switches an output of a head on. GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.HeadOff
import es.electrohobby3d.eh3d.model.mayWithdraw
import es.electrohobby3d.eh3d.model.parseHeadOutputs
import es.electrohobby3d.eh3d.model.parseMaterialTests
import es.electrohobby3d.eh3d.model.parsePrinterFiles
import es.electrohobby3d.eh3d.model.parseProcesses
import es.electrohobby3d.eh3d.model.parseSharedProject
import es.electrohobby3d.eh3d.model.parseSharedProjects
import es.electrohobby3d.eh3d.model.safeFileName
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ServerRecordsTest {
    private val project = """{"id":"p1","name":"Board","owner":"ana","created":1,"head":1,"withdrawn_count":1,"deleted":false,
        "revisions":[{"number":1,"artifact_id":"a","by":"ana","at":10},{"number":2,"artifact_id":"b","by":"ana","at":20,"withdrawn":{"by":"root","at":30}}]}"""

    @Test fun `a project is read with its revisions, the newest first, and the withdrawn ones say who`() {
        val p = parseSharedProject(project)!!
        assertEquals(listOf(2L, 1L), p.revisions.map { it.number })
        assertEquals("root", p.revisions[0].withdrawnBy)
        assertNull(p.revisions[1].withdrawnBy)
        assertEquals(1, parseSharedProjects("[$project]")!!.size)
        assertNull(parseSharedProjects("{}"))
        assertNull(parseSharedProject("""{"id":"p1"}"""))
    }

    @Test fun `only the owner or an administrator who may operate is offered to withdraw`() {
        val p = parseSharedProject(project)!!
        assertTrue(mayWithdraw(p, "ana", operator = true, admin = false))
        assertTrue(mayWithdraw(p, "root", operator = true, admin = true))
        assertFalse(mayWithdraw(p, "luis", operator = true, admin = false))
        assertFalse(mayWithdraw(p, "ana", operator = false, admin = false))
        assertFalse(mayWithdraw(p, "", operator = true, admin = false))
    }

    @Test fun `processes and material tests are read and another answer is not`() {
        val processes = parseProcesses("""{"processes":[{"id":"x","name":"Board A","job":null,"revision":1,"by":"ana","phases":[{"name":"top","tasks":["paste","place"],"state":"going"}]}]}""")!!
        assertEquals(listOf("paste", "place"), processes[0].phases[0].tasks)
        assertEquals("", processes[0].job)
        val test = parseMaterialTests("""{"tests":[{"id":"t","material":"Birch","kind":"cut","power_pct":80,"speed_mm_min":300,"passes":2,"thickness_mm":null}]}""")!![0]
        assertNull(test.thicknessMm)
        assertEquals(2L, test.passes)
        assertNull(parseProcesses("[]"))
        assertNull(parseMaterialTests("{}"))
    }

    @Test fun `the outputs of a head are read and the phone only has bodies that switch off`() {
        val outputs = parseHeadOutputs("""{"actuators":[{"id":1,"configured":true,"mode":"pwm","percent":40,"timed_out":false}],"dispenser":{"configured":true,"phase":"pulsing"}}""")!!
        assertEquals(40, outputs.actuators[0].percent)
        assertEquals("pulsing", outputs.dispenserPhase)
        assertNull(parseHeadOutputs("""{"actuators":[]}"""))
        assertEquals(0, JSONObject(HeadOff.actuator(3)).getInt("percent"))
        assertEquals("stop", JSONObject(HeadOff.dispenser()).getString("action"))
    }

    @Test fun `no call of the app switches an output of a head on or runs its check`() {
        val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.map { it.readText(Charsets.UTF_8) }.toList()
        val calls = sources.flatMap { Regex("/pnp/nodes/[^\"]*/(actuator|dispenser|selftest)\"[^\\n]*").findAll(it).map { m -> m.value }.toList() }
        assertEquals(2, calls.size)
        assertTrue(calls.all { it.contains("HeadOff.") })
    }

    @Test fun `the files of a printer are read and a name is never a path`() {
        val files = parsePrinterFiles("""{"files":[{"name":"a.3mf","bytes":2048}],"skipped":0,"max_bytes":100}""")!!
        assertEquals(2048L, files.files[0].bytes)
        assertEquals(100L, files.maxBytes)
        assertNull(parsePrinterFiles("{}"))
        assertEquals("x.3mf", safeFileName("../../x.3mf"))
        assertEquals("x.3mf", safeFileName("c:\\dir\\x.3mf"))
        assertEquals("printer.3mf", safeFileName(".."))
        assertEquals("ab.3mf", safeFileName("a:b?.3mf"))
        assertTrue(safeFileName("n".repeat(300) + ".3mf").let { it.length == 100 && it.endsWith(".3mf") })
    }
}
