// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Attachments.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the attachments of an `.eh3d` project, read from the file a person chooses (docs/FORMAT_EH3D.md of EH3D-COMMON): a ZIP with `attachments/index.json` and the bytes under
// `attachments/blobs/<sha256>/00000, 00001...`. The same rules as EH3D-STUDIO: only the parts that are asked for are read, nothing is sent anywhere and nothing is run; text and pictures are
// shown, any other kind can only be saved as a copy, and a content that does not have its SHA-256 is refused. The names of the ZIP are never used as paths of the phone.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/** Why a project, or one of its attachments, cannot be read. */
enum class Eh3dProblem { NOT_PROJECT, UNSUPPORTED, DAMAGED, TOO_LARGE }

class Eh3dException(val problem: Eh3dProblem) : Exception(problem.name)

/** The file of a project, read by pieces: only what is asked for is taken into memory. */
interface ByteSource {
    val size: Long

    /** Exactly [count] bytes from [from], or fewer when the file ends before. */
    fun read(from: Long, count: Int): ByteArray
}

data class ZipEntryInfo(val method: Int, val packed: Long, val size: Long, val offset: Long)

data class Attachment(
    val sha256: String,
    val name: String,
    val size: Long,
    val kind: String,
    /** The address of a file that is not inside, to be written out and never opened by itself. */
    val url: String?,
    val components: List<String>,
    /** A program, a script, an office file with macros, an archive, a page that can run code or a kind nobody knows: saving it asks first. */
    val asks: Boolean,
)

class Eh3dProject(val source: ByteSource, val entries: Map<String, ZipEntryInfo>, val attachments: List<Attachment>)

/** How an attachment is shown: as text, as a picture or not at all. */
enum class AttachmentView { TEXT, IMAGE, NONE }

object Attachments {
    /** The most the app takes: the index, a text or a picture it shows, a copy it saves, one part of an attachment (the suite writes parts of 32 MiB). */
    const val MAX_INDEX = 8L * 1024 * 1024
    const val MAX_TEXT = 1L * 1024 * 1024
    const val MAX_IMAGE = 32L * 1024 * 1024
    const val MAX_SAVE = 256L * 1024 * 1024
    const val MAX_PART = 64L * 1024 * 1024
    const val MOST_ENTRIES = 60000
    private const val MOST_DIRECTORY = 32L * 1024 * 1024
    private const val MOST_SHOWN = 300

    private val KINDS = setOf("pdf", "markdown", "text", "image", "report", "office", "project", "cad", "video", "audio", "archive")
    private val RUNS = Regex("""\.(exe|msi|com|scr|dll|bat|cmd|ps1|vbs|js|jar|sh|py|pl|rb|lnk|reg|hta|html?|xhtml|svgz?|xml|docm|xlsm|pptm|zip|7z|rar|gz|tar|iso|apk|app|dmg|deb|rpm)$""", RegexOption.IGNORE_CASE)
    private val HIDDEN = Regex("""[\u0000-\u001f\u007f-\u009f\u200b-\u200f\u2028-\u202e\u2060-\u2069\ufeff]""")
    private val FORBIDDEN = Regex("""[<>:"/\\|?*]""")
    private val RESERVED = Regex("""^(con|prn|aux|nul|com\d|lpt\d)(\..*)?$""", RegexOption.IGNORE_CASE)
    private val SHA = Regex("^[0-9a-f]{64}$")
    private val SVG = Regex("""\.svgz?$""", RegexOption.IGNORE_CASE)

    private fun damaged(): Nothing = throw Eh3dException(Eh3dProblem.DAMAGED)

    private fun u16(b: ByteArray, at: Int): Int = (b[at].toInt() and 0xff) or ((b[at + 1].toInt() and 0xff) shl 8)
    private fun u32(b: ByteArray, at: Int): Long = u16(b, at).toLong() or (u16(b, at + 2).toLong() shl 16)

    private fun exactly(source: ByteSource, from: Long, count: Int): ByteArray {
        if (from < 0 || from + count > source.size) damaged()
        val out = source.read(from, count)
        if (out.size != count) damaged()
        return out
    }

    /** False for a name that is not a plain relative path: absolute, with a drive, with a backslash or with a `..`. */
    fun plainPath(name: String): Boolean =
        !name.startsWith("/") && !name.contains('\\') && !(name.length > 1 && name[1] == ':') && name.split('/').none { it == ".." }

