// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/LocalNetwork.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the permission of the local network. From Android 17 (API 37) an app that targets it cannot talk to a device of the Wi-Fi or the cable without it, and the server of the
// workshop is one. The rules are here, with no Android in them, so that they are tested; `LocalNetworkScreens.kt` asks the system.
package es.electrohobby3d.eh3d.model

object LocalNetwork {
    /** The name of the permission, as the manifest declares it; older systems do not know it. */
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    const val SINCE_SDK = 37

    private val IPV4 = Regex("""^(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}$""")
    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

    /** The host of what was typed or saved: without the scheme, the path and the port; the brackets of an IPv6 address are taken off. */
    fun hostOf(address: String): String {
        val rest = address.trim().replaceFirst(SCHEME, "").substringBefore('/')
        if (rest.startsWith("[")) return rest.removePrefix("[").substringBefore(']')
        return if (rest.count { it == ':' } > 1) rest else rest.substringBefore(':')
    }

    /**
     * Whether an address may be on the local network. An IPv4 address is when it is in one of the ranges Android names (private, link-local, carrier-grade NAT, multicast and broadcast);
     * the phone itself (127.x) is not. A name can lead anywhere, so it may be; so may no address yet (the search on the network and the first address typed).
     */
    fun mayBeLocal(address: String): Boolean {
        val host = hostOf(address).lowercase()
        if (host.isEmpty()) return true
        if (host == "localhost" || host == "::1") return false
        if (!IPV4.matches(host)) return true
        val (a, b) = host.split('.').map { it.toInt() }
        return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168) || (a == 169 && b == 254) || (a == 100 && b in 64..127) || a in 224..239 || host == "255.255.255.255"
    }

    /** True when the system asks for the permission, it has not been given and the address may need it. */
    fun missing(sdk: Int, granted: Boolean, address: String): Boolean = sdk >= SINCE_SDK && !granted && mayBeLocal(address)
}
