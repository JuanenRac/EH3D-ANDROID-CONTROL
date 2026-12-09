// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/AttachmentsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.Attachment
import es.electrohobby3d.eh3d.model.AttachmentView
import es.electrohobby3d.eh3d.model.Attachments
import es.electrohobby3d.eh3d.model.ByteSource
import es.electrohobby3d.eh3d.model.Eh3dException
import es.electrohobby3d.eh3d.model.Eh3dProblem
import es.electrohobby3d.eh3d.model.ZipEntryInfo
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The attachments of an `.eh3d` project: the cases that both phone apps walk (`attachment_cases.json`, with small projects written by another ZIP writer) and the limits of what is taken into memory.
 */
class AttachmentsTest {
    private val cases = JSONObject((javaClass.classLoader!!.getResource("shared-cases/attachment_cases.json") ?: error("shared-cases/attachment_cases.json is missing")).readText())
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

    private class Bytes(private val data: ByteArray) : ByteSource {
        override val size = data.size.toLong()
        override fun read(from: Long, count: Int): ByteArray = data.copyOfRange(from.toInt(), minOf(from.toInt() + count, data.size))
    }

    private fun refused(problem: Eh3dProblem, name: String = "", block: () -> Unit) {
        try {
            block()
            fail("$name: expected $problem")
        } catch (error: Eh3dException) {
            assertEquals(name, problem, error.problem)
        }
    }

