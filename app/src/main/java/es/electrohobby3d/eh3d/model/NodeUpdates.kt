// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/NodeUpdates.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the state of the update of the firmware of the drilling nodes, read only (`GET /api/v1/node-updates` and `.../{id}/info`, docs/NODE_UPDATE.md of EH3D-SERVER).
// The phone registers, sends and revokes nothing: there is no order for it here. The key of a node is in no answer the phone reads.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

/** A node registered on the server for updates. [kind] is `bungard` or `aux`. */
data class UpdateNode(val id: String, val name: String, val kind: String, val board: String, val machine: String)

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
