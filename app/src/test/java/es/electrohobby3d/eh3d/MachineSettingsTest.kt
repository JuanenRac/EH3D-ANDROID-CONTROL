// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/MachineSettingsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the settings of the machines in the copy of the contract: each one with its words in the eight languages, its range and which way is stricter.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.CONTRACT_LANGS
import es.electrohobby3d.eh3d.model.parseContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MachineSettingsTest {
    private val copy = listOf("src/main/assets/settings-contract.json", "app/src/main/assets/settings-contract.json").map(::File).first { it.isFile }.readText()
    private val machines = parseContract(copy)!!.machines

    @Test fun `the copy has the settings of the machines in eight languages`() {
        assertTrue(machines.any { it.plugin == "laser" })
        for (plugin in machines) for (s in plugin.settings) for (lang in CONTRACT_LANGS) {
            assertTrue("${plugin.plugin}.${s.key} $lang", !plugin.title[lang].isNullOrBlank() && !s.label[lang].isNullOrBlank() && !s.help[lang].isNullOrBlank())
        }
    }

    @Test fun `a limit says its range and which way is stricter`() {
        val laser = machines.first { it.plugin == "laser" }.settings
        val power = laser.first { it.key == "power_limit_pct" }
        assertEquals("1 – 100 %", power.range)
        assertEquals("lower", power.stricter)
        assertEquals("true", laser.first { it.key == "require_enclosure_closed" }.stricter)
        assertEquals("reject | clamp", laser.first { it.key == "over_limit" }.range)
    }

    @Test fun `the fields of the Bungard machines are listed and a strict word is kept`() {
        val bungard = machines.first { it.plugin == "bungard" }.settings
        assertEquals("reject", bungard.first { it.key == "spindle_guard" }.stricter)
        assertEquals("false", bungard.first { it.key == "allow_dollar" }.stricter)
        assertTrue(bungard.first { it.key == "connection" }.secret)
    }

    @Test fun `a contract without the section has no machines`() {
        val bare = """{"schema":"eh3d.settings.contract/1","groups":[],"settings":[]}"""
        assertEquals(0, parseContract(bare)!!.machines.size)
    }
}
