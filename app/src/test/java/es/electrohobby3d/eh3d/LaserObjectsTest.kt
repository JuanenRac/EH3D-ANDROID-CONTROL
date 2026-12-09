// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LaserObjectsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the settings of single objects of a laser job: the section `objects` of the settings contract (the copy of the app), the texts in eight languages, the reading of the two answers
// of the server, the rules that decide before anything is sent (the same as the server and Studio), the limits that can only be hardened, the request of the check and the client against a simulated
// server. All the data is made up; nothing was tried on a laser.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.LaserObjects
import es.electrohobby3d.eh3d.model.LaserObjectsTexts
import es.electrohobby3d.eh3d.model.ObjectEdit
import es.electrohobby3d.eh3d.model.ObjectList
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class LaserObjectsTest {
    private val languages = listOf("en", "es", "it", "de", "fr", "pt", "zh", "ja")
    private val digest = "a".repeat(64)

    /** The list of the made-up drawing of the tests of the server: two objects on the layer `cut` (30 % at 600) and one on `mark` (10 % at 3000) on a machine of at most 40 %, 6000 mm/min and 100 passes. */
    private fun listText(onExcess: String = """["reject"]""", most: Int = 1000) = """
        {"count":3,"digest":"$digest",
         "objects":[{"id":"logo","name":"Logo","layer":"cut","strokes":1,"length_mm":68.284},{"id":"s2","name":"s2","layer":"mark","strokes":1,"length_mm":1.0},{"id":"logo~2","name":"logo~2","layer":"cut","strokes":2,"length_mm":10}],
         "layers":[{"layer":"cut","power_pct":30,"speed":600},{"layer":"mark","power_pct":10,"speed":3000}],
         "limits":{"max_power_pct":40,"max_speed":6000,"max_passes":100,"max_overrides":$most,"on_excess":$onExcess}}
    """.trimIndent()

    private fun list(onExcess: String = """["reject"]""", most: Int = 1000): ObjectList = LaserObjects.parseList(listText(onExcess, most))!!

    private fun edits(vararg pairs: Pair<String, ObjectEdit>) = mapOf(*pairs)

    @Before fun texts() { LaserObjectsTexts.install(File("src/main/assets/laser-objects-texts.json").readText(Charsets.UTF_8)) }

    // ---- the section of the contract

    private val section: JSONObject = JSONObject(File("src/main/assets/settings-contract.json").readText(Charsets.UTF_8)).getJSONObject("objects")

    private fun entries(): List<JSONObject> = (section.getJSONArray("keys").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }) + (section.getJSONArray("set").let { a -> (0 until a.length()).map { a.getJSONObject(it) } })

    @Test fun theCopyOfTheContractHasTheSectionOfTheObjects() {
        assertEquals(LaserObjects.SCHEMA, section.getString("schema"))
        assertEquals("laser", section.getString("plugin"))
        assertEquals(listOf("power", "speed", "passes", "mode", "layer", "on_excess", "max_overrides"), entries().map { it.getString("key") })
    }

    @Test fun theCodesOfTheAppAreTheCodesOfTheContract() {
        val codes = section.getJSONArray("codes").let { a -> (0 until a.length()).map { a.getString(it) } }
        assertEquals(codes, LaserObjects.CODES)
        assertEquals(15, codes.size)
        for (code in codes) assertTrue(code, section.getJSONObject("codes_when").getString(code).isNotBlank())
    }

    @Test fun everyKeyHasItsLabelAndItsHelpInEightLanguages() {
        for (e in entries()) for (what in listOf("label", "help")) for (lang in listOf("en", "es", "de", "fr", "it", "ja", "zh", "pt")) {
            assertTrue("${e.getString("key")} $what $lang", e.getJSONObject(what).optString(lang).isNotBlank())
        }
    }

    @Test fun thePowerCanOnlyBeLoweredAndTheSpeedOnlyRaised() {
        val by = entries().associateBy { it.getString("key") }
        assertEquals("tighten_only", by.getValue("power").getJSONObject("write").getString("mode"))
        assertEquals("lower", by.getValue("power").getJSONObject("write").getString("stricter"))
        assertEquals("tighten_only", by.getValue("speed").getJSONObject("write").getString("mode"))
        assertEquals("higher", by.getValue("speed").getJSONObject("write").getString("stricter"))
        assertEquals("any", by.getValue("mode").getJSONObject("write").getString("mode"))
        assertEquals(LaserObjects.MAX_OVERRIDES, by.getValue("max_overrides").getInt("max"))
        assertEquals("reject", by.getValue("on_excess").getString("default"))
        assertEquals("reject", by.getValue("on_excess").getJSONObject("write").getString("stricter"))
    }

    // ---- the texts

    @Test fun theTextsAreTheRowsOfStudioInEightLanguagesWithTheSameHoles() {
        val keys = LaserObjectsTexts.keys()
        assertEquals(53, keys.size)
        val hole = Regex("""\{[a-z]+\}""")
        for (key in keys) {
            val english = LaserObjectsTexts.text(key, "en")
            for (lang in languages) {
                val text = LaserObjectsTexts.text(key, lang)
                assertTrue("$key $lang", text.isNotBlank() && text != key)
                assertEquals("$key $lang", hole.findAll(english).map { it.value }.sorted().toList(), hole.findAll(text).map { it.value }.sorted().toList())
            }
        }
        // only English is allowed to read like English (a table that is only English is not translated)
        assertEquals("Ajustes por objeto", LaserObjectsTexts.text("lo_title", "es"))
        assertEquals("Definições por objeto", LaserObjectsTexts.text("lo_title", "pt-PT"))
    }

    @Test fun everyRuleOfTheContractHasItsSentenceInEveryLanguage() {
        for (code in LaserObjects.CODES) {
            val key = LaserObjects.codeKey(code)
            assertNotNull(code, key)
            assertTrue(code, key in LaserObjectsTexts.keys())
            for (lang in languages) assertTrue("$code $lang", LaserObjectsTexts.codeText(code, lang) != code)
        }
        assertEquals("a code of another family is shown as it is", "NOT-MINE", LaserObjectsTexts.codeText("NOT-MINE", "es"))
        assertEquals("a code a newer server adds is shown as it is", LaserObjects.CODE_PREFIX + "NEW", LaserObjectsTexts.codeText(LaserObjects.CODE_PREFIX + "NEW", "es"))
        assertNull(LaserObjects.codeKey("other"))
        assertEquals("lo_code_power_above_layer", LaserObjects.codeKey(LaserObjects.POWER_ABOVE_LAYER))
    }

    @Test fun aTextFillsItsHolesAndAnUnknownKeyIsShownAsItIs() {
        assertEquals("The server accepts these changes (3).", LaserObjectsTexts.text("lo_accepted", "en", mapOf("n" to 3)))
        assertEquals("lo_nothing", LaserObjectsTexts.text("lo_nothing", "en"))
        assertEquals("a language the table does not have shows English", LaserObjectsTexts.text("lo_title", "en"), LaserObjectsTexts.text("lo_title", "xx"))
    }

    // ---- what the server says

    @Test fun theListOfTheObjectsIsRead() {
        val l = list()
        assertEquals(3, l.count)
        assertEquals(digest, l.digest)
        assertEquals(listOf("logo", "s2", "logo~2"), l.objects.map { it.id })
        assertEquals("Logo", l.objects[0].name)
        assertEquals(68.284, l.objects[0].lengthMm, 1e-9)
        assertEquals(2, l.objects[2].strokes)
        assertEquals(listOf("cut", "mark"), l.layers.map { it.layer })
        assertEquals(40.0, l.limits.maxPowerPct, 0.0)
        assertEquals(6000.0, l.limits.maxSpeed, 0.0)
        assertEquals(100, l.limits.maxPasses)
        assertEquals(listOf("reject"), l.limits.onExcess)
    }

    @Test fun aListThatIsNotOneIsRefusedAndNeverBecomesAnEmptyList() {
        assertNull(LaserObjects.parseList("not json"))
        assertNull(LaserObjects.parseList("{}"))
        assertNull(LaserObjects.parseList("""{"objects":[{"name":"no id"}],"layers":[],"limits":{"max_power_pct":1,"max_speed":1,"max_passes":1}}"""))
        assertNull(LaserObjects.parseList("""{"objects":[],"layers":[{"layer":"a"}],"limits":{"max_power_pct":1,"max_speed":1,"max_passes":1}}"""))
        assertNull(LaserObjects.parseList("""{"objects":[],"layers":[],"limits":{"max_power_pct":"1","max_speed":1,"max_passes":1}}"""))
    }

    @Test fun theMostChangesAreNeverOverThousandAndRejectIsAlwaysThere() {
        assertEquals(1000, list(most = 5000).limits.maxOverrides)
        assertEquals(7, list(most = 7).limits.maxOverrides)
        assertEquals(listOf("reject", "clamp"), list("""["reject","clamp"]""").limits.onExcess)
        assertEquals("a machine that only says clamp still has reject", listOf("reject"), list("""["clamp"]""").limits.onExcess)
        assertEquals(listOf("reject"), list("[]").limits.onExcess)
    }

    @Test fun theCheckIsReadWithWhatTheServerDidNotDo() {
        val c = LaserObjects.parseChecked(
            """{"ok":true,"applied":false,"forwarded":false,"digest_matches":false,"on_excess":"clamp","count":2,
                "overrides":[{"id":"logo","power":30.0,"passes":100},{"id":"s2","speed":4000.0,"mode":"skip","layer":"mark"}],
                "notes":[{"code":"PHOENIX-LASER-OBJ-POWER-ABOVE-LAYER","object":"logo","message":"brought back"},{"object":"x"}]}""",
        )!!
        assertFalse(c.applied)
        assertFalse(c.forwarded)
        assertEquals(2, c.count)
        assertEquals(false, c.digestMatches)
        assertEquals(listOf(LaserObjects.POWER_ABOVE_LAYER), c.notes.map { it.code })
        assertEquals("logo", c.notes[0].objectId)
        assertEquals(30.0, c.overrides[0].power!!, 0.0)
        assertEquals(100, c.overrides[0].passes)
        assertEquals("skip", c.overrides[1].mode)
        assertEquals("mark", c.overrides[1].layer)
        assertNull("no digest sent, nothing said", LaserObjects.parseChecked("""{"ok":true,"overrides":[]}""")!!.digestMatches)
        assertNull(LaserObjects.parseChecked("""{"ok":false}"""))
        assertNull(LaserObjects.parseChecked("[]"))
    }

    @Test fun aRefusalIsTheCodeAtTheStartOfTheDetailAndTheFirstObjectBetweenQuotes() {
        val r = LaserObjects.refusalOf("bad_objects", "PHOENIX-LASER-OBJ-POWER-ABOVE-LAYER: the power of 'logo' is over 30")!!
        assertEquals(LaserObjects.POWER_ABOVE_LAYER, r.code)
        assertEquals("logo", r.objectId)
        assertEquals("", LaserObjects.refusalOf("bad_objects", "PHOENIX-LASER-OBJ-TOO-MANY: more than 1")!!.objectId)
        assertNull("another code of the server is not a rule", LaserObjects.refusalOf("bad_request", "PHOENIX-LASER-OBJ-EMPTY: 'x'"))
        assertNull("a detail with no code first is not a rule", LaserObjects.refusalOf("bad_objects", "something 'x'"))
    }

    // ---- the job

    @Test fun theJobIsAnObjectWithPathsAndOperations() {
        assertNotNull(LaserObjects.parseDrawing(LaserObjects.EXAMPLE_DRAWING).value)
        assertEquals("syntax", LaserObjects.parseDrawing("{").reason)
        assertEquals("shape", LaserObjects.parseDrawing("""{"paths":[],"operations":[]}""").reason)
        assertEquals("shape", LaserObjects.parseDrawing("""{"paths":[{"points":[]}]}""").reason)
        assertEquals("syntax", LaserObjects.parseDrawing("[]").reason)
        val body = JSONObject(LaserObjects.listBody(LaserObjects.parseDrawing("""{"paths":[{"id":"a"}],"operations":[],"other":1}""").value!!))
        assertEquals(listOf("operations", "paths"), body.keys().asSequence().sorted().toList())
    }

    // ---- what a person types

    @Test fun nothingTypedIsNoChangeAndAValueOutOfItsRangeIsBadValue() {
        assertEquals(null to null, LaserObjects.toOverride("a", ObjectEdit()))
        assertEquals(null to null, LaserObjects.toOverride("a", ObjectEdit(power = "  ")))
        for (bad in listOf(ObjectEdit(power = "0"), ObjectEdit(power = "100.5"), ObjectEdit(power = "-3"), ObjectEdit(power = "1e1"), ObjectEdit(power = "NaN"), ObjectEdit(power = "5f"),
            ObjectEdit(speed = "0.5"), ObjectEdit(speed = "30001"), ObjectEdit(passes = "0"), ObjectEdit(passes = "2.5"), ObjectEdit(passes = "1001"), ObjectEdit(mode = "burn"),
            ObjectEdit(layer = "a,b"), ObjectEdit(layer = "x".repeat(65)), ObjectEdit(layer = "a" + 7.toChar() + "b"))) {
            assertEquals(bad.toString(), LaserObjects.BAD_VALUE, LaserObjects.toOverride("a", bad).second?.code)
            assertEquals("a", LaserObjects.toOverride("a", bad).second?.objectId)
        }
    }

    @Test fun aValueInItsRangeIsTheChangeAndAMarkOfDecimalsCanBeACommaOrAPoint() {
        val (o, refusal) = LaserObjects.toOverride("a", ObjectEdit(power = "12,5", speed = "700.5", passes = "3", mode = " Engrave ", layer = " MARK "))
        assertNull(refusal)
        assertEquals(12.5, o!!.power!!, 0.0)
        assertEquals(700.5, o.speed!!, 0.0)
        assertEquals(3, o.passes)
        assertEquals("engrave", o.mode)
        assertEquals("mark", o.layer)
        assertEquals(100.0, LaserObjects.toOverride("a", ObjectEdit(power = "100")).first!!.power!!, 0.0)
        assertEquals(1000, LaserObjects.toOverride("a", ObjectEdit(passes = "1000")).first!!.passes)
        assertEquals(30000.0, LaserObjects.toOverride("a", ObjectEdit(speed = "30000")).first!!.speed!!, 0.0)
    }

    // ---- the limits only get harder

    @Test fun theMostChangesOfARequestCanOnlyBeLowered() {
        assertEquals(1000, LaserObjects.hardenedMax(5000, ""))
        assertEquals(1000, LaserObjects.hardenedMax(5000, "9999"))
        assertEquals(40, LaserObjects.hardenedMax(40, "99"))
        assertEquals(5, LaserObjects.hardenedMax(40, "5"))
        assertEquals(1, LaserObjects.hardenedMax(40, "0"))
        assertEquals(40, LaserObjects.hardenedMax(40, "abc"))
        assertEquals(1, LaserObjects.hardenedMax(0, ""))
    }

    @Test fun clampIsSentOnlyWhenThePersonChoseItAndTheMachineTakesIt() {
        assertEquals("reject", LaserObjects.allowedExcess(list().limits, "clamp"))
        assertEquals("reject", LaserObjects.allowedExcess(list("""["reject","clamp"]""").limits, "reject"))
        assertEquals("clamp", LaserObjects.allowedExcess(list("""["reject","clamp"]""").limits, "clamp"))
        assertEquals("reject", LaserObjects.allowedExcess(list("""["reject","clamp"]""").limits, "anything"))
    }

    // ---- the rules, before anything is sent

    private fun first(vararg pairs: Pair<String, ObjectEdit>, onExcess: String = "reject", most: Int = 1000, l: ObjectList = list()) =
        LaserObjects.previewRules(l, mapOf(*pairs), onExcess, most).first

    @Test fun changesInsideTheRulesAreTheOnesTheServerAcceptsInTheOrderOfTheObjects() {
        val p = LaserObjects.previewRules(
            list(),
            edits("logo~2" to ObjectEdit(layer = "MARK"), "s2" to ObjectEdit(speed = "4000", mode = "skip"), "logo" to ObjectEdit(power = "20", passes = "2")), "reject",
        )
        assertNull(p.first)
        assertTrue(p.notes.isEmpty())
        assertEquals(listOf("logo", "s2", "logo~2"), p.overrides.map { it.id })
        assertEquals("mark", p.overrides[2].layer)
    }

    @Test fun everyRuleRefusesWithItsCodeAndTheObject() {
        fun check(code: String, id: String, vararg pairs: Pair<String, ObjectEdit>) {
            val r = first(*pairs)
            assertEquals(code, r?.code)
            assertEquals(code, id, r?.objectId)
        }
        check(LaserObjects.POWER_ABOVE_LAYER, "logo", "logo" to ObjectEdit(power = "31"))
        check(LaserObjects.POWER_ABOVE_LAYER, "logo", "logo" to ObjectEdit(power = "41"))
        check(LaserObjects.SPEED_BELOW_LAYER, "s2", "s2" to ObjectEdit(speed = "2999"))
        check(LaserObjects.SPEED_OVER_LIMIT, "s2", "s2" to ObjectEdit(speed = "6001"))
        check(LaserObjects.PASSES_OVER_LIMIT, "logo", "logo" to ObjectEdit(passes = "101"))
        check(LaserObjects.UNKNOWN_LAYER, "logo", "logo" to ObjectEdit(layer = "zzz"))
        check(LaserObjects.BAD_VALUE, "logo", "logo" to ObjectEdit(power = "0"))
    }

    @Test fun theLayerAnObjectIsMovedToIsTheOneItsPowerAndSpeedAreHeldTo() {
        // moved to `mark` (10 % at 3000): 20 % is over the layer, 600 is under it
        assertEquals(LaserObjects.POWER_ABOVE_LAYER, first("logo" to ObjectEdit(layer = "mark", power = "20"))?.code)
        assertEquals(LaserObjects.SPEED_BELOW_LAYER, first("logo" to ObjectEdit(layer = "mark", speed = "600"))?.code)
        assertNull(first("logo" to ObjectEdit(layer = "mark", power = "10", speed = "3000")))
    }

    @Test fun aValueThatDoesNotReadComesBeforeTheRulesOfTheLayers() {
        val r = first("logo" to ObjectEdit(power = "99"), "s2" to ObjectEdit(power = "0"))
        assertEquals(LaserObjects.BAD_VALUE, r?.code)
        assertEquals("s2", r?.objectId)
    }

    @Test fun anUnknownLayerComesBeforeThePowerAndSpeedRules() {
        val r = first("logo" to ObjectEdit(power = "99"), "s2" to ObjectEdit(layer = "zzz"))
        assertEquals(LaserObjects.UNKNOWN_LAYER, r?.code)
        assertEquals("s2", r?.objectId)
    }

    @Test fun moreChangesThanTheMachineOrThePersonAllowAreRefusedAtTheOneThatIsOver() {
        val two = arrayOf("logo" to ObjectEdit(power = "20"), "s2" to ObjectEdit(speed = "4000"))
        val r = first(*two, most = 1)
        assertEquals(LaserObjects.TOO_MANY, r?.code)
        assertEquals("s2", r?.objectId)
        assertEquals(LaserObjects.TOO_MANY, first(*two, l = list(most = 1))?.code)
        assertNull(first(*two, l = list(most = 2)))
        // a value over what the machine says is never taken: the caller cannot raise it
        assertEquals(LaserObjects.TOO_MANY, first(*two, most = 5000, l = list(most = 1))?.code)
    }

    @Test fun withClampAnExcessIsANoteAndTheValueIsBroughtBackToTheLimit() {
        val p = LaserObjects.previewRules(list("""["reject","clamp"]"""), edits("logo" to ObjectEdit(power = "35", passes = "500"), "s2" to ObjectEdit(speed = "9000")), "clamp")
        assertNull(p.first)
        assertEquals(listOf(LaserObjects.POWER_ABOVE_LAYER, LaserObjects.PASSES_OVER_LIMIT, LaserObjects.SPEED_OVER_LIMIT), p.notes.map { it.code })
        assertEquals(listOf("logo", "logo", "s2"), p.notes.map { it.objectId })
    }

    @Test fun whatNoValueCanBringBackIsStillRefusedWithClamp() {
        // an object moved to a layer that is not there, and a value that is out of its range, are never clamped
        assertEquals(LaserObjects.UNKNOWN_LAYER, first("logo" to ObjectEdit(layer = "zzz"), onExcess = "clamp")?.code)
        assertEquals(LaserObjects.BAD_VALUE, first("logo" to ObjectEdit(power = "101"), onExcess = "clamp")?.code)
    }

    @Test fun thePreviewOfThePageUsesClampOnlyWhenTheMachineTakesIt() {
        val edit = edits("logo" to ObjectEdit(power = "35"))
        assertEquals(LaserObjects.POWER_ABOVE_LAYER, LaserObjects.previewOf(list(), edit, "clamp", "").first?.code)
        assertNull(LaserObjects.previewOf(list("""["reject","clamp"]"""), edit, "clamp", "").first)
        assertEquals(LaserObjects.TOO_MANY, LaserObjects.previewOf(list(), edits("logo" to ObjectEdit(power = "20"), "s2" to ObjectEdit(speed = "4000")), "reject", "1").first?.code)
    }

    @Test fun theStateOfThePageCanCheckOnlyWithAListAChangeAndNoBrokenRule() {
        val drawing = LaserObjects.parseDrawing(LaserObjects.EXAMPLE_DRAWING).value!!
        val loaded = LoadedObjects(drawing, list())
        assertFalse("no list", LaserObjectsUi().canCheck)
        assertNull(LaserObjectsUi().preview)
        assertFalse("no change", LaserObjectsUi(loaded = loaded).canCheck)
        assertTrue(LaserObjectsUi(loaded = loaded, edits = edits("logo" to ObjectEdit(power = "20"))).canCheck)
        assertFalse("a broken rule", LaserObjectsUi(loaded = loaded, edits = edits("logo" to ObjectEdit(power = "99"))).canCheck)
        assertFalse("busy", LaserObjectsUi(loaded = loaded, edits = edits("logo" to ObjectEdit(power = "20")), busy = true).canCheck)
    }

    // ---- the request of the check

    @Test fun theCheckCarriesTheJobTheChangesAndTheDigestAndOnlyTheWordsThatAreNotTheDefault() {
        val drawing = LaserObjects.parseDrawing(LaserObjects.EXAMPLE_DRAWING).value!!
        val l = list("""["reject","clamp"]""")
        val p = LaserObjects.previewRules(l, edits("logo" to ObjectEdit(power = "20", passes = "2"), "s2" to ObjectEdit(mode = "skip", layer = "cut")), "reject")
        val body = JSONObject(LaserObjects.checkBody(drawing, l, p, "reject", ""))
        assertEquals(digest, body.getString("digest"))
        assertEquals(3, body.getJSONArray("paths").length())
        assertEquals(2, body.getJSONArray("operations").length())
        assertFalse(body.has("on_excess"))
        assertFalse(body.has("max_overrides"))
        val ov = body.getJSONArray("overrides")
        assertEquals(2, ov.length())
        assertEquals(setOf("id", "power", "passes"), ov.getJSONObject(0).keys().asSequence().toSet())
        assertEquals(20.0, ov.getJSONObject(0).getDouble("power"), 0.0)
        assertEquals(setOf("id", "mode", "layer"), ov.getJSONObject(1).keys().asSequence().toSet())
        val clamp = JSONObject(LaserObjects.checkBody(drawing, l, p, "clamp", "7"))
        assertEquals("clamp", clamp.getString("on_excess"))
        assertEquals(7, clamp.getInt("max_overrides"))
        assertFalse("the most is sent only when it is lowered", JSONObject(LaserObjects.checkBody(drawing, l, p, "reject", "5000")).has("max_overrides"))
    }

    // ---- the client against a simulated server

    private class Seen(val method: String, val path: String, val authorization: String, val body: String)

    private fun withServer(answer: (Seen) -> Pair<Int, String>, block: (String, CopyOnWriteArrayList<Seen>) -> Unit) {
        val seen = CopyOnWriteArrayList<Seen>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/") { ex ->
            val body = ex.requestBody.readBytes().toString(Charsets.UTF_8)
            val s = Seen(ex.requestMethod, ex.requestURI.path, ex.requestHeaders.getFirst("Authorization").orEmpty(), body)
            seen += s
            val (status, text) = answer(s)
            val bytes = text.toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(status, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try { block("http://127.0.0.1:${server.address.port}", seen) } finally { server.stop(0) }
    }

    @Test fun theClientListsTheObjectsAndChecksTheChangesByTheTwoRoutesOfTheLaserPlugin() {
        val checkText = """{"ok":true,"applied":false,"forwarded":false,"digest_matches":true,"on_excess":"reject","count":1,"overrides":[{"id":"logo","power":20.0}],"notes":[]}"""
        withServer({ s -> if (s.path.endsWith("/objects/check")) 200 to checkText else 200 to listText() }) { origin, seen ->
            val api = Eh3dApi(origin, "tok")
            val drawing = LaserObjects.parseDrawing(LaserObjects.EXAMPLE_DRAWING).value!!
            val l = runBlocking { api.laserObjects("l1", LaserObjects.listBody(drawing)) }
            assertEquals(3, l.count)
            val preview = LaserObjects.previewOf(l, edits("logo" to ObjectEdit(power = "20")), "reject", "")
            val checked = runBlocking { api.checkLaserObjects("l1", LaserObjects.checkBody(drawing, l, preview, "reject", "")) }
            assertEquals(1, checked.count)
            assertEquals(true, checked.digestMatches)
            assertFalse(checked.applied)
            assertFalse(checked.forwarded)
            assertEquals(listOf("POST /api/v1/work/machines/l1/laser/objects", "POST /api/v1/work/machines/l1/laser/objects/check"), seen.map { "${it.method} ${it.path}" })
            assertEquals(listOf("Bearer tok", "Bearer tok"), seen.map { it.authorization })
            assertEquals(digest, JSONObject(seen[1].body).getString("digest"))
            val sent: JSONArray = JSONObject(seen[1].body).getJSONArray("overrides")
            assertEquals(1, sent.length())
            assertEquals("logo", sent.getJSONObject(0).getString("id"))
            assertEquals(20.0, sent.getJSONObject(0).getDouble("power"), 0.0)
        }
    }

    @Test fun aRefusedChangeComesBackAsTheCodeOfItsRuleAndTheObjectAndIsSentOnce() {
        val detail = "PHOENIX-LASER-OBJ-POWER-ABOVE-LAYER: the power of 'logo' is over the layer"
        withServer({ _ -> 422 to """{"error":"bad_objects","detail":"$detail"}""" }) { origin, seen ->
            val error = assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").checkLaserObjects("l1", "{}") } }
            assertEquals(422, error.status)
            assertEquals("bad_objects", error.code)
            val refusal = LaserObjects.refusalOf(error.code, error.message.orEmpty())!!
            assertEquals(LaserObjects.POWER_ABOVE_LAYER, refusal.code)
            assertEquals("logo", refusal.objectId)
            assertEquals("a refusal is not tried again", 1, seen.size)
        }
    }

    @Test fun aViewerOrAnotherPluginIsRefusedAndAnAnswerThatIsNotTheContractIsBadJson() {
        withServer({ _ -> 403 to """{"error":"forbidden","detail":"role"}""" }) { origin, _ ->
            assertTrue(assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").laserObjects("l1", "{}") } }.forbidden)
        }
        withServer({ _ -> 501 to """{"error":"not_supported","detail":"no objects"}""" }) { origin, _ ->
            assertEquals("not_supported", assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").laserObjects("c1", "{}") } }.code)
        }
        withServer({ _ -> 200 to """{"objects":"no"}""" }) { origin, _ ->
            assertEquals("bad_json", assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").laserObjects("l1", "{}") } }.code)
            assertEquals("bad_json", assertThrows(ApiException::class.java) { runBlocking { Eh3dApi(origin, "t").checkLaserObjects("l1", "{}") } }.code)
        }
    }
}
