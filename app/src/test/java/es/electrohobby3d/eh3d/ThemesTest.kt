// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/ThemesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.Palette
import es.electrohobby3d.eh3d.model.ThemeId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow

/** The themes are those of the case file both apps share, and each can be read: the contrast of what is written on what is measured as WCAG does it. */
class ThemesTest {
    @Test fun aVerdictIsWrittenInAnInkThatCanBeReadOnItsFill() {
        for (theme in ThemeId.entries) {
            val p = theme.palette
            for (fill in listOf(p.green, p.orange, p.danger)) {
                val ink = es.electrohobby3d.eh3d.model.readableInk(fill, p.onSignal)
                assertTrue(theme.id, ink == p.onSignal || ink == 0xFF000000L)
            }
        }
        assertEquals(0xFF000000L, es.electrohobby3d.eh3d.model.readableInk(0xFF9BE34AL, 0xFFFFFFFFL))
        assertEquals(0xFFFFFFFFL, es.electrohobby3d.eh3d.model.readableInk(0xFF2E7D32L, 0xFFFFFFFFL))
    }

    private val cases = JSONObject(File("src/test/resources/shared-cases/theme_cases.json").readText(Charsets.UTF_8)).getJSONArray("themes")

    private fun colours(p: Palette): Map<String, Long> = mapOf(
        "background" to p.background,
        "panel" to p.panel,
        "raised" to p.raised,
        "accent" to p.accent,
        "orange" to p.orange,
        "green" to p.green,
        "blue" to p.blue,
        "danger" to p.danger,
        "text" to p.text,
        "dim" to p.dim,
        "grid" to p.grid,
        "board" to p.board,
        "table" to p.table,
        "boardSide" to p.boardSide,
        "shaft" to p.shaft,
        "outline" to p.outline,
        "accentBox" to p.accentBox,
        "orangeBox" to p.orangeBox,
        "dangerBox" to p.dangerBox,
        "onDangerBox" to p.onDangerBox,
        "onPrimary" to p.onPrimary,
        "onAccent" to p.onAccent,
        "onSignal" to p.onSignal,
        "onHeld" to p.onHeld,
        "splashGlow" to p.splashGlow,
        "signInGlow" to p.signInGlow,
    )

    private fun luminance(argb: Long): Double {
        fun part(shift: Int): Double {
            val v = ((argb shr shift) and 0xFF) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    @Test fun theThemesAreThoseOfStudioAndForgeIsTheDefault() {
        assertEquals(listOf("forge", "paper", "neon", "midnight"), ThemeId.entries.map { it.id })
        assertEquals(ThemeId.Forge, ThemeId.pick(null))
        assertEquals(ThemeId.Forge, ThemeId.pick("dark"))
        for (theme in ThemeId.entries) assertEquals(theme, ThemeId.pick(theme.id))
    }

    @Test fun theColoursAreThoseOfTheSharedCases() {
        assertEquals(ThemeId.entries.size, cases.length())
        ThemeId.entries.forEachIndexed { index, theme ->
            val case = cases.getJSONObject(index)
            assertEquals(theme.id, case.getString("id"))
            assertEquals(theme.id, theme.light, case.getBoolean("light"))
            val want = case.getJSONObject("colors")
            val have = colours(theme.palette)
            assertEquals(theme.id, want.length(), have.size)
            for ((name, value) in have) assertEquals("${theme.id} $name", "ff" + want.getString(name), value.toString(16))
        }
    }

    @Test fun whatIsWrittenCanBeRead() {
        val poor = mutableListOf<String>()
        fun need(theme: ThemeId, what: String, ink: Long, ground: Long, least: Double) {
            val got = contrast(ink, ground)
            if (got < least) poor += "${theme.id} $what $got"
        }
        for (theme in ThemeId.entries) {
            val p = theme.palette
            for (ground in listOf(p.background, p.panel, p.raised)) {
                need(theme, "text", p.text, ground, 7.0)
                need(theme, "dim", p.dim, ground, 4.4)
                // the colours of the states, as Studio has them: at least what WCAG asks of large text and of signs
                for (ink in listOf(p.accent, p.orange, p.green, p.blue, p.danger)) need(theme, "state", ink, ground, 3.0)
            }
            for (ground in listOf(p.accentBox, p.orangeBox)) need(theme, "box", p.text, ground, 7.0)
            need(theme, "errorBox", p.onDangerBox, p.dangerBox, 7.0)
            need(theme, "onPrimary", p.onPrimary, p.accent, 4.0)
            need(theme, "onAccent", p.onAccent, p.accent, 4.0)
            need(theme, "onAccent dim", p.onAccent, p.dim, 4.0)
            need(theme, "onHeld", p.onHeld, p.danger, 4.0)
            need(theme, "onSignal danger", p.onSignal, p.danger, 3.0)
            // Forge keeps its white verdict on green and orange as it has always been
            if (theme != ThemeId.Forge) for (ground in listOf(p.green, p.orange)) need(theme, "onSignal", p.onSignal, ground, 4.0)
            for (ink in listOf(p.accent, p.green, p.blue, p.orange)) for (ground in listOf(p.table, p.board)) need(theme, "tool", ink, ground, 3.0)
        }
        assertEquals(emptyList<String>(), poor)
        assertTrue(contrast(0xFF000000, 0xFFFFFFFF) > 20.9)
    }
}
