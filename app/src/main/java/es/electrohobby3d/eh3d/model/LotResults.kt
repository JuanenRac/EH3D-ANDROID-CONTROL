// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/LotResults.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the results of the production lots of an `.eh3d` file of the project store of the server, read only (the branch `production`,
// `GET /api/v1/apps/{app}/projects/{id}/fabrication/branches/production?file=`, docs/FABRICATION.md of EH3D-SERVER). The phone imports, signs and writes nothing. The codes of the operators and stations are not read.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONObject

/** The applications of the store whose projects the page lists. */
val LOT_APPS = listOf("studio", "pcb", "cad")

/** The most failed serials and issues the page lists of one lot; the counts are always of all of them. */
const val LOT_LIST_MAX = 50

data class StoreProject(val id: String, val name: String)

data class LotIssue(val code: String, val serial: String, val step: String, val action: String, val note: String)

/** One lot. [failed] counts the units whose result is not `pass`, as the server counts them. */
data class LotResult(
    val lot: String, val quantity: Long, val units: Int, val failed: Int, val failedSerials: List<String>, val release: String, val prototype: Boolean, val issueCount: Int, val issues: List<LotIssue>,
)

data class LotResults(val encrypted: Boolean, val lots: List<LotResult>)

private fun JSONObject.text(key: String): String = opt(key) as? String ?: ""

private fun objects(root: JSONObject, key: String): List<JSONObject>? = root.optJSONArray(key)?.let { list -> (0 until list.length()).mapNotNull { list.optJSONObject(it) } }

/** The answer of `GET /apps/{app}/projects`, or null when it is not that answer. */
fun parseStoreProjects(text: String): List<StoreProject>? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    return objects(root, "items")?.filter { it.text("id").isNotEmpty() }?.map { StoreProject(it.text("id"), it.text("name").ifEmpty { it.text("id") }) }
}

/** The names of the `.eh3d` files of the answer of `GET /apps/{app}/projects/{id}/files`, or null when it is not that answer. */
fun parseStoreEh3dFiles(text: String): List<String>? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    return objects(root, "files")?.map { it.text("name") }?.filter { it.lowercase().endsWith(".eh3d") }
}

/** The answer of the branch `production`, or null when it is not that answer. A file without the branch has no lots. */
fun parseLotResults(text: String): LotResults? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    if (root.opt("branch") != "production" || root.opt("encrypted") !is Boolean) return null
    val lots = root.optJSONObject("lots")
    val names = lots?.keys()?.asSequence()?.sorted()?.toList().orEmpty()
    return LotResults(root.getBoolean("encrypted"), names.mapNotNull { name ->
        val view = lots?.optJSONObject(name) ?: return@mapNotNull null
        val record = view.optJSONObject("record") ?: JSONObject()
        val units = objects(view, "units").orEmpty()
        val failed = units.filter { it.text("result") != "pass" }
        val issues = objects(view, "issues").orEmpty()
        LotResult(
            name, (record.opt("quantity") as? Number)?.toLong() ?: 0L, units.size, failed.size, failed.take(LOT_LIST_MAX).map { it.text("serial") }, record.text("release"), record.opt("prototype") == true,
            issues.size, issues.take(LOT_LIST_MAX).map { LotIssue(it.text("code"), it.text("serial"), it.text("step"), it.text("action"), it.text("note")) },
        )
    })
}