    /** The entries of the central directory of a ZIP. */
    fun entriesOf(source: ByteSource): Map<String, ZipEntryInfo> {
        val tailStart = maxOf(0L, source.size - 65557)
        val tail = exactly(source, tailStart, (source.size - tailStart).toInt())
        val end = (tail.size - 22 downTo 0).firstOrNull { u32(tail, it) == 0x06054b50L } ?: throw Eh3dException(Eh3dProblem.NOT_PROJECT)
        val count = u16(tail, end + 10)
        val length = u32(tail, end + 12)
        val start = u32(tail, end + 16)
        if (count == 0xffff || start == 0xffffffffL || count > MOST_ENTRIES || length > MOST_DIRECTORY) throw Eh3dException(Eh3dProblem.UNSUPPORTED)
        val dir = exactly(source, start, length.toInt())
        val out = LinkedHashMap<String, ZipEntryInfo>()
        var at = 0
        repeat(count) {
            if (at + 46 > dir.size || u32(dir, at) != 0x02014b50L) damaged()
            val nameLength = u16(dir, at + 28)
            if (at + 46 + nameLength > dir.size) damaged()
            val name = String(dir, at + 46, nameLength, Charsets.UTF_8)
            if (!plainPath(name)) damaged()
            out[name] = ZipEntryInfo(u16(dir, at + 10), u32(dir, at + 20), u32(dir, at + 24), u32(dir, at + 42))
            at += 46 + nameLength + u16(dir, at + 30) + u16(dir, at + 32)
        }
        return out
    }

    /** The content of an entry, never more than it says it has (a file that unpacks to more is refused). */
    fun readEntry(source: ByteSource, entry: ZipEntryInfo, most: Long): ByteArray {
        if (entry.size > most || entry.packed > most + most / 8 + 1024) throw Eh3dException(Eh3dProblem.TOO_LARGE)
        val head = exactly(source, entry.offset, 30)
        if (u32(head, 0) != 0x04034b50L) damaged()
        val from = entry.offset + 30 + u16(head, 26) + u16(head, 28)
        val packed = exactly(source, from, entry.packed.toInt())
        return when (entry.method) {
            0 -> if (entry.packed == entry.size) packed else damaged()
            8 -> inflate(packed, entry.size.toInt())
            else -> throw Eh3dException(Eh3dProblem.UNSUPPORTED)
        }
    }

    private fun inflate(packed: ByteArray, size: Int): ByteArray {
        val inflater = Inflater(true)
        try {
            // a raw stream needs one byte after its end, and one byte of room more than expected shows a content that is longer
            inflater.setInput(packed.copyOf(packed.size + 1))
            val out = ByteArray(size + 1)
            var at = 0
            while (!inflater.finished() && at < out.size) {
                val n = inflater.inflate(out, at, out.size - at)
                if (n == 0 && !inflater.finished()) damaged()
                at += n
            }
            if (!inflater.finished() || at != size) damaged()
            return out.copyOf(size)
        } catch (_: DataFormatException) {
            damaged()
        } finally {
            inflater.end()
        }
    }

    /** A name safe to save under: no folder, no control or text-reordering character, no leading dot or dash. */
    fun safeName(name: String): String {
        val clean = name.replace(HIDDEN, "_").replace(FORBIDDEN, "_")
            .trimStart { it.isWhitespace() || it == '.' || it == '-' }.trimEnd { it.isWhitespace() || it == '.' }.take(150)
        return if (clean.isEmpty() || RESERVED.matches(clean)) "attachment" else clean
    }

    /** A text of the file as it is written out: nothing hidden that could reorder it, and not endless. */
    fun shownText(text: String): String = text.replace(HIDDEN, "_").take(MOST_SHOWN)

    private fun string(o: JSONObject, name: String): String? = o.opt(name) as? String

