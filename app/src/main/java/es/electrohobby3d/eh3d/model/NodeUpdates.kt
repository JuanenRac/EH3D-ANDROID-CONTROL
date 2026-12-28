// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/NodeUpdates.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the update of the firmware of the drilling nodes (`/api/v1/node-updates`, docs/NODE_UPDATE.md of EH3D-SERVER): an administrator reads the nodes,
// has an image checked and confirms it with the password (and the code) typed again. The phone registers and revokes no node. The key of a node is in no answer the phone reads.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject
import java.util.Base64

/** A node registered on the server for updates. [kind] is `bungard` or `aux`. */
data class UpdateNode(
    val id: String, val name: String, val kind: String, val board: String, val machine: String,
    /** `https` when the server reaches the node over HTTPS: then its certificate has to be [confirmed] before anything is asked of it. A server without HTTPS says neither. */
    val https: Boolean = false, val confirmed: String = "", val changed: String = "",
) {
    val needsCertificate get() = https && confirmed.isEmpty()
}

/** The list of the server. The page shows it only while [enabled] is true (the switch `node_update_enabled`, off by default). */
data class NodeUpdateList(val enabled: Boolean, val nodes: List<UpdateNode>)

/** What the node itself says when the server asks it: the version it runs, and whether it takes updates from the server. */
data class UpdateNodeInfo(val version: String, val takesUpdates: Boolean)

/** The answer of `GET /node-updates`, or null when it is not that answer. A node without an id is left out. */
fun parseNodeUpdates(text: String): NodeUpdateList? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    if (root.opt("enabled") !is Boolean) return null
    val list = root.optJSONArray("nodes") ?: return null
    val nodes = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { n ->
        val id = n.opt("id") as? String
        if (id.isNullOrEmpty()) null else UpdateNode(
            id, (n.opt("name") as? String).orEmpty().ifEmpty { id }, (n.opt("kind") as? String).orEmpty(), (n.opt("board") as? String).orEmpty(), (n.opt("machine") as? String).orEmpty(),
            n.opt("scheme") == "https", (n.opt("certificate_sha256") as? String).orEmpty(), (n.opt("certificate_changed") as? String).orEmpty(),
        )
    }
    return NodeUpdateList(root.getBoolean("enabled"), nodes)
}

/** The answer of `GET /node-updates/{id}/info`, or null when it has no version. A node that does not say it takes updates does not. */
fun parseUpdateNodeInfo(text: String): UpdateNodeInfo? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    val version = root.opt("version") as? String
    if (version.isNullOrEmpty()) return null
    return UpdateNodeInfo(version, root.opt("enabled") == true)
}

/** The largest image the server takes, and the largest `.sig` file (docs/NODE_UPDATE.md). */
const val MAX_FIRMWARE_BYTES = 8 * 1024 * 1024
const val MAX_SIGNATURE_BYTES = 2048

/** The image the server checked for one node and keeps for ten minutes; nothing is written on the node yet. */
data class CheckedImage(val node: String, val sha256: String, val version: String, val fromVersion: String, val board: String, val bytes: Long)

private val SHA256 = Regex("[0-9a-f]{64}")

/** The answer of `POST /node-updates/{id}/image`, or null when it is not that answer: without the hash and both versions there is nothing to confirm. */
fun parseCheckedImage(text: String): CheckedImage? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    fun word(key: String) = (root.opt(key) as? String).orEmpty()
    val checked = CheckedImage(word("node"), word("sha256"), word("version"), word("from_version"), word("board"), root.optLong("bytes", 0))
    return checked.takeIf { it.node.isNotEmpty() && SHA256.matches(it.sha256) && it.version.isNotEmpty() && it.fromVersion.isNotEmpty() }
}

/** Whether the answer of `POST /node-updates/{id}/send` says the node took the image and is restarting. */
fun parseRestarting(text: String): Boolean {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return false
    return root.opt("ok") == true && root.opt("state") == "restarting"
}

/** The fingerprint a node shows now (`GET /node-updates/{id}/certificate`), or null when the answer has no whole SHA-256. */
fun parseShownCertificate(text: String): String? {
    val shown = runCatching { JSONObject(text) }.getOrNull()?.opt("shown_sha256") as? String
    return shown?.takeIf { SHA256.matches(it) }
}

/** The body of the check of an image. */
fun imageBody(image: ByteArray, signature: String): String =
    JSONObject().put("image", Base64.getEncoder().encodeToString(image)).put("signature", signature).toString()

/** The body of the confirmation of that very image, with the password of the login typed again and the code of the second step when there is one. */
fun sendBody(sha256: String, identity: Identity): String {
    val json = JSONObject().put("sha256", sha256).put("confirm", true).put("account_password", identity.password)
    TwoStep.clean(identity.code).takeIf { it.isNotEmpty() }?.let { json.put("code", it) }
    return json.toString()
}

/** The body that trusts the certificate the person compared, with the password (and the code) typed again. */
fun certificateBody(sha256: String, identity: Identity): String = sendBody(sha256, identity)

/** The refusals about who asks: the image stays checked on the server, so the person can type again. */
private val IDENTITY_REFUSALS = setOf("account_password_required", "account_code_required", "wrong_password", "totp_invalid", "totp_used", "throttled")

fun keepsCheckedImage(code: String): Boolean = code in IDENTITY_REFUSALS

/** Whether nothing is known of what became of a confirmation: it went out and no clear answer came back, so the node may be updating. */
fun updateMayBeRunning(status: Int, neverSent: Boolean): Boolean = !neverSent && (status == 0 || status in 200..299)
