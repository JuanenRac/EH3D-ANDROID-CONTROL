// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/ReleaseCertPinTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The build carries the SHA-256 of the certificate the releases are signed with, a public fingerprint, so that an update signed with another one is refused. */
class ReleaseCertPinTest {
    @Test fun theBuildPinsTheCertificateOfThePublishedRelease() {
        val pin = BuildConfig.RELEASE_CERT_SHA256
        assertEquals(64, pin.length)
        assertTrue(pin.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals("ae989e9f93c6f5e62d5e9e27685fa926a1bfaf41d50c4205478ba53754e63b01", pin)
    }
}
