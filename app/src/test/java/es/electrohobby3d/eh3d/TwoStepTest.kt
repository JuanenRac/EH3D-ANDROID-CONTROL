// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/TwoStepTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - two-step sign-in: the cases shared with the iPhone app and what the client sends to a server that is a socket of this computer.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.TwoStep
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class TwoStepTest {
    private val cases = JSONObject(File("src/test/resources/shared-cases/totp_cases.json").readText(Charsets.UTF_8))

    /** Runs [block] against a server that answers with [reply] (the path) and writes down the path and the body of every request. */
    private fun withServer(reply: (String) -> Pair<Int, String>, block: (Eh3dApi, List<Pair<String, String>>) -> Unit) {
        val seen = CopyOnWriteArrayList<Pair<String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.rawPath
            seen.add(path to exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val (status, text) = reply(path)
            val bytes = text.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try { block(Eh3dApi("http://127.0.0.1:${server.address.port}"), seen) } finally { server.stop(0) }
    }

    @Test fun `the sign-in asks for the code as the shared cases say`() {
        val rows = cases.getJSONArray("refusals")
        for (i in 0 until rows.length()) {
            val c = rows.getJSONObject(i)
            assertEquals(c.toString(), c.getBoolean("asks"), TwoStep.asksCode(c.getBoolean("asking"), c.getInt("status"), c.getString("code")))
        }
    }

    @Test fun `a typed code is sent as the shared cases say`() {
        val rows = cases.getJSONArray("codes")
        for (i in 0 until rows.length()) {
            val c = rows.getJSONObject(i)
            assertEquals(c.toString(), c.getString("sent"), TwoStep.clean(c.getString("typed")))
        }
    }

    @Test fun `a login carries the code only when there is one`() = withServer({ 200 to """{"token":"t_1"}""" }) { api, seen ->
        runBlocking { api.login("ana", "secret phrase"); api.login("ana", "secret phrase", "123456") }
        assertFalse(JSONObject(seen[0].second).has("code"))
        assertEquals("123456", JSONObject(seen[1].second).getString("code"))
    }

    @Test fun `a refusal for the code keeps its own word and is not sent twice`() {
        for ((status, code) in listOf(401 to "totp_required", 401 to "totp_invalid", 401 to "totp_used", 429 to "throttled")) {
            withServer({ status to """{"error":"$code"}""" }) { api, seen ->
                val refused = assertThrows(ApiException::class.java) { runBlocking { api.login("ana", "secret phrase", "000000") } }
                assertEquals(code, refused.code)
                assertEquals(status, refused.status)
                assertEquals(1, seen.size)
            }
        }
    }

    @Test fun `the routes of the account send their fields and read their answers`() = withServer({ path ->
        200 to when (path.removePrefix("/api/v1/auth/totp")) {
            "" -> """{"enabled":true,"recovery_left":7}"""
            "/setup" -> """{"secret":"ABCDEFGH","uri":"otpauth://totp/x?secret=ABCDEFGH"}"""
            "/disable" -> """{"ok":true}"""
            else -> """{"recovery_codes":["aaaa-bbbb-cccc-dddd"]}"""
        }
    }) { api, seen ->
        runBlocking {
            assertEquals(7, api.totpStatus().recoveryLeft)
            assertEquals("ABCDEFGH", api.totpSetup("pw").secret)
            assertEquals(listOf("aaaa-bbbb-cccc-dddd"), api.totpEnable("123456"))
            api.totpDisable("pw", "123456")
            assertEquals(1, api.totpRecoveryCodes("pw", "123456").size)
        }
        assertEquals(listOf("", "/setup", "/enable", "/disable", "/recovery-codes"), seen.map { it.first.removePrefix("/api/v1/auth/totp") })
        assertEquals(setOf("password"), JSONObject(seen[1].second).keys().asSequence().toSet())
        assertEquals(setOf("code"), JSONObject(seen[2].second).keys().asSequence().toSet())
        assertEquals(setOf("password", "code"), JSONObject(seen[3].second).keys().asSequence().toSet())
    }

    @Test fun `an address that is not otpauth is never kept and a wrong answer is nothing`() {
        assertEquals("", TwoStep.parseSetup("""{"secret":"ABCD","uri":"https://example.org"}""")?.uri)
        assertNull(TwoStep.parseSetup("""{"uri":"otpauth://x"}"""))
        assertNull(TwoStep.parseStatus("""{"recovery_left":1}"""))
        assertNull(TwoStep.parseRecovery("""{"recovery_codes":[]}"""))
    }
}
