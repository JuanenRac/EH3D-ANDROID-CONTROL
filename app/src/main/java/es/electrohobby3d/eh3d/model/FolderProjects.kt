// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/FolderProjects.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the project files (.eh3d) that EH3D-SERVER lists from its own folder (GET /folder-projects and GET /folder-projects/{id}/branches, contract `eh3d.project-list/1`), read only: the
// phone asks with GET and writes nothing. The server gives no path of the disk and no content of a file; a file it could not read comes as a row with its error code, so one bad file never fails the list.
// The notes of a branch come as codes that the phone says in its own language; a code it does not know is shown as it is. The answer is read field by field, cut to its limits, and an answer that is not the
// contract (or whose `schema` is another) is refused. The iPhone app has the same rules (Sources/Eh3dCore/FolderProjects.swift) and both walk the same file of cases (folder_projects_cases.json). Simulator
// only: nothing here has talked to a real server.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

const val FOLDER_LIST_SCHEMA = "eh3d.project-list/1"

/** The notes of a branch that the server says as codes. */
val FOLDER_BRANCH_CODES = listOf("unknown", "sealed", "encrypted", "signed", "out_of_date")

/** The most projects, branches, notes and warnings that are read (the server lists at most 500 files), and the longest texts kept (in characters). */
const val FOLDER_MAX_PROJECTS = 500
const val FOLDER_MAX_BRANCHES = 200
const val FOLDER_MAX_NOTES = 20
const val FOLDER_MAX_WARNINGS = 50
private const val MAX_FILE = 255
private const val MAX_NAME = 200
private const val MAX_WORD = 80
private const val MAX_HASH = 128
private const val MAX_CODE = 60
private const val MAX_ERROR_CODE = 40
private const val MAX_MESSAGE = 300
const val FOLDER_NO_CODE = "EH3D-PKG-000"

data class FolderBranch(val id: String, val app: String, val format: String, val appVersion: String, val files: Long?, val hash: String, val codes: List<String>)

/** A file of the folder: [errorCode] is not null for a file the server could not read (then it has no branches). */
data class FolderProject(
    val file: String, val name: String, val id: String, val branches: List<FolderBranch>, val warnings: List<String>, val errorCode: String?, val errorMessage: String,
)

data class FolderProjects(val projects: List<FolderProject>, val truncated: Boolean)

data class FolderBranches(val id: String, val name: String, val branches: List<FolderBranch>, val warnings: List<String>)

/** What the page shows of the folder: nothing yet (it is read when the person asks), the list, that the server has no folder, or that it could not be read. */
enum class FolderView { Idle, Listed, Off, Failed }

/** [message] is the sentence of the refusal when the view is [FolderView.Off] or [FolderView.Failed]; [fresh] holds the branches that were read again, by the identifier of the project. */
data class FolderListing(
    val view: FolderView, val projects: List<FolderProject> = emptyList(), val truncated: Boolean = false, val message: String = "", val fresh: Map<String, List<FolderBranch>> = emptyMap(),
) {
    companion object { val IDLE = FolderListing(FolderView.Idle) }
}

/** What the page shows after the list could not be read: the plain fact that the server has no folder (409 `project_folder_off`), or a failure. */
fun folderViewAfterFailure(code: String): FolderView = if (code == "project_folder_off") FolderView.Off else FolderView.Failed

private fun JSONObject.word(name: String, max: Int): String = (opt(name) as? String)?.let { cleanAccessText(it, max) }.orEmpty()

private fun parseObject(text: String): JSONObject? = try { JSONObject(text) } catch (_: JSONException) { null }

private fun wordList(list: JSONArray?, count: Int, max: Int): List<String> =
    if (list == null) emptyList() else (0 until minOf(list.length(), count)).mapNotNull { n -> (list.opt(n) as? String)?.let { cleanAccessText(it, max) }?.takeIf { it.isNotEmpty() } }

private fun parseBranches(list: JSONArray?): List<FolderBranch> {
    if (list == null) return emptyList()
    val out = ArrayList<FolderBranch>()
    for (i in 0 until minOf(list.length(), FOLDER_MAX_BRANCHES)) {
        val b = list.optJSONObject(i) ?: continue
        val id = b.word("id", MAX_NAME)
        if (id.isEmpty()) continue
        val files = (b.opt("files") as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0 }?.let { Math.floor(it).toLong() }
        out.add(FolderBranch(id, b.word("app", MAX_WORD), b.word("format", MAX_WORD), b.word("app_version", MAX_WORD), files, b.word("hash", MAX_HASH), wordList(b.optJSONArray("codes"), FOLDER_MAX_NOTES, MAX_CODE)))
    }
    return out
}

/** The list of an answer; null when the answer is not the contract (another schema, or no list of projects). A row without a file name is left out. */
fun parseFolderProjects(text: String): FolderProjects? {
    val root = parseObject(text) ?: return null
    if (root.opt("schema") != FOLDER_LIST_SCHEMA) return null
    val list = root.optJSONArray("projects") ?: return null
    val out = ArrayList<FolderProject>()
    for (i in 0 until minOf(list.length(), FOLDER_MAX_PROJECTS)) {
        val p = list.optJSONObject(i) ?: continue
        val file = p.word("file", MAX_FILE)
        if (file.isEmpty()) continue
        val error = p.optJSONObject("error")
        out.add(
            FolderProject(
                file = file, name = p.word("name", MAX_NAME), id = p.word("id", MAX_NAME), branches = parseBranches(p.optJSONArray("branches")),
                warnings = wordList(p.optJSONArray("warnings"), FOLDER_MAX_WARNINGS, MAX_CODE),
                errorCode = error?.word("code", MAX_ERROR_CODE)?.ifEmpty { FOLDER_NO_CODE }, errorMessage = error?.word("message", MAX_MESSAGE).orEmpty(),
            ),
        )
    }
    return FolderProjects(out, root.opt("truncated") == true)
}

/** The branches of one project of an answer; null when the answer is not the contract. */
fun parseFolderBranches(text: String): FolderBranches? {
    val root = parseObject(text) ?: return null
    if (root.opt("schema") != FOLDER_LIST_SCHEMA) return null
    val list = root.optJSONArray("branches") ?: return null
    return FolderBranches(root.word("id", MAX_NAME), root.word("name", MAX_NAME), parseBranches(list), wordList(root.optJSONArray("warnings"), FOLDER_MAX_WARNINGS, MAX_CODE))
}
