// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/NodeVersionsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The versions of the nodes as the phone reads them (a simulated answer: no real node has been read).
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.parseNodeVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NodeVersionsTest {
    @Test fun whatIsNotKnownStaysUnknownAndANewStateIsNeverAGoodOne() {
        val nodes = parseNodeVersions(
            """{"nodes":[{"kind":"feeder","id":"f1","name":"Left","version":"0.1.7","expected":"0.1.8","state":"behind","notice":true},
            {"kind":"drill_head","id":"cnc-1","version":null,"expected":null,"state":"newer_thing"},{"kind":"toaster","id":"x"},{"kind":"head"}],"update":"at_the_node"}""",
        )
        assertEquals(listOf("f1", "cnc-1"), nodes.map { it.id })
        assertEquals("behind", nodes[0].state)
        assertEquals(true, nodes[0].notice)
        assertNull(nodes[1].version)
        assertNull(nodes[1].expected)
        assertEquals("cnc-1", nodes[1].name)
        assertEquals("unknown", nodes[1].state)
    }

    @Test fun anAnswerWithoutTheListIsEmpty() {
        assertEquals(0, parseNodeVersions("{}").size)
    }
}
