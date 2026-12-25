// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/update/SignedRecordTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The record and the signature of `release-record` are the ones published with the release 0.3.2, both public. The second signature was made for this test with a key that was
 * thrown away, over a message of one line and with SHA-256.
 */
class SignedRecordTest {
    private fun bytes(name: String) = javaClass.classLoader!!.getResource("release-record/$name")!!.readBytes()
    private val record = bytes(SignedRecord.RECORD_NAME)
    private val signature = bytes(SignedRecord.SIGNATURE_NAME)
    private val sha = "e618ff4f3c94336864a6e164eb86e2cd230eb00f7b1c935c36d7abaedd0d2b35"

    private val otherKey = "AAAAC3NzaC1lZDI1NTE5AAAAIIBQ9rENpRyG+TDECrCtL+TCo4ZP+MewWYonapaG5gG/"
    private val otherMessage = "a test message of the unit tests\n".toByteArray()
    private val otherSignature = """
        -----BEGIN SSH SIGNATURE-----
        U1NIU0lHAAAAAQAAADMAAAALc3NoLWVkMjU1MTkAAAAggFD2sQ2lHIb5MMQKsK0v5MKjhk
        /4x7BZiidqlobmAb8AAAAMZWgzZC1yZWxlYXNlAAAAAAAAAAZzaGEyNTYAAABTAAAAC3Nz
        aC1lZDI1NTE5AAAAQNzqxNHp58UdDWwJPIDuEWq+1SN7stqsXtoHjSIOBkTpDhf9QU33b+
        tjRRv7g4tvBdgjIdvIP9kUDaK9WCkpeAo=
        -----END SSH SIGNATURE-----
    """.trimIndent()

    @Test fun thePublishedRecordIsAccepted() {
        val result = SignedRecord.read(record, signature, "0.3.2")
        assertEquals(SignedRecord.Result.Good(SignedApk(2568798, sha, 32)), result)
    }

    @Test fun aChangedRecordOrSignatureIsRefused() {
        val changed = record.copyOf().also { it[it.size - 3] = (it[it.size - 3].toInt() xor 1).toByte() }
        assertEquals(SignedRecord.Result.BadSignature, SignedRecord.read(changed, signature, "0.3.2"))
        val text = String(signature, Charsets.US_ASCII)
        val lines = text.trim().lines()
        val last = lines[lines.size - 2]
        val swapped = if (last[10] == 'A') 'B' else 'A'
        val broken = text.replace(last, last.substring(0, 10) + swapped + last.substring(11))
        assertFalse(SshSignature.verify(record, broken))
        for (bad in listOf("", "not a signature", lines.first(), lines.first() + "\n" + lines.last(), lines.dropLast(2).joinToString("\n") + "\n" + lines.last(), "$text more")) {
            assertFalse(bad, SshSignature.verify(record, bad))
        }
    }

    @Test fun onlyTheKeyOfTheReleasesAndItsNamespaceCount() {
        assertTrue(SshSignature.verify(otherMessage, otherSignature, otherKey))
        assertFalse(SshSignature.verify(otherMessage, otherSignature))
        assertFalse(SshSignature.verify(otherMessage, otherSignature, otherKey, namespace = "git"))
        assertFalse(SshSignature.verify(otherMessage + 0, otherSignature, otherKey))
        assertFalse(SshSignature.verify(record, String(signature, Charsets.US_ASCII), otherKey))
    }

    @Test fun aGoodSignatureOfAnotherVersionIsRefused() {
        assertEquals(SignedRecord.Result.NotThisRelease, SignedRecord.read(record, signature, "0.3.3"))
    }

    @Test fun aRecordThatDoesNotSayWhatIsNeededIsRefused() {
        val good = String(record, Charsets.UTF_8)
        assertEquals(SignedApk(2568798, sha, 32), SignedRecord.parse(good, "0.3.2"))
        assertNull(SignedRecord.parse(good.replace("EH3D-ANDROID-CONTROL\",", "EH3D-SERVER\","), "0.3.2"))
        assertNull(SignedRecord.parse(good.replace("\"format_version\": 1", "\"format_version\": 2"), "0.3.2"))
        assertNull(SignedRecord.parse(good.replace("\"eh3d-release\"", "\"other\""), "0.3.2"))
        assertNull(SignedRecord.parse(good.replace("release.apk", "debug.apk"), "0.3.2"))
        assertNull(SignedRecord.parse(good.replace(sha, "abc"), "0.3.2"))
        assertNull(SignedRecord.parse(good.replace("\"size\": 2568798", "\"size\": 0"), "0.3.2"))
        assertNull(SignedRecord.parse("{}", "0.3.2"))
        assertNull(SignedRecord.parse("not json", "0.3.2"))
    }
}
