// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/ServerWarningsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the warnings of a job view against the catalog of the server: the table of the app is the file docs/warning-codes.json of EH3D-SERVER, every code has its sentence in the
// eight languages, and the page of a job writes every warning of its view (the twelve codes) with it. The check against the server repository is skipped when it is not next to this one.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.ServerWarnings
import es.electrohobby3d.eh3d.model.WorkWarning
import es.electrohobby3d.eh3d.model.parseView
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class ServerWarningsTest {
    private val asset = File("src/main/assets/warning-codes.json")
    private val server = File("../../EH3D-SERVER/docs/warning-codes.json")

    /** The twelve codes of the catalog of the server. */
    private val codes = listOf(
        "compensate_without_cutter", "cutter_paths_as_sent", "far", "out_of_course", "rack_needs_v2", "rack_no_changer", "rack_unknown_field", "request_version_newer", "scale", "tiny", "too_big",
        "units_supposed",
    )
    private val languages = listOf("en", "es", "it", "de", "fr", "pt", "zh", "ja")

    @Before fun install() { ServerWarnings.install(asset.readText(Charsets.UTF_8)) }

    @Test fun theTableHasTheTwelveCodesEachWithItsSentenceInTheEightLanguages() {
        assertEquals(codes.sorted(), ServerWarnings.codes().sorted())
        for (code in codes) {
            val sentences = languages.map { ServerWarnings.text(code, it) }
            assertTrue("$code has a sentence in every language", sentences.all { !it.isNullOrBlank() })
            assertTrue("$code is not the English sentence in every language", sentences.toSet().size > 5)
        }
    }

    @Test fun theTableIsTheFileOfTheServerWhenItsRepositoryIsNextToThisOne() {
        assumeTrue("EH3D-SERVER is not next to this repository", server.isFile)
        val norm = { f: File -> f.readText(Charsets.UTF_8).replace("\r\n", "\n") }
        assertEquals("run py -3 -I tools/sync_settings_contract.py --write", norm(server), norm(asset))
    }

    @Test fun eachLanguageOfTheAppReadsItsColumnAndPortugueseIsThatOfPortugal() {
        assertEquals("pt-PT", ServerWarnings.catalogLanguage("pt"))
        assertEquals("pt-PT", ServerWarnings.catalogLanguage("pt-BR"))
        assertEquals("en", ServerWarnings.catalogLanguage("sv"))
        assertEquals(ServerWarnings.text("far", "pt"), ServerWarnings.text("far", "pt-br"))
        assertEquals(ServerWarnings.text("far", "en"), ServerWarnings.text("far", "sv"))
    }

    @Test fun aCodeThatTheTableDoesNotHaveHasNoSentence() {
        assertNull(ServerWarnings.text("from_the_future", "en"))
        assertNull(ServerWarnings.line("from_the_future", "en", "x"))
    }

    @Test fun aWarningThatNamesSomethingGivesTheNameAfterTheSentence() {
        assertEquals(ServerWarnings.text("rack_unknown_field", "fr") + " (shelf)", ServerWarnings.line("rack_unknown_field", "fr", "shelf"))
        assertEquals(ServerWarnings.text("rack_unknown_field", "fr"), ServerWarnings.line("rack_unknown_field", "fr"))
    }

    @Test fun aTableThatCannotBeReadLeavesTheOneThatWasThere() {
        ServerWarnings.ensureLoaded { error("no file") }
        assertEquals(12, ServerWarnings.codes().size)
        assertEquals(emptyMap<String, Map<String, String>>(), ServerWarnings.parse("[{\"code\":\"\",\"message\":{}},{\"code\":\"x\"},5]"))
    }

    @Test fun theViewOfAJobKeepsTheTwelveWarningsInTheOrderOfTheServerWithTheNameOfTheField() {
        val list = codes.joinToString(",") { code -> if (code == "rack_unknown_field") """{"code":"$code","values":[],"detail":"shelf"}""" else """{"code":"$code","values":[1.5,2.5],"axis":"X"}""" }
        val view = parseView(JSONObject("""{"kind":"route","warnings":[$list]}"""))
        assertEquals(codes, view.warnings.map { it.code })
        assertEquals("shelf", view.warnings.single { it.code == "rack_unknown_field" }.detail)
        assertEquals("", view.warnings.first().detail)
    }

    @Test fun thePageOfAJobWritesEveryWarningOfItsViewWithoutAnyHole() {
        for (code in codes) {
            val line = warningText(WorkWarning(code, "X", listOf(1.5, 2.5, 3.5, 4.5)))
            assertTrue("$code is written", line.isNotBlank())
            assertTrue("$code leaves no hole: $line", "%s" !in line && "%d" !in line)
            assertTrue("$code is not the generic line: $line", !line.startsWith("Aviso del servidor") && line != code)
        }
    }

    @Test fun theWarningAboutCompensationWithoutACutterIsThatOfTheCatalogInTheLanguageOfTheApp() {
        val line = warningText(WorkWarning("compensate_without_cutter", "", emptyList()))
        assertEquals(ServerWarnings.text("compensate_without_cutter", Tr.language), line)
        assertEquals(ServerWarnings.line("rack_unknown_field", Tr.language, "shelf"), warningText(WorkWarning("rack_unknown_field", "", emptyList(), "shelf")))
    }

    @Test fun aCodeOfANewerServerIsShownWithTheGenericLineAndItsCode() {
        assertTrue("something_new" in warningText(WorkWarning("something_new", "", emptyList())))
    }
}
