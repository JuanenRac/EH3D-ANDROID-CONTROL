// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/SpindleLoosenTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the switch of the spindle: the choice that would loosen the limit is the one that is shown to read.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.guardLoosens
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpindleLoosenTest {
    @Test fun `going from reject to warn loosens the limit and the rest does not`() {
        assertTrue(guardLoosens("reject", "warn"))
        assertFalse(guardLoosens("warn", "reject"))
        assertFalse(guardLoosens("warn", "warn"))
        assertFalse(guardLoosens("reject", "reject"))
    }
}
