// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PrinterAccessTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the plain words of a printer and the history of its prints as the phone reads them, read only: the cases shared with the iPhone app (printer_access_cases.json: simulated answers and
// hostile ones), the limits, the words of the card and a socket of this computer for the two requests. Nothing here has talked to a real printer.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.ACCESS_MAX_ALERTS
import es.electrohobby3d.eh3d.model.ACCESS_SOUNDS
import es.electrohobby3d.eh3d.model.ACCESS_URGENCIES
import es.electrohobby3d.eh3d.model.ConnectionSettings
import es.electrohobby3d.eh3d.model.HISTORY_ASK
import es.electrohobby3d.eh3d.model.HISTORY_KINDS
import es.electrohobby3d.eh3d.model.HistoryEvent
import es.electrohobby3d.eh3d.model.accessMissing
import es.electrohobby3d.eh3d.model.cleanAccessText
import es.electrohobby3d.eh3d.model.parsePrinterAccess
import es.electrohobby3d.eh3d.model.parsePrinterHistory
import es.electrohobby3d.eh3d.model.urgencyRank
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class PrinterAccessTest {
    @After fun backToSpanish() { Tr.useTable("es", emptyMap()) }

    private val cases = JSONObject((javaClass.classLoader!!.getResource("shared-cases/printer_access_cases.json") ?: error("printer_access_cases.json is missing")).readText())

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.strings(name: String) = getJSONArray(name).let { a -> (0 until a.length()).map { a.getString(it) } }

    /** What a case sends: its `raw` text, or its `input` written as JSON. */
    private fun sent(case: JSONObject): String = if (case.has("raw")) case.getString("raw") else case.get("input").toString()

    @Test fun theAccessCasesSharedWithTheIphoneAreReadTheSameWay() {
        val list = cases.getJSONArray("access").objects()
        assertTrue(list.size >= 8)
        for (case in list) {
            val name = case.getString("name")
            val read = parsePrinterAccess(sent(case))
            if (case.isNull("expect")) { assertNull(name, read); continue }
            val want = case.getJSONObject("expect")
            assertNotNull(name, read)
            read!!
            assertEquals(name, want.getString("printer"), read.printer)
            assertEquals(name, want.getString("name"), read.name)
            assertEquals(name, want.getString("lang"), read.lang)
            assertEquals(name, want.getString("state"), read.state)
            assertEquals(name, want.getString("summary"), read.summary)
            assertEquals(name, want.getString("urgency"), read.urgency)
            assertEquals(name, want.getString("sound"), read.sound)
            assertEquals(name, want.getString("speak"), read.speak)
            assertEquals(name, want.getBoolean("large_text"), read.largeText)
            assertEquals(name, want.getBoolean("reviewed"), read.reviewed)
            val alerts = want.getJSONArray("alerts").objects()
            assertEquals(name, alerts.size, read.alerts.size)
            alerts.forEachIndexed { i, a ->
                assertEquals(name, a.getString("code"), read.alerts[i].code)
                assertEquals(name, a.getString("urgency"), read.alerts[i].urgency)
                assertEquals(name, a.getString("sound"), read.alerts[i].sound)
                assertEquals(name, a.getString("plain"), read.alerts[i].plain)
            }
        }
    }

    @Test fun theHistoryCasesSharedWithTheIphoneAreReadTheSameWay() {
        val list = cases.getJSONArray("history").objects()
        assertTrue(list.size >= 6)
        for (case in list) {
            val name = case.getString("name")
            val read = parsePrinterHistory(sent(case))
            if (case.isNull("expect")) { assertNull(name, read); continue }
            val want = case.getJSONObject("expect")
            assertNotNull(name, read)
            read!!
            assertEquals(name, want.getString("printer"), read.printer)
            assertEquals(name, want.getLong("kept"), read.kept)
            val events = want.getJSONArray("events").objects()
            assertEquals(name, events.size, read.events.size)
            events.forEachIndexed { i, e ->
                assertEquals(name, e.getLong("at"), read.events[i].atUnix)
                assertEquals(name, e.getString("kind"), read.events[i].kind)
                assertEquals(name, e.getString("job"), read.events[i].job)
                assertEquals(name, e.strings("alerts"), read.events[i].alerts)
            }
        }
    }

    @Test fun theLimitsOfTheCaseFileAreTheOnesOfTheCode() {
        val a = cases.getJSONObject("access_limits")
        val h = cases.getJSONObject("history_limits")
        assertEquals(a.getInt("alerts_kept"), ACCESS_MAX_ALERTS)
        assertEquals(h.getInt("alerts_kept"), ACCESS_MAX_ALERTS)
        val longText = "x".repeat(5000)
        val access = parsePrinterAccess(JSONObject().put("schema", "eh3d.printers.access/1").put("summary", longText).put("speak", longText)
            .put("alerts", JSONArray((0 until 100).map { JSONObject().put("plain", "y").put("code", longText).put("detail", longText) })).toString())!!
        assertEquals(a.getInt("summary_kept"), access.summary.length)
        assertEquals(a.getInt("speak_kept"), access.speak.length)
        assertEquals(a.getInt("alerts_kept"), access.alerts.size)
        assertEquals(a.getInt("code_kept"), access.alerts[0].code.length)
        assertEquals(a.getInt("detail_kept"), access.alerts[0].detail.length)
        val events = JSONArray((0 until 300).map { JSONObject().put("at_unix", it).put("kind", "started").put("job_name", longText).put("alerts", JSONArray((0 until 50).map { n -> "C$n" })) })
        val history = parsePrinterHistory(JSONObject().put("schema", "eh3d.printers.history/1").put("events", events).toString())!!
        assertEquals(h.getInt("events_kept"), history.events.size)
        assertEquals(h.getInt("alerts_kept"), history.events[0].alerts.size)
        assertEquals(h.getInt("job_kept"), history.events[0].job.length)
    }

    @Test fun anUrgencyOrASoundThatIsNotKnownIsNeverCalmOrLoud() {
        assertEquals(listOf("none", "info", "attention", "urgent"), ACCESS_URGENCIES)
        assertEquals(listOf("none", "soft", "alarm"), ACCESS_SOUNDS)
        assertEquals(0, urgencyRank("none"))
        assertEquals(3, urgencyRank("urgent"))
        assertEquals(2, urgencyRank("panic"))
    }

    @Test fun controlCharactersAndTheOnesThatTurnTheReadingOrderAreDropped() {
        assertEquals("abcdef", cleanAccessText("a\u0007b\u202ec\u200bd\u2066e\u0085f", 100))
        assertEquals("ab", cleanAccessText("abcd", 2))
        // a letter outside the first plane counts once
        assertEquals("😀😀", cleanAccessText("😀😀😀", 2))
    }

    @Test fun aServerWithoutTheRoutesIsToldApartFromAPrinterThatIsNotThere() {
        assertTrue(accessMissing(404, "http_404"))
        assertTrue(accessMissing(404, "not_found"))
        assertTrue(accessMissing(501, "not_implemented"))
        assertFalse(accessMissing(404, "unknown_printer"))
        assertFalse(accessMissing(501, "printers_off"))
        assertFalse(accessMissing(403, "forbidden_scope"))
        assertFalse(accessMissing(0, "unreachable"))
    }

    @Test fun everyKindAndUrgencyHasAWordOfItsOwnInSpanish() {
        Tr.useTable("es", emptyMap())
        val kinds = HISTORY_KINDS.map { historyKindWord(it) }
        assertEquals(kinds.size, kinds.toSet().size)
        val urgencies = ACCESS_URGENCIES.map { accessUrgencyWord(it) }
        assertEquals(urgencies.size, urgencies.toSet().size)
        assertEquals("Necesita atención", accessUrgencyWord("anything else"))
    }

    @Test fun aLineOfTheHistoryHasTheMomentTheKindTheJobAndTheAlerts() {
        Tr.useTable("es", emptyMap())
        val line = historyLine(HistoryEvent(1_700_000_000L, "failed", "caja", listOf("HMS_1", "HMS_2")), "es")
        assertTrue(line, line.contains(": La impresión falló (caja) - alertas: HMS_1, HMS_2"))
        val plain = historyLine(HistoryEvent(1_700_000_000L, "started", "", emptyList()), "es")
        assertTrue(plain, plain.endsWith(": Empezó una impresión"))
        // an unknown language does not break the line
        assertTrue(historyLine(HistoryEvent(0L, "paused", "", emptyList()), "xx").endsWith("Impresión en pausa"))
    }

    // ---- the requests, against a socket of this computer

    private fun server(status: Int, body: String, calls: MutableList<String>): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            calls.add("${exchange.requestMethod} ${exchange.requestURI.rawPath}?${exchange.requestURI.rawQuery} ${exchange.requestHeaders.getFirst("Authorization")}")
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server
    }

    private fun <T> ask(status: Int, body: String, calls: MutableList<String> = CopyOnWriteArrayList(), call: suspend (Eh3dApi) -> T): T {
        val server = server(status, body, calls)
        try {
            val api = Eh3dApi("http://127.0.0.1:${server.address.port}", "t_abc", ConnectionSettings(retries = 0))
            api.autoRefresh = false
            return runBlocking { call(api) }
        } finally { server.stop(0) }
    }

    @Test fun theWordsAndTheHistoryAreAskedWithOneGetEachWithTheLanguageAndTheLimitAndNothingElseIsSent() {
        val calls = CopyOnWriteArrayList<String>()
        val access = ask(200, """{"schema":"eh3d.printers.access/1","printer":"a b","summary":"Printing.","urgency":"none"}""", calls) { it.printerAccess("a b", "pt") }
        assertEquals("Printing.", access.summary)
        val history = ask(200, """{"schema":"eh3d.printers.history/1","printer":"a b","kept":200,"events":[]}""", calls) { it.printerHistory("a b") }
        assertEquals(0, history.events.size)
        assertEquals(listOf("GET /api/v1/printers/a+b/access?lang=pt Bearer t_abc", "GET /api/v1/printers/a+b/history?limit=$HISTORY_ASK Bearer t_abc"), calls.toList())
    }

    @Test fun anOlderServerARefusalOrAnotherServiceIsAnErrorWithItsCode() {
        for ((status, body, code) in listOf(
            Triple(404, "not found", "http_404"), Triple(501, """{"error":"printers_off","detail":"off"}""", "printers_off"), Triple(403, """{"error":"forbidden_scope"}""", "forbidden_scope"),
            Triple(404, """{"error":"unknown_printer","detail":"no"}""", "unknown_printer"),
            Triple(200, "<html>router</html>", "bad_json"), Triple(200, "[]", "bad_json"), Triple(200, """{"schema":"eh3d.printers.status/1"}""", "bad_json"),
        )) {
            for (call in listOf<suspend (Eh3dApi) -> Any>({ it.printerAccess("a", "en") }, { it.printerHistory("a") })) {
                val error = assertThrows(ApiException::class.java) { ask(status, body, call = call) }
                assertEquals(body, status, error.status)
                assertEquals(body, code, error.code)
            }
        }
    }
}
