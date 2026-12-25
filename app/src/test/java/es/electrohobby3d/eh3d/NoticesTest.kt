// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/NoticesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.NoticeList
import es.electrohobby3d.eh3d.model.noticeSentence
import es.electrohobby3d.eh3d.model.parseNotices
import es.electrohobby3d.eh3d.model.readNoticesBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The notices of the server, from the cases that the iPhone app walks too. */
class NoticesTest {
    private val cases = JSONArray(javaClass.classLoader!!.getResource("shared-cases/notice_cases.json")!!.readText(Charsets.UTF_8))

    @Test fun everyCaseIsReadAsItSays() {
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val name = case.getString("name")
            val read = parseNotices(case.getJSONObject("answer").toString())
            if (case.isNull("list")) { assertNull(name, read); continue }
            val expected = case.getJSONArray("list")
            assertEquals(name, expected.length(), read!!.size)
            read.forEachIndexed { at, notice ->
                val want = expected.getJSONObject(at)
                assertEquals(name, want.getLong("id"), notice.id)
                assertEquals(name, want.getString("name"), notice.name)
                assertEquals(name, want.getString("machine"), notice.machine)
                assertEquals(name, want.getString("sentence"), noticeSentence(notice.kind))
                assertEquals(name, want.getBoolean("read"), notice.read)
            }
            val unread = case.getJSONArray("unread")
            assertEquals(name, (0 until unread.length()).map { unread.getLong(it) }, NoticeList(read, loaded = true).unread)
        }
    }

    @Test fun onlyTheNoticesThatWereNamedAreMarked() {
        val read = parseNotices(cases.getJSONObject(0).getJSONObject("answer").toString())!!
        assertEquals(listOf(5L, 4L, 2L), NoticeList(read).markedRead(listOf(7L)).unread)
        val body = JSONObject(readNoticesBody(listOf(7L, 5L)))
        assertEquals("[7,5]", body.getJSONArray("ids").toString())
        assertEquals(false, body.has("all"))
    }
}
