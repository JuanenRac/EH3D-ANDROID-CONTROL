// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/update/SignerCheck.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - who signed an APK, compared before Android's installer is opened.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import java.security.MessageDigest

/**
 * Android's package installer refuses an update signed by another key than the installed app, but only after the person has gone through the permission screens and the installer
 * itself, with a message that says little. Comparing the certificates first lets the app say it plainly. The sets hold the SHA-256 of every certificate in the signing history of each
 * package, so an app whose key was rotated still matches its older self. What cannot be read is refused here: the app never hands on a package it could not check.
 */
object SignerCheck {
    /** What the comparison says. */
    enum class Verdict { Same, Other, Unknown }

    /** The SHA-256 of a certificate, in lowercase hexadecimal. */
    fun digest(certificate: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(certificate).joinToString("") { "%02x".format(it) }

    /**
     * [Verdict.Same] only when both sides are known, share a certificate and, when the build names the certificate of the releases ([pinned], the SHA-256 in hexadecimal; empty: not named),
     * the package carries it; [Verdict.Unknown] when either side could not be read; [Verdict.Other] otherwise.
     */
    fun verdict(installed: Set<String>, candidate: Set<String>, pinned: String = ""): Verdict = when {
        installed.isEmpty() || candidate.isEmpty() -> Verdict.Unknown
        installed.intersect(candidate).isEmpty() -> Verdict.Other
        pinned.isNotBlank() && pinned.trim().lowercase() !in candidate -> Verdict.Other
        else -> Verdict.Same
    }
}
