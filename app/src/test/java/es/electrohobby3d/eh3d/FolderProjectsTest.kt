// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/FolderProjectsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the project files of the folder of the server as the phone reads them, read only: the cases shared with the iPhone app (folder_projects_cases.json: simulated answers and hostile
// ones), the limits, the words of the card and a socket of this computer for the two requests. Nothing here has talked to a real server.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import com.sun.net.httpserver.HttpServer
import es.electrohobby3d.eh3d.model.ConnectionSettings
import es.electrohobby3d.eh3d.model.FOLDER_BRANCH_CODES
import es.electrohobby3d.eh3d.model.FOLDER_MAX_BRANCHES
import es.electrohobby3d.eh3d.model.FOLDER_MAX_PROJECTS
import es.electrohobby3d.eh3d.model.FolderBranch
import es.electrohobby3d.eh3d.model.FolderListing
import es.electrohobby3d.eh3d.model.FolderView
import es.electrohobby3d.eh3d.model.ServerErrors
import es.electrohobby3d.eh3d.model.parseFolderBranches
import es.electrohobby3d.eh3d.model.parseFolderProjects
import es.electrohobby3d.eh3d.model.folderViewAfterFailure
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class FolderProjectsTest {
    @After fun backToSpanish() { Tr.useTable("es", emptyMap()) }

    private val cases = JSONObject((javaClass.classLoader!!.getResource("shared-cases/folder_projects_cases.json") ?: error("folder_projects_cases.json is missing")).readText())

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.strings(name: String) = getJSONArray(name).let { a -> (0 until a.length()).map { a.getString(it) } }

    /** What a case sends: its `raw` text, or its `input` written as JSON. */
    private fun sent(case: JSONObject): String = if (case.has("raw")) case.getString("raw") else case.get("input").toString()

    private fun assertBranches(name: String, want: JSONArray, got: List<FolderBranch>) {
        assertEquals(name, want.length(), got.size)
        for ((i, b) in want.objects().withIndex()) {
            assertEquals(name, b.getString("id"), got[i].id)
            assertEquals(name, b.getString("app"), got[i].app)
            assertEquals(name, b.getString("format"), got[i].format)
            assertEquals(name, b.getString("app_version"), got[i].appVersion)
            assertEquals(name, if (b.isNull("files")) null else b.getLong("files"), got[i].files)
            assertEquals(name, b.getString("hash"), got[i].hash)
            assertEquals(name, b.strings("codes"), got[i].codes)
        }
    }

    @Test fun theListsSharedWithTheIphoneAreReadTheSameWay() {
        val list = cases.getJSONArray("list").objects()
        assertTrue(list.size >= 10)
        for (case in list) {
            val name = case.getString("name")
            val read = parseFolderProjects(sent(case))
            if (case.isNull("expect")) { assertNull(name, read); continue }
            val want = case.getJSONObject("expect")
            assertNotNull(name, read)
            read!!
            assertEquals(name, want.getBoolean("truncated"), read.truncated)
            val rows = want.getJSONArray("projects").objects()
            assertEquals(name, rows.size, read.projects.size)
            for ((i, row) in rows.withIndex()) {
                val got = read.projects[i]
                assertEquals(name, row.getString("file"), got.file)
                assertEquals(name, row.getString("name"), got.name)
                assertEquals(name, row.getString("id"), got.id)
                assertEquals(name, row.strings("warnings"), got.warnings)
                assertEquals(name, if (row.isNull("error_code")) null else row.getString("error_code"), got.errorCode)
                assertEquals(name, row.getString("error_message"), got.errorMessage)
                assertBranches(name, row.getJSONArray("branches"), got.branches)
            }
        }
    }

    @Test fun theBranchesSharedWithTheIphoneAreReadTheSameWay() {
        val list = cases.getJSONArray("branches").objects()
        assertTrue(list.size >= 4)
        for (case in list) {
            val name = case.getString("name")
            val read = parseFolderBranches(sent(case))
            if (case.isNull("expect")) { assertNull(name, read); continue }
            val want = case.getJSONObject("expect")
            assertNotNull(name, read)
            read!!
            assertEquals(name, want.getString("id"), read.id)
            assertEquals(name, want.getString("name"), read.name)
            assertEquals(name, want.strings("warnings"), read.warnings)
            assertBranches(name, want.getJSONArray("branches"), read.branches)
        }
    }

    @Test fun theViewAfterAFailureIsTheSameAsOnTheIphone() {
        for (case in cases.getJSONArray("view_after_failure").objects()) {
            val want = if (case.getString("view") == "off") FolderView.Off else FolderView.Failed
            assertEquals(case.getString("code"), want, folderViewAfterFailure(case.getString("code")))
        }
    }

    @Test fun aListLongerThanTheServerAllowsIsCutAndAnEmptyFolderIsAnEmptyList() {
        val many = (0 until FOLDER_MAX_PROJECTS + 100).joinToString(",") { """{"file":"f$it.eh3d"}""" }
        assertEquals(FOLDER_MAX_PROJECTS, parseFolderProjects("""{"schema":"eh3d.project-list/1","truncated":false,"projects":[$many]}""")!!.projects.size)
        val branches = (0 until FOLDER_MAX_BRANCHES + 50).joinToString(",") { """{"id":"b$it"}""" }
        assertEquals(FOLDER_MAX_BRANCHES, parseFolderProjects("""{"schema":"eh3d.project-list/1","truncated":false,"projects":[{"file":"a.eh3d","branches":[$branches]}]}""")!!.projects[0].branches.size)
        assertEquals(0, parseFolderProjects("""{"schema":"eh3d.project-list/1","truncated":false,"projects":[]}""")!!.projects.size)
    }

    @Test fun theListingStartsIdleAndEmpty() {
        assertEquals(FolderView.Idle, FolderListing.IDLE.view)
        assertEquals(emptyList<Any>(), FolderListing.IDLE.projects)
        assertEquals(emptyMap<String, List<FolderBranch>>(), FolderListing.IDLE.fresh)
    }

    // ---- the words of the card

    @Test fun everyNoteOfABranchHasItsWordAndANoteThatIsNotKnownIsShownAsItIs() {
        for (code in FOLDER_BRANCH_CODES) assertTrue(code, folderCodeWord(code) != code)
        assertEquals("from_the_future", folderCodeWord("from_the_future"))
        assertEquals("Firmada", folderCodeWord("signed"))
        assertEquals("Cifrada (sin abrir)", folderCodeWord("encrypted"))
    }

    @Test fun aBranchLineSaysTheProgramTheCountAndTheNotes() {
        val line = folderBranchLine(FolderBranch("pcb", "pcb", "f", "0.3.0", 4, "h", listOf("signed", "from_the_future")))
        assertEquals("Rama pcb · programa pcb 0.3.0 · 4 ficheros · Firmada, from_the_future", line)
        assertEquals("Rama x · programa - · - ficheros", folderBranchLine(FolderBranch("x", "-", "", "", null, "", emptyList())))
        assertEquals("Rama x · programa cad · 2 ficheros", folderBranchLine(FolderBranch("x", "cad", "", "", 2, "", emptyList())))
    }

    // ---- the requests, against a socket of this computer

    private fun server(status: Int, body: String, calls: MutableList<String>): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            calls.add("${exchange.requestMethod} ${exchange.requestURI.rawPath} ${exchange.requestHeaders.getFirst("Authorization")}")
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server
    }

    private fun <T> ask(status: Int, body: String, calls: MutableList<String> = CopyOnWriteArrayList(), call: suspend (Eh3dApi) -> T): T {
        val server = server(status, body, calls)
        try {
            val api = Eh3dApi("http://127.0.0.1:${server.address.port}", "t_abc", ConnectionSettings(retries = 0))
            api.autoRefresh = false
            return runBlocking { call(api) }
        } finally { server.stop(0) }
    }

    @Test fun theListAndTheBranchesAreAskedWithOneGetEachAndNothingElseIsSent() {
        val calls = CopyOnWriteArrayList<String>()
        val list = ask(200, """{"schema":"eh3d.project-list/1","truncated":false,"projects":[{"file":"a.eh3d","name":"A","id":"a b"}]}""", calls) { it.folderProjects() }
        assertEquals("a b", list.projects[0].id)
        val branches = ask(200, """{"schema":"eh3d.project-list/1","id":"a b","name":"A","branches":[{"id":"pcb"}]}""", calls) { it.folderBranches("a b") }
        assertEquals("pcb", branches.branches[0].id)
        assertEquals(listOf("GET /api/v1/folder-projects Bearer t_abc", "GET /api/v1/folder-projects/a%20b/branches Bearer t_abc"), calls.toList())
    }

    @Test fun aRefusalAnOlderServerOrAnotherServiceIsAnErrorWithItsCode() {
        for ((status, body, code) in listOf(
            Triple(409, """{"error":"project_folder_off","detail":""}""", "project_folder_off"), Triple(500, """{"error":"project_folder_unreadable","detail":""}""", "project_folder_unreadable"),
            Triple(403, """{"error":"forbidden_scope"}""", "forbidden_scope"), Triple(404, """{"error":"unknown_project","detail":"no"}""", "unknown_project"),
            Triple(404, "not found", "http_404"), Triple(429, """{"error":"queue_full"}""", "queue_full"),
            Triple(200, "<html>router</html>", "bad_json"), Triple(200, "[]", "bad_json"), Triple(200, """{"schema":"eh3d.printers.status/1"}""", "bad_json"),
        )) {
            for (call in listOf<suspend (Eh3dApi) -> Any>({ it.folderProjects() }, { it.folderBranches("a") })) {
                val error = assertThrows(ApiException::class.java) { ask(status, body, call = call) }
                assertEquals(body, status, error.status)
                assertEquals(body, code, error.code)
            }
        }
    }

    @Test fun theTwoRefusalsOfTheFolderHaveTheirSentenceInEveryLanguage() {
        val table = ServerErrors.parse(java.io.File("src/main/assets/server-errors.json").readText(Charsets.UTF_8))
        for (code in listOf("project_folder_off", "project_folder_unreadable")) {
            val texts = table[code]
            assertNotNull(code, texts)
            assertEquals(code, 8, texts!!.size)
            assertTrue(code, texts.all { it.isNotBlank() })
        }
    }
}
