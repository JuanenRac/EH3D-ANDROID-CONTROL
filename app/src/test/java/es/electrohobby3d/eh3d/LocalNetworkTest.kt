// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/LocalNetworkTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.LocalNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The permission of the local network of Android 17: declared, and asked only where the system wants it. */
class LocalNetworkTest {
    @Test fun theManifestDeclaresThePermissionWhileTheAppTargetsAndroid17() {
        val target = Regex("""targetSdk\s*=\s*(\d+)""").find(File("build.gradle.kts").readText())!!.groupValues[1].toInt()
        val declared = File("src/main/AndroidManifest.xml").readText().contains("<uses-permission android:name=\"${LocalNetwork.PERMISSION}\"")
        assertTrue("targetSdk $target needs ${LocalNetwork.PERMISSION}", target < LocalNetwork.SINCE_SDK || declared)
        assertEquals("android.permission.ACCESS_LOCAL_NETWORK", LocalNetwork.PERMISSION)
    }

    @Test fun theAddressesAndroidCallsLocalNeedThePermission() {
        for (address in listOf("192.168.1.10", "10.0.0.2", "172.16.0.1", "172.31.255.254", "169.254.3.4", "100.64.0.1", "224.0.0.251", "255.255.255.255", "http://192.168.1.10:18200", "[fe80::1]", "https://[fd00::2]:443"))
            assertTrue(address, LocalNetwork.mayBeLocal(address))
    }

    @Test fun aNameOrNoAddressYetMayBeLocal() {
        for (address in listOf("", "  ", "workshop.local", "cm5", "https://eh3d.example.org:443")) assertTrue(address, LocalNetwork.mayBeLocal(address))
    }

    @Test fun aPublicAddressAndThePhoneItselfDoNot() {
        for (address in listOf("8.8.8.8", "172.32.0.1", "100.128.0.1", "192.169.0.1", "https://203.0.113.7", "127.0.0.1", "localhost:18200", "[::1]")) assertFalse(address, LocalNetwork.mayBeLocal(address))
    }

    @Test fun itIsMissingOnlyFromAndroid17WithoutThePermission() {
        assertTrue(LocalNetwork.missing(37, false, "192.168.1.10"))
        assertTrue(LocalNetwork.missing(38, false, ""))
        assertFalse(LocalNetwork.missing(36, false, "192.168.1.10"))
        assertFalse(LocalNetwork.missing(37, true, "192.168.1.10"))
        assertFalse(LocalNetwork.missing(37, false, "8.8.8.8"))
    }
}
