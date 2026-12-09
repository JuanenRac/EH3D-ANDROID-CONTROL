// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/update/SignerCheckTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d.update

import es.electrohobby3d.eh3d.update.SignerCheck.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class SignerCheckTest {
    @Test fun aCertificateHasAStableSha256InLowercaseHexadecimal() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", SignerCheck.digest("abc".toByteArray()))
        assertEquals(64, SignerCheck.digest(ByteArray(0)).length)
    }

    @Test fun anotherKeyIsRefused() {
        assertEquals(Verdict.Other, SignerCheck.verdict(setOf("aa"), setOf("bb")))
        assertEquals(Verdict.Other, SignerCheck.verdict(setOf("aa", "cc"), setOf("bb")))
    }

    @Test fun theSameKeyOrARotatedLineageIsAccepted() {
        assertEquals(Verdict.Same, SignerCheck.verdict(setOf("aa"), setOf("aa")))
        assertEquals(Verdict.Same, SignerCheck.verdict(setOf("aa"), setOf("aa", "bb")))   // the new package was rotated from the key installed
        assertEquals(Verdict.Same, SignerCheck.verdict(setOf("aa", "bb"), setOf("bb")))   // the installed one was rotated to the key of the package
    }

    @Test fun whatCannotBeReadIsRefusedToo() {
        assertEquals(Verdict.Unknown, SignerCheck.verdict(emptySet(), setOf("bb")))
        assertEquals(Verdict.Unknown, SignerCheck.verdict(setOf("aa"), emptySet()))
        assertEquals(Verdict.Unknown, SignerCheck.verdict(emptySet(), emptySet()))
    }

    @Test fun theCertificateOfTheReleasesNamedByTheBuildMustBeThere() {
        assertEquals(Verdict.Same, SignerCheck.verdict(setOf("aa"), setOf("aa"), pinned = "AA"))
        assertEquals(Verdict.Other, SignerCheck.verdict(setOf("aa"), setOf("aa"), pinned = "cc"))
        assertEquals(Verdict.Same, SignerCheck.verdict(setOf("aa"), setOf("aa"), pinned = " "))
    }
}
