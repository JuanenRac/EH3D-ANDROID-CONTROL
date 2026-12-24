// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/TwoStep.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - two-step sign-in of EH3D-SERVER (an authenticator app, or a one-time recovery code): when the sign-in asks for the code, how a typed code is sent and what the
// routes of the account (`/auth/totp`) answer. Plain logic, the same in the iPhone app (Sources/Eh3dCore/TwoStep.swift). A code is never stored: it is used for one request and dropped.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

/** Whether the person has the second step on and how many recovery codes are left. */
data class TwoStepStatus(val enabled: Boolean, val recoveryLeft: Int)

/** A secret that waits for its first code: the text to type in an authenticator app and the `otpauth://` address that opens one. */
data class TwoStepSetup(val secret: String, val uri: String)

/** What the card of two-step sign-in shows. It lives in memory only; [status] null hides the card (a server without the routes, or a login that may not use them). */
data class TwoStepUi(
    val status: TwoStepStatus? = null,
    val setup: TwoStepSetup? = null,
    val recovery: List<String> = emptyList(),
    val message: String? = null,
    val busy: Boolean = false,
)

object TwoStep {
    private val CODE_REFUSALS = setOf("totp_required", "totp_invalid", "totp_used")

    /**
     * Whether the sign-in asks for the code after a refusal. [asking] says the code field was already there: then a limit of attempts or a server out of reach keeps it,
     * and any other refusal (a wrong password) goes back to name and password.
     */
    fun asksCode(asking: Boolean, status: Int, code: String): Boolean =
        code in CODE_REFUSALS || (asking && (code == "throttled" || status == 429 || status == 0 || status >= 500))

    /** The code as it is sent: the digits an authenticator shows in groups ("123 456") lose their spaces; a recovery code goes as typed, without the ends. */
    fun clean(typed: String): String {
        val joined = typed.filterNot { it.isWhitespace() }
        return if (joined.isNotEmpty() && joined.all { it in '0'..'9' }) joined else typed.trim()
    }

    /** The answer of `GET /auth/totp`, or null when it is not that. */
    fun parseStatus(text: String): TwoStepStatus? = runCatching {
        val j = JSONObject(text)
        TwoStepStatus(j.getBoolean("enabled"), j.optInt("recovery_left", 0))
    }.getOrNull()

    /** The answer of `POST /auth/totp/setup`, or null when it is not that. Only an `otpauth://` address is kept: the phone never opens another kind the server might send. */
    fun parseSetup(text: String): TwoStepSetup? = runCatching {
        val j = JSONObject(text)
        val secret = j.getString("secret")
        val uri = j.optString("uri")
        if (secret.isBlank()) null else TwoStepSetup(secret, if (uri.startsWith("otpauth://")) uri else "")
    }.getOrNull()

    /** The recovery codes of `enable` and `recovery-codes`, or null when the answer has none. */
    fun parseRecovery(text: String): List<String>? = runCatching {
        val a = JSONObject(text).getJSONArray("recovery_codes")
        (0 until a.length()).map { a.getString(it) }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
    }.getOrNull()
}
