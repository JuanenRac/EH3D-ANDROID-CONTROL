// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/NodeUpdatesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The firmware updates of the drilling nodes and the settings of MQTT as the phone reads them (simulated answers: no real server, node or broker).
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.Identity
import es.electrohobby3d.eh3d.model.canWriteSetting
import es.electrohobby3d.eh3d.model.keepsCheckedImage
import es.electrohobby3d.eh3d.model.parseCheckedImage
import es.electrohobby3d.eh3d.model.parseRestarting
import es.electrohobby3d.eh3d.model.parseShownCertificate
import es.electrohobby3d.eh3d.model.sendBody
import es.electrohobby3d.eh3d.model.updateMayBeRunning
import es.electrohobby3d.eh3d.model.parseContract
import es.electrohobby3d.eh3d.model.parseNodeUpdates
import es.electrohobby3d.eh3d.model.parseUpdateNodeInfo
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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

    @Test fun readingTheNodesSendsNothing() {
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
            runBlocking { assertEquals(2, api.nodeUpdates().nodes.size); assertEquals("0.1.0", api.updateNodeInfo("n1").version) }
        } finally { server.stop(0) }
        assertEquals(listOf("GET /api/v1/node-updates", "GET /api/v1/node-updates/n1/info"), seen.toList())
    }

    private val checkedBody = """{"node":"n1","sha256":"${"a".repeat(64)}","version":"0.2.0","from_version":"0.1.0","board":"s3-eth","bytes":3,"expires_in_s":600}"""

    @Test fun onlyAWholeCheckOfAnImageCanBeConfirmed() {
        assertEquals("0.1.0", parseCheckedImage(checkedBody)!!.fromVersion)
        assertNull(parseCheckedImage("{}"))
        assertNull(parseCheckedImage(checkedBody.replace("a".repeat(64), "a1")))
        assertNull(parseCheckedImage(checkedBody.replace("\"from_version\":\"0.1.0\",", "")))
        assertTrue(parseRestarting("""{"ok":true,"state":"restarting"}"""))
        assertFalse(parseRestarting("""{"ok":true}"""))
        assertFalse(parseRestarting("""{"ok":"true","state":"restarting"}"""))
    }

    @Test fun theConfirmationCarriesThePasswordAndTheCodeOnlyWhenThereIsOne() {
        val with = JSONObject(sendBody("ab", Identity("pw", " 123 456 ")))
        assertEquals(setOf("sha256", "confirm", "account_password", "code"), with.keys().asSequence().toSet())
        assertEquals("pw", with.getString("account_password"))
        assertEquals("123456", with.getString("code"))
        assertTrue(with.getBoolean("confirm"))
        assertFalse(JSONObject(sendBody("ab", Identity("pw", "  "))).has("code"))
    }

    @Test fun onlyARefusalOfTheIdentityKeepsTheCheckedImage() {
        for (code in listOf("account_password_required", "account_code_required", "wrong_password", "totp_invalid", "totp_used", "throttled")) assertTrue(code, keepsCheckedImage(code))
        for (code in listOf("nothing_staged", "machine_busy", "node_update_refused", "unreachable")) assertFalse(code, keepsCheckedImage(code))
        assertTrue(updateMayBeRunning(0, false))
        assertFalse(updateMayBeRunning(0, true))
        assertFalse(updateMayBeRunning(403, false))
    }

    @Test fun anImageIsCheckedAndThenConfirmedOnceWithTheIdentity() {
        val seen = CopyOnWriteArrayList<Pair<String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            seen.add(exchange.requestMethod + " " + exchange.requestURI.rawPath to exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val text = if (exchange.requestURI.rawPath.endsWith("/image")) checkedBody else """{"ok":true,"state":"restarting"}"""
            val bytes = text.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val api = Eh3dApi("http://127.0.0.1:${server.address.port}")
            runBlocking {
                val checked = api.checkNodeImage("n1", byteArrayOf(1, 2, 3), "SIG")
                api.sendNodeImage("n1", checked.sha256, Identity("pw", "123456"))
            }
        } finally { server.stop(0) }
        assertEquals(listOf("POST /api/v1/node-updates/n1/image", "POST /api/v1/node-updates/n1/send"), seen.map { it.first })
        assertEquals("AQID", JSONObject(seen[0].second).getString("image"))
        assertEquals("SIG", JSONObject(seen[0].second).getString("signature"))
        assertEquals("pw", JSONObject(seen[1].second).getString("account_password"))
        assertEquals("123456", JSONObject(seen[1].second).getString("code"))
    }

    @Test fun anHttpsNodeNeedsItsCertificateConfirmedBeforeAnUpdate() {
        val hash = "b".repeat(64)
        val list = parseNodeUpdates("""{"enabled":true,"nodes":[{"id":"a","scheme":"https","certificate_sha256":null},{"id":"b","scheme":"https","certificate_sha256":"$hash","certificate_changed":"cc"},{"id":"c"}]}""")!!
        assertEquals(listOf(true, false, false), list.nodes.map { it.needsCertificate })
        assertEquals(listOf("", "cc", ""), list.nodes.map { it.changed })
        assertEquals(hash, parseShownCertificate("""{"shown_sha256":"$hash"}"""))
        assertNull(parseShownCertificate("""{"shown_sha256":"bb"}"""))
        assertNull(parseShownCertificate("{}"))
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
