// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/update/ServerAppOfferTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAppOfferTest {
    @Test fun anInstallerThatWasClosedOffersTheSameVersionAgain() {
        val app = ServerApp("1.2.3", 7, 10, "a".repeat(64))
        assertEquals(ServerUpdateState.Available(app), afterInstaller(ServerUpdateState.Installing, app))
        assertEquals(ServerUpdateState.Idle, afterInstaller(ServerUpdateState.Installing, null))
        assertEquals(ServerUpdateState.Checking, afterInstaller(ServerUpdateState.Checking, app))
        assertEquals(AppUpdateState.Idle, afterInstaller(AppUpdateState.Installing, null))
    }

    private val hash = "ab".repeat(32)

    private fun answer(offered: Boolean = true, available: Boolean = true, version: String = "0.2.7", code: Long = 27, size: Long = 2_000_000, sha: String = hash) =
        """{"offered":$offered,"available":$available,"version":"$version","version_code":$code,"size":$size,"sha256":"$sha"}"""

    @Test fun aNewerVersionIsOffered() {
        assertEquals(ServerApp("0.2.7", 27, 2_000_000, hash), ServerAppOffer.parse(answer(), 26))
    }

    @Test fun theSameOrALowerVersionCodeIsNeverOffered() {
        assertNull(ServerAppOffer.parse(answer(code = 26), 26))
        assertNull(ServerAppOffer.parse(answer(version = "9.9.9", code = 25), 26))
    }

    @Test fun nothingIsTakenWhileTheServerDoesNotOfferIt() {
        assertNull(ServerAppOffer.parse(answer(offered = false), 26))
        assertNull(ServerAppOffer.parse(answer(available = false), 26))
        assertNull(ServerAppOffer.parse("""{"offered":false,"available":false}""", 26))
    }

    @Test fun anAnswerThatCannotBeCheckedIsRefused() {
        for (bad in listOf(
            answer(sha = "short"), answer(sha = hash.uppercase()), answer(version = "../1"), answer(size = 0), answer(size = ServerAppOffer.MAX_BYTES + 1),
            "", "<html>", "[]", """{"offered":true,"available":true}""",
        )) assertNull(bad, ServerAppOffer.parse(bad, 26))
    }
}
