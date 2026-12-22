// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/StopAllTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the stop of every machine against a simulated server on this computer: the request, the report and what is never called stopped. Nothing here has run against a machine.
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.parseStopAll
import es.electrohobby3d.eh3d.model.stopWord
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class StopAllTest {
    private val report = """{"at_unix":1,"hardware_emergency_stop":false,"needs_attention":true,"machines":[
        {"id":"c1","name":"Router","kind":"cnc","outcome":"stopped","evidence":"controller","detail":null},
        {"id":"l1","name":"Laser","kind":"laser","outcome":"not_reached","evidence":"none","detail":"no link"},
        {"id":"p1","name":"","kind":"printer3d","outcome":"something_new","evidence":"none"}]}"""

    private fun serve(status: Int, body: String, use: (String, List<String>) -> Unit) {
        val seen = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            seen += exchange.requestMethod + " " + exchange.requestURI.path
            val bytes = body.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try { use("http://127.0.0.1:${server.address.port}", seen) } finally { server.stop(0) }
    }

    @Test fun oneRequestAsksForTheStopAndTheReportSaysHowEachMachineEnded() = serve(200, report) { origin, seen ->
        val answer = runBlocking { Eh3dApi(origin, "t").stopEverything() }
        assertEquals(listOf("POST /api/v1/stop-all"), seen.toList())
        assertEquals(listOf("stopped", "not_reached", "error"), answer.machines.map { it.outcome })
        assertEquals("p1", answer.machines[2].name)
        assertTrue(answer.needsAttention)
        assertEquals("Detenida (confirmado)", stopWord(answer.machines[0]))
        assertEquals("La orden NO ha llegado a la máquina", stopWord(answer.machines[1]))
    }

    @Test fun aStopOfTheSimulationSaysSoAndAQuietWorkshopNeedsNoLook() {
        val answer = parseStopAll("""{"machines":[{"id":"c1","outcome":"stopped","evidence":"simulator"},{"id":"b1","outcome":"idle","evidence":"none"}]}""")!!
        assertFalse(answer.needsAttention)
        assertEquals("Detenida (solo en la simulación)", stopWord(answer.machines[0]))
    }

    @Test fun anAnswerThatIsNotAReportIsNeverReadAsAStop() {
        assertNull(parseStopAll("{}"))
        assertNull(parseStopAll("<html>"))
        serve(200, "{}") { origin, _ -> assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").stopEverything() } } }
        serve(404, """{"error":{"code":"not_found","message":"no"}}""") { origin, _ ->
            assertEquals(404, assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").stopEverything() } }.status)
        }
    }
}
