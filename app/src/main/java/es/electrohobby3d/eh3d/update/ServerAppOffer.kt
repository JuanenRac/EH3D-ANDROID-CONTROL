// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/update/ServerAppOffer.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the version of the app that the person's own EH3D-SERVER offers (GET /api/v1/app/android).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import org.json.JSONObject

/** A version of the app the server has, newer than the installed one. */
data class ServerApp(val version: String, val versionCode: Long, val size: Long, val sha256: String)

/**
 * What the app makes of the answer of the server, free of Android and of the network so that it is tested on the computer. It only gives an offer that can be checked
 * afterwards and that is newer: a lower or equal version code is never offered, so the app is never taken back.
 */
object ServerAppOffer {
    /** The largest APK that is taken from the server: the app is a few megabytes. */
    const val MAX_BYTES = 200L * 1024 * 1024
    private val SHA256_HEX = Regex("^[0-9a-f]{64}$")
    private val VERSION = Regex("^[0-9]+(\\.[0-9]+){0,3}$")

    /** The offer of an answer, or null when there is nothing to take: not offered, nothing there, not newer, or something that does not hold together. */
    fun parse(text: String, installedCode: Long): ServerApp? {
        val answer = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (!answer.optBoolean("offered") || !answer.optBoolean("available")) return null
        val version = answer.optStr("version")
        val code = answer.optLong("version_code", 0)
        val size = answer.optLong("size", 0)
        val sha256 = answer.optStr("sha256")
        if (!VERSION.matches(version) || !SHA256_HEX.matches(sha256) || size <= 0 || size > MAX_BYTES) return null
        if (code <= installedCode) return null
        return ServerApp(version, code, size, sha256)
    }
}
