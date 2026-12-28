// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/NodeUpdatesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The firmware updates of the drilling nodes and the settings of MQTT as the phone reads them (simulated answers: no real server, node or broker).
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.canWriteSetting
import es.electrohobby3d.eh3d.model.parseContract
import es.electrohobby3d.eh3d.model.parseNodeUpdates
import es.electrohobby3d.eh3d.model.parseUpdateNodeInfo
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class NodeUpdatesTest {
    private val listBody = """{"enabled":true,"nodes":[{"id":"n1","name":"Bench","kind":"bungard","board":"s3-eth","address":"10.0.0.2:80","machine":"m1"},{"name":"no id"},{"id":"n2","kind":"aux"}],"evidence":"simulator"}"""

    @Test fun theListIsReadAndANodeWithoutAnIdIsLeftOut() {
        val list = parseNodeUpdates(listBody)!!
        assertTrue(list.enabled)
        assertEquals(listOf("n1", "n2"), list.nodes.map { it.id })
        assertEquals("s3-eth", list.nodes[0].board)
        assertEquals("n2", list.nodes[1].name)
    }

    @Test fun anAnswerThatIsNotTheContractIsNotAnEmptyList() {
        assertNull(parseNodeUpdates("{}"))
        assertNull(parseNodeUpdates("""{"enabled":"true","nodes":[]}"""))
        assertNull(parseNodeUpdates("""{"enabled":true}"""))
        assertNull(parseNodeUpdates("not json"))
    }

    @Test fun aNodeThatDoesNotSayItTakesUpdatesDoesNot() {
        assertEquals(false, parseUpdateNodeInfo("""{"version":"0.1.0"}""")!!.takesUpdates)
        assertEquals(false, parseUpdateNodeInfo("""{"version":"0.1.0","enabled":"true"}""")!!.takesUpdates)
        assertEquals(true, parseUpdateNodeInfo("""{"version":"0.1.0","enabled":true}""")!!.takesUpdates)
        assertNull(parseUpdateNodeInfo("""{"enabled":true}"""))
    }

    @Test fun thePhoneOnlyReadsTheNodes() {
        val seen = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            seen.add(exchange.requestMethod + " " + exchange.requestURI.rawPath)
            val text = if (exchange.requestURI.rawPath.endsWith("/info")) """{"version":"0.1.0","enabled":true}""" else listBody
            val bytes = text.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val api = Eh3dApi("http://127.0.0.1:${server.address.port}")
            runBlocking { assertEquals(2, api.nodeUpdates().nodes.size); assertEquals("0.1.0", api.updateNodeInfo("n 1").version) }
        } finally { server.stop(0) }
        assertEquals(listOf("GET /api/v1/node-updates", "GET /api/v1/node-updates/n%201/info"), seen.toList())
    }

    @Test fun theSettingsOfMqttAreShownAndOnlyTheirSwitchIsWritten() {
        val contract = parseContract(File("src/main/assets/settings-contract.json").readText(Charsets.UTF_8))!!
        val mqtt = contract.settings.filter { it.key.startsWith("mqtt_") }
        assertEquals(9, mqtt.size)
        for (s in mqtt) assertEquals(s.key, s.key == "mqtt_publish_enabled", canWriteSetting("admin", s))
        assertFalse(mqtt.any { it.secret })
        assertTrue(contract.settings.any { it.key == "node_update_enabled" })
    }
}
