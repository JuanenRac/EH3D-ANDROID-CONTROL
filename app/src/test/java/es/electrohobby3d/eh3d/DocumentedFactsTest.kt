// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/DocumentedFactsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what the documents say about the app, compared with the app: the settings that are counted in the eight README files, the notices with the app closed, the orders
// that the phone does not give, and that a session that ends by itself forgets what was read from its server.
package es.electrohobby3d.eh3d

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DocumentedFactsTest {
    private val readmes = listOf("README.md", "README_spa.md", "README_deu.md", "README_fra.md", "README_ita.md", "README_jpn.md", "README_por.md", "README_zho.md")
    private fun root(name: String) = File("../$name").readText(Charsets.UTF_8)

    @Test fun theReadmesCountTheSettingsOfTheCopyOfTheContract() {
        val contract = JSONObject(File("src/main/assets/settings-contract.json").readText(Charsets.UTF_8))
        val settings = contract.getJSONArray("settings").let { all -> (0 until all.length()).map(all::getJSONObject) }
        val now = settings.count { it.getString("apply") == "now" }
        val byPolicy = settings.count { it.getJSONObject("write").getString("via") == "policy" }
        val any = settings.count { it.getJSONObject("write").optString("mode") == "any" }
        val tighten = settings.count { it.getJSONObject("write").optString("mode") == "tighten_only" }
        val numbers = listOf(settings.size, contract.getJSONArray("groups").length(), now, settings.size - byPolicy, any, tighten)
        for (name in readmes) {
            val lines = root(name).lines().filter { "`settings_write`" in it }
            assertEquals(name, 2, lines.size)
            for (line in lines) for (n in numbers) assertTrue("$name: $n", Regex("(?<!\\d)$n(?!\\d)").containsMatchIn(line))
        }
    }

    @Test fun theReadmeDoesNotDenyTheFasterNoticesThatTheAppHas() {
        val text = root("README.md")
        assertFalse(text.contains("does not exist yet"))
        assertTrue(text.contains("listening while a job runs"))
    }

    @Test fun noDocumentSaysThatThePhoneConfirmsTheStepOfAJobOrCannotMoveByHand() {
        assertFalse(root("eh3d.project.json").contains("confirms the step"))
        assertFalse(root("docs/architecture.json").contains("confirms the step"))
        assertFalse(root("docs/PLATFORM_DIFFERENCES.md").contains("no route for jog"))
    }

    @Test fun aSessionThatEndsByItselfForgetsWhatWasReadFromItsServer() {
        val model = File("src/main/java/es/electrohobby3d/eh3d/Eh3dViewModel.kt").readText(Charsets.UTF_8)
        val quiet = model.lines().single { "fun signOutQuietly()" in it }
        assertTrue(quiet.contains("forgetServerData()"))
    }
}
