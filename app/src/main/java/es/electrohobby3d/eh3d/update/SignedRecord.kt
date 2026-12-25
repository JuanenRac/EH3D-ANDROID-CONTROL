// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/update/SignedRecord.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the signed record of a release (`eh3d-release.json` with `eh3d-release.json.sig`), the same one the updaters of the server and of the computer check.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import org.json.JSONObject

/** What the signed record says of the APK of a release. */
data class SignedApk(val size: Long, val sha256: String, val versionCode: Long?)

object SignedRecord {
    const val RECORD_NAME = "eh3d-release.json"
    const val SIGNATURE_NAME = "eh3d-release.json.sig"
    const val MAX_RECORD_BYTES = 64 * 1024
    const val MAX_SIGNATURE_BYTES = 8 * 1024
    private const val REPOSITORY = "JuanenRac/EH3D-ANDROID-CONTROL"
    private val SHA256_HEX = Regex("^[0-9a-f]{64}$")

    sealed interface Result {
        data class Good(val apk: SignedApk) : Result
        data object BadSignature : Result
        /** The signature is good, but the record is of another program or version, or does not say what is needed. One key signs every program, so this has to be read. */
        data object NotThisRelease : Result
    }

    fun read(record: ByteArray, signature: ByteArray, version: String, trustedKey: String = SshSignature.RELEASE_KEY): Result {
        if (!SshSignature.verify(record, String(signature, Charsets.US_ASCII), trustedKey)) return Result.BadSignature
        return parse(String(record, Charsets.UTF_8), version)?.let { Result.Good(it) } ?: Result.NotThisRelease
    }

    /** What a record says of the APK of [version], or null when it is not the record of that release. Only for a record whose signature was checked. */
    fun parse(text: String, version: String): SignedApk? = runCatching {
        val record = JSONObject(text)
        if (record.optStr("format") != SshSignature.NAMESPACE || record.opt("format_version") != 1) return null
        if (record.optStr("repository") != REPOSITORY || record.optStr("version") != version) return null
        val files = record.getJSONArray("files")
        val named = (0 until files.length()).map { files.getJSONObject(it) }.filter { it.optStr("name") == ReleaseMetadataParser.REQUIRED_ASSET_NAME }
        val file = named.singleOrNull() ?: return null
        val size = file.optLong("size", 0)
        val sha256 = file.optStr("sha256")
        if (size <= 0 || !SHA256_HEX.matches(sha256)) return null
        val code = if (record.has("version_code")) record.getLong("version_code") else null
        SignedApk(size, sha256, code)
    }.getOrNull()
}
