// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/AutomationTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the scheduled jobs and the state of a Bambu Lab printer, with the same case files as the iPhone app.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.bambuHealthSentence
import es.electrohobby3d.eh3d.model.mayRemoveSchedule
import es.electrohobby3d.eh3d.model.parseBambuReading
import es.electrohobby3d.eh3d.model.parseSchedules
import es.electrohobby3d.eh3d.model.scheduleReasonSentence
import es.electrohobby3d.eh3d.model.scheduleStateSentence
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AutomationTest {
    private fun cases(file: String): List<JSONObject> {
        val list = JSONArray(javaClass.classLoader!!.getResource("shared-cases/$file")!!.readText(Charsets.UTF_8))
        return (0 until list.length()).map { list.getJSONObject(it) }
    }

    private fun JSONObject.textOrNull(key: String): String? = if (isNull(key)) null else getString(key)
    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

    @Test fun theScheduledJobsAreReadAsTheCasesSay() {
        for (case in cases("schedule_cases.json")) {
            val name = case.getString("name")
            val read = parseSchedules(case.getJSONObject("answer").toString())
            if (case.isNull("list")) { assertNull(name, read); continue }
            assertNotNull(name, read)
            assertEquals(name, case.getBoolean("enabled"), read!!.enabled)
            val wanted = case.getJSONArray("list").objects()
            assertEquals(name, wanted.map { it.getString("id") }, read.items.map { it.id })
            for ((want, item) in wanted.zip(read.items)) {
                assertEquals(name, want.getString("name"), item.name)
                assertEquals(name, want.getString("state"), item.state)
                assertEquals(name, want.getString("sentence"), scheduleStateSentence(item.state))
                assertEquals(name, want.getString("reason"), item.reason)
                assertEquals(name, want.textOrNull("why"), scheduleReasonSentence(item.reason))
                assertEquals(name, want.getBoolean("operator_removes"), mayRemoveSchedule(true, item))
                assertFalse(name, mayRemoveSchedule(false, item))
            }
        }
    }

    @Test fun theStateOfAPrinterIsReadAsTheCasesSay() {
        for (case in cases("bambu_state_cases.json")) {
            val name = case.getString("name")
            val read = parseBambuReading(case.getJSONObject("answer").toString())
            if (case.isNull("reading")) { assertNull(name, read); continue }
            val want = case.getJSONObject("reading")
            assertNotNull(name, read)
            val r = read!!
            assertEquals(name, want.getString("state"), r.state)
            assertEquals(name, want.getString("health"), r.health)
            assertEquals(name, want.getString("evidence"), r.evidence)
            assertEquals(name, want.getBoolean("fresh"), r.fresh)
            assertEquals(name, want.longOrNull("age_s"), r.ageS)
            assertEquals(name, want.getLong("wait_s"), r.waitS)
            assertEquals(name, want.getString("link_error"), r.linkError)
            assertEquals(name, want.textOrNull("sentence"), bambuHealthSentence(r.health, r.linkError))
            assertEquals(name, want.getString("job"), r.jobName)
            assertEquals(name, want.doubleOrNull("progress"), r.progressPct)
            assertEquals(name, want.longOrNull("remaining_s"), r.remainingS)
            assertEquals(name, want.longOrNull("layer"), r.layer)
            assertEquals(name, want.longOrNull("layers"), r.layers)
            val temperatures = want.getJSONArray("temperatures")
            assertEquals(name, (0 until temperatures.length()).map { temperatures.getString(it) }, r.temperatures.map { it.name })
            assertEquals(name, want.doubleOrNull("fan_part"), r.fanPartPct)
            assertEquals(name, want.doubleOrNull("fan_aux"), r.fanAuxPct)
            assertEquals(name, want.getJSONArray("trays").objects().map { "${it.getLong("unit")}/${it.getLong("slot")}/${it.getString("material")}/${it.getBoolean("active")}" }, r.trays.map { "${it.unit}/${it.slot}/${it.material}/${it.active}" })
            assertEquals(name, want.getJSONArray("alerts").objects().map { it.getString("severity") + " " + it.getString("code") }, r.alerts.map { it.severity + " " + it.code })
        }
    }

    @Test fun everyProblemOfAPrinterHasItsSentence() {
        for (link in listOf("lost", "untrusted", "refused", "certificate_changed", "other")) assertNotNull(link, bambuHealthSentence("ok", link))
        assertNotNull(bambuHealthSentence("source_error", ""))
        assertNotNull(bambuHealthSentence("no_report", ""))
        assertNotNull(bambuHealthSentence("ended", ""))
        assertNull(bambuHealthSentence("ok", ""))
    }
}