    private fun components(list: JSONArray?): List<String> {
        if (list == null) return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val c = list.optJSONObject(i) ?: return@mapNotNull null
            val words = listOf("reference", "value", "manufacturer", "part_number").mapNotNull { string(c, it) }.joinToString(" ")
            shownText(words).ifEmpty { null }
        }
    }

    /** The records of `attachments/index.json`; a record without a proper hash is left out, and a hash is listed once. */
    fun readIndex(text: String): List<Attachment> {
        val index = try { JSONObject(text) } catch (_: JSONException) { damaged() } catch (_: StackOverflowError) { damaged() }
        val list = index.opt("attachments") as? JSONArray ?: damaged()
        if ((index.opt("schema") as? Number)?.toDouble() != 1.0) throw Eh3dException(Eh3dProblem.UNSUPPORTED)
        val out = LinkedHashMap<String, Attachment>()
        for (i in 0 until list.length()) {
            val raw = list.optJSONObject(i) ?: continue
            val sha = string(raw, "sha256")?.takeIf { SHA.matches(it) } ?: continue
            val name = safeName(string(raw, "name").orEmpty())
            val kind = string(raw, "kind")?.takeIf { it in KINDS } ?: "other"
            val url = if (string(raw, "storage") == "link") string(raw, "url")?.let(::shownText) else null
            val size = (raw.opt("size") as? Number)?.toLong()?.takeIf { it >= 0 } ?: 0L
            val asks = kind == "other" || kind == "archive" || string(raw, "danger") != null || RUNS.containsMatchIn(name)
            if (sha !in out) out[sha] = Attachment(sha, name, size, kind, url, components(raw.optJSONArray("components")), asks)
        }
        return out.values.toList()
    }

    fun open(source: ByteSource): Eh3dProject {
        val entries = entriesOf(source)
        if ("project.json" !in entries) throw Eh3dException(Eh3dProblem.NOT_PROJECT)
        val index = entries["attachments/index.json"]
        val list = if (index != null) readIndex(String(readEntry(source, index, MAX_INDEX), Charsets.UTF_8)) else emptyList()
        return Eh3dProject(source, entries, list)
    }

    /**
     * Writes the bytes of an attachment that is inside the file to [out], one part at a time, and checks them against its size and its SHA-256.
     * What was written to [out] is good only when this returns: on a refusal the caller throws it away.
     */
    fun copyAttachment(project: Eh3dProject, attachment: Attachment, most: Long, out: OutputStream) {
        val parts = generateSequence(0) { it + 1 }
            .map { project.entries["attachments/blobs/${attachment.sha256}/${it.toString().padStart(5, '0')}"] }
            .takeWhile { it != null }.filterNotNull().toList()
        val size = parts.sumOf { it.size }
        if (parts.isEmpty() || size != attachment.size) damaged()
        if (size > most) throw Eh3dException(Eh3dProblem.TOO_LARGE)
        val digest = MessageDigest.getInstance("SHA-256")
        for (part in parts) {
            val bytes = readEntry(project.source, part, minOf(most, MAX_PART))
            digest.update(bytes)
            out.write(bytes)
        }
        if (digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } != attachment.sha256) damaged()
    }

    /** The bytes of an attachment that is inside the file, for what is shown. */
    fun readAttachment(project: Eh3dProject, attachment: Attachment, most: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        copyAttachment(project, attachment, most, out)
        return out.toByteArray()
    }

    /** The type of a picture that can be shown without running anything, told by its first bytes; null for anything else (SVG among them). */
    fun pictureType(b: ByteArray): String? {
        fun starts(vararg x: Int) = b.size >= x.size && x.indices.all { (b[it].toInt() and 0xff) == x[it] }
        return when {
            starts(0x89, 0x50, 0x4e, 0x47) -> "image/png"
            starts(0xff, 0xd8, 0xff) -> "image/jpeg"
            starts(0x47, 0x49, 0x46, 0x38) -> "image/gif"
            starts(0x42, 0x4d) -> "image/bmp"
            starts(0x52, 0x49, 0x46, 0x46) && b.size >= 12 && String(b, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
            else -> null
        }
    }

    fun viewOf(a: Attachment): AttachmentView = when {
        a.url != null -> AttachmentView.NONE
        a.kind == "image" && !SVG.containsMatchIn(a.name) -> AttachmentView.IMAGE
        a.kind == "text" || a.kind == "markdown" || a.kind == "report" -> AttachmentView.TEXT
        else -> AttachmentView.NONE
    }

    /** A long text cut in pieces of whole lines where it can, so that the screen draws only what is in view. */
    fun textBlocks(text: String, most: Int = 2000): List<String> {
        val out = mutableListOf<String>()
        var from = 0
        while (from < text.length) {
            var end = minOf(from + most, text.length)
            if (end < text.length) {
                val line = text.lastIndexOf('\n', end - 1)
                if (line >= from) end = line + 1 else if (text[end - 1].isHighSurrogate()) end -= 1
            }
            out += text.substring(from, end).removeSuffix("\n")
            from = end
        }
        return out
    }

    /** The size of a file in the units a person reads. */
    fun sizeText(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.ROOT, "%.1f KiB", bytes / 1024.0)
        else -> String.format(java.util.Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024.0))
    }
}