    private fun hex(text: String) = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> for ((name, data) in files) { z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() } }
        return out.toByteArray()
    }

    @Test fun everySharedContainerIsReadOrRefusedAsItSays() {
        val list = cases.getJSONArray("containers").objects()
        assertTrue(list.size >= 12)
        for (c in list) {
            val name = c.getString("name")
            val source = Bytes(Base64.getDecoder().decode(c.getString("b64")))
            if (!c.isNull("problem")) {
                val expected = mapOf("not_zip" to Eh3dProblem.NOT_PROJECT, "unsupported" to Eh3dProblem.UNSUPPORTED, "damaged" to Eh3dProblem.DAMAGED)
                refused(expected.getValue(c.getString("problem")), name) { Attachments.open(source) }
                continue
            }
            val project = Attachments.open(source)
            assertEquals(name, c.getInt("count"), project.attachments.size)
            when (c.optString("read")) {
                "ok" -> assertEquals(name, c.getString("text"), String(Attachments.readAttachment(project, project.attachments[0], Attachments.MAX_TEXT), Charsets.UTF_8))
                "damaged" -> refused(Eh3dProblem.DAMAGED, name) { Attachments.readAttachment(project, project.attachments[0], Attachments.MAX_TEXT) }
            }
        }
    }

    @Test fun everySharedRecordIsListedAsItSays() {
        val list = cases.getJSONArray("records").objects()
        assertTrue(list.size >= 12)
        for (c in list) {
            val index = JSONObject().put("schema", 1).put("attachments", JSONArray().put(c.getJSONObject("record")))
            val a = Attachments.readIndex(index.toString()).single()
            val e = c.getJSONObject("expect")
            val name = c.getJSONObject("record").getString("name")
            assertEquals(name, e.getString("name"), a.name)
            assertEquals(name, e.getString("kind"), a.kind)
            assertEquals(name, e.getBoolean("asks"), a.asks)
            assertEquals(name, e.getString("view"), a.viewName())
            assertEquals(name, if (e.has("url")) e.getString("url") else null, a.url)
        }
    }

    private fun Attachment.viewName() = when (Attachments.viewOf(this)) { AttachmentView.TEXT -> "text"; AttachmentView.IMAGE -> "image"; AttachmentView.NONE -> "none" }

    @Test fun everySharedNameIsMadeSafe() {
        val list = cases.getJSONArray("names")
        for (i in 0 until list.length()) {
            val pair = list.getJSONArray(i)
            assertEquals(pair.getString(0), pair.getString(1), Attachments.safeName(pair.getString(0)))
        }
    }

    @Test fun everySharedPictureIsToldByItsFirstBytes() {
        val list = cases.getJSONArray("pictures")
        for (i in 0 until list.length()) {
            val pair = list.getJSONArray(i)
            val expected = if (pair.isNull(1)) null else pair.getString(1)
            assertEquals(pair.getString(0), expected, Attachments.pictureType(hex(pair.getString(0))))
        }
    }

    @Test fun anIndexKeepsOnlyProperRecordsAndListsAHashOnce() {
        val sha = "a".repeat(64)
        val records = """[1, {"sha256":"not a hash"}, {"sha256":"$sha","name":"one.txt","size":-4,"kind":"text","components":[{"reference":"U3","manufacturer":"ACME","part_number":"X1"}, {}, 5]}, {"sha256":"$sha","name":"two.txt"}]"""
        val a = Attachments.readIndex("""{"schema":1,"attachments":$records}""").single()
        assertEquals("one.txt", a.name)
        assertEquals(0L, a.size)
        assertEquals(listOf("U3 ACME X1"), a.components)
        refused(Eh3dProblem.DAMAGED) { Attachments.readIndex("not json") }
        refused(Eh3dProblem.UNSUPPORTED) { Attachments.readIndex("""{"attachments":[]}""") }
    }

    @Test fun whatIsWrittenOutHasNothingHiddenAndIsNotEndless() {
        assertEquals("a_b", Attachments.shownText("a\u202eb"))
        assertEquals(300, Attachments.shownText("y".repeat(900)).length)
    }

    @Test fun aSizeThatLiesAndAContentOverTheLimitAreRefused() {
        val source = Bytes(zip("project.json" to "{}".toByteArray(), "big" to ByteArray(5000)))
        val big = Attachments.entriesOf(source).getValue("big")
        assertEquals(5000, Attachments.readEntry(source, big, 5000).size)
        refused(Eh3dProblem.TOO_LARGE) { Attachments.readEntry(source, big, 4999) }
        refused(Eh3dProblem.DAMAGED, "longer than it says") { Attachments.readEntry(source, ZipEntryInfo(big.method, big.packed, 10, big.offset), 5000) }
        refused(Eh3dProblem.DAMAGED, "shorter than it says") { Attachments.readEntry(source, ZipEntryInfo(big.method, big.packed, 6000, big.offset), 9000) }
        refused(Eh3dProblem.DAMAGED, "past the end") { Attachments.readEntry(source, ZipEntryInfo(big.method, big.packed, big.size, source.size), 5000) }
        refused(Eh3dProblem.UNSUPPORTED, "unknown method") { Attachments.readEntry(source, ZipEntryInfo(12, big.packed, big.size, big.offset), 5000) }
        refused(Eh3dProblem.TOO_LARGE, "packed far over the limit") { Attachments.readEntry(source, ZipEntryInfo(8, 1_000_000, 10, big.offset), 5000) }
    }

    @Test fun aZipWithTooManyEntriesOrOfTheLargeFormIsNotRead() {
        fun end(count: Int, length: Long, start: Long): ByteArray {
            val b = ByteArray(22)
            fun put(at: Int, value: Long, n: Int) { for (i in 0 until n) b[at + i] = (value shr (8 * i)).toByte() }
            put(0, 0x06054b50, 4); put(10, count.toLong(), 2); put(12, length, 4); put(16, start, 4)
            return b
        }
        refused(Eh3dProblem.UNSUPPORTED) { Attachments.entriesOf(Bytes(end(60001, 0, 0))) }
        refused(Eh3dProblem.UNSUPPORTED) { Attachments.entriesOf(Bytes(end(0xffff, 0, 0))) }
        refused(Eh3dProblem.UNSUPPORTED) { Attachments.entriesOf(Bytes(end(1, 0, 0xffffffffL))) }
        refused(Eh3dProblem.DAMAGED) { Attachments.entriesOf(Bytes(end(1, 46, 100))) }
        refused(Eh3dProblem.DAMAGED) { Attachments.entriesOf(Bytes(end(1, 0, 0))) }
    }

    @Test fun anAttachmentOverTheLimitIsNotCopied() {
        val sha = "b".repeat(64)
        val source = Bytes(zip("project.json" to "{}".toByteArray(), "attachments/index.json" to """{"schema":1,"attachments":[{"sha256":"$sha","name":"a.bin","size":100}]}""".toByteArray(), "attachments/blobs/$sha/00000" to ByteArray(100)))
        val project = Attachments.open(source)
        val out = ByteArrayOutputStream()
        refused(Eh3dProblem.TOO_LARGE) { Attachments.copyAttachment(project, project.attachments[0], 99, out) }
        assertEquals(0, out.size())
        assertNull(project.attachments[0].url)
    }

    @Test fun aLongTextIsCutAtTheEndOfALine() {
        assertEquals(emptyList<String>(), Attachments.textBlocks(""))
        assertEquals(listOf("aaa", "bbb", "cc"), Attachments.textBlocks("aaa\nbbb\ncc", 5))
        assertEquals(listOf("abcde", "fg"), Attachments.textBlocks("abcdefg", 5))
        assertEquals(listOf("ab", "\uD83D\uDE00c"), Attachments.textBlocks("ab\uD83D\uDE00c", 3))
    }

    @Test fun theSizeIsSaidInTheUnitsAPersonReads() {
        assertEquals("12 B", Attachments.sizeText(12))
        assertEquals("1.5 KiB", Attachments.sizeText(1536))
        assertEquals("2.0 MiB", Attachments.sizeText(2L * 1024 * 1024))
    }
}
