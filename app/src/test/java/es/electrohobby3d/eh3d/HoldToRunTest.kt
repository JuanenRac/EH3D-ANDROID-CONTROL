// EH3D-ANDROID-CONTROL - the hold-to-run button of a jog and of a test fire, and the pairing by the QR code of Studio: the rules, without a screen. Not tried on a machine.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.HoldTicket
import es.electrohobby3d.eh3d.model.HoldToRun
import es.electrohobby3d.eh3d.network.Eh3dApi
import es.electrohobby3d.eh3d.network.PinStore
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class HoldToRunTest {
    @Test
    fun the_answer_of_the_server_gives_the_hold_within_its_bounds() {
        assertEquals(HoldTicket("h1", 500, 60), HoldToRun.parseTicket("""{"hold":"h1","beat_ms":500,"max_s":60}"""))
        // what the server could never send is held to its own bounds, and a missing value takes its default
        assertEquals(HoldTicket("h2", 2000, 5), HoldToRun.parseTicket("""{"hold":"h2","beat_ms":99999,"max_s":1}"""))
        assertEquals(HoldTicket("h3", HoldToRun.DEFAULT_BEAT_MS, HoldToRun.DEFAULT_MAX_S), HoldToRun.parseTicket("""{"hold":"h3"}"""))
        assertNull(HoldToRun.parseTicket("""{"beat_ms":500}"""))
        assertNull(HoldToRun.parseTicket("not json"))
    }

    @Test
    fun the_phone_beats_twice_in_each_window_and_lets_go_at_the_longest_time() {
        val ticket = HoldTicket("h", 500, 60)
        assertEquals(250, HoldToRun.beatEveryMs(ticket))
        assertEquals(50, HoldToRun.beatEveryMs(HoldTicket("h", 60, 60)))
        assertFalse(HoldToRun.overdue(ticket, 1_000, 60_999))
        assertTrue(HoldToRun.overdue(ticket, 1_000, 61_000))
    }

    @Test
    fun the_orders_name_the_hold_and_only_cnc_jogs_and_only_a_laser_fires() {
        assertEquals(true, JSONObject(HoldToRun.askBody()).getBoolean("confirm"))
        val jog = JSONObject(HoldToRun.jogBody("x", -1.0, 600.0, "h9"))
        assertEquals("x", jog.getString("axis"))
        assertEquals(-1.0, jog.getDouble("distance_mm"), 0.0)
        assertEquals("h9", jog.getString("hold"))
        val fire = JSONObject(HoldToRun.fireBody(HoldToRun.FIRE_POWER_PCT, HoldToRun.FIRE_SECONDS, "h9"))
        assertEquals("h9", fire.getString("hold"))
        assertTrue(fire.getDouble("power_pct") <= 1.0)
        assertTrue(HoldToRun.jogs("cnc") && !HoldToRun.jogs("laser") && !HoldToRun.jogs("printer3d"))
        assertTrue(HoldToRun.fires("laser") && !HoldToRun.fires("cnc"))
        assertEquals("jog", HoldToRun.JOG_ROUTE)
        assertEquals("laser/test-fire", HoldToRun.FIRE_ROUTE)
    }

    @Test
    fun only_a_server_that_says_it_is_off_switches_moving_by_hand_off() {
        assertFalse(HoldToRun.parseEnabled("""{"enabled":false,"required":false}"""))
        assertTrue(HoldToRun.parseEnabled("""{"enabled":true}"""))
        // a server from before the switch does not say, and an answer that cannot be read decides nothing: the server still refuses by itself
        assertTrue(HoldToRun.parseEnabled("""{"required":false}"""))
        assertTrue(HoldToRun.parseEnabled("not json"))
    }

    @Test
    fun the_switch_is_read_from_the_motion_unlock_of_the_login() {
        var asked = ""
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            asked = exchange.requestMethod + " " + exchange.requestURI.path
            val body = "{\"enabled\":false}".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            assertFalse(runBlocking { Eh3dApi("http://127.0.0.1:${server.address.port}", "t_phone").handMotionEnabled() })
        } finally {
            server.stop(0)
        }
        assertEquals("GET /api/v1/auth/motion-unlock", asked)
    }

    @Test
    fun the_pairing_takes_only_a_qr_code_of_studio_for_this_server() {
        val pin = "A".repeat(43) + "="
        val kept = HashMap<String, String>()
        val store = PinStore({ kept[it] }, { k, v -> kept[k] = v }, { kept.remove(it) })
        assertEquals(null to pin, PinStore.parseQr("eh3d-pin:$pin"))
        assertEquals("server.local" to pin, PinStore.parseQr("eh3d-pin:server.local:$pin"))
        assertNull(PinStore.parseQr("https://example.com"))
        store.add(pin, "server.local")
        assertEquals(listOf(pin), store.pins("server.local"))
        assertEquals("server.local", hostOf("https://server.local:18200"))
        assertEquals("", hostOf(""))
    }

    @Test
    fun the_steps_the_feed_and_the_test_fire_are_settings_of_the_app_with_their_defaults() {
        val d = es.electrohobby3d.eh3d.model.HoldSettings()
        assertEquals(listOf(0.1, 1.0, 10.0), d.stepsMm)
        assertEquals(600.0, d.feed, 0.0)
        assertEquals(1.0, d.firePct, 0.0)
        assertEquals(0.2, d.fireSeconds, 0.0)
        assertTrue(d.valid())
        assertEquals("0.1, 1, 10", d.stepsText())
        // written by the person, with a point or a comma as the decimal mark
        val s = es.electrohobby3d.eh3d.model.HoldSettings.of("0,05; 0,5; 5", "300", "0,5", "0.1")!!
        assertEquals(listOf(0.05, 0.5, 5.0), s.stepsMm)
        assertEquals(0.5, s.firePct, 0.0)
        assertNull(es.electrohobby3d.eh3d.model.HoldSettings.of("1, 2", "600", "1", "0.2"))
        assertNull(es.electrohobby3d.eh3d.model.HoldSettings.of("0.1, 1, 10", "0", "1", "0.2"))
        assertNull(es.electrohobby3d.eh3d.model.HoldSettings.of("0.1, 1, 10", "600", "101", "0.2"))
        assertNull(es.electrohobby3d.eh3d.model.HoldSettings.of("0.1, 1, 10", "600", "1", "11"))
        // kept on the phone and read back; a kept value that is not valid gives the defaults
        val kept = es.electrohobby3d.eh3d.model.HoldSettings.pairs(s).toMap()
        assertEquals(s, es.electrohobby3d.eh3d.model.HoldSettings.read { kept[it] })
        assertEquals(d, es.electrohobby3d.eh3d.model.HoldSettings.read { null })
        assertEquals(d, es.electrohobby3d.eh3d.model.HoldSettings.read { if (it == es.electrohobby3d.eh3d.model.HoldSettings.KEY_FEED) "99999" else kept[it] })
    }
}
