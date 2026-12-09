// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/PrinterOriginTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the one list of the printers: a printer of the list and a machine of the server with the same id stay two. Simulated answers only.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.parsePrinters
import org.junit.Assert.assertEquals
import org.junit.Test

class PrinterOriginTest {
    @Test fun aListedPrinterAndAMachineWithTheSameIdStayTwo() {
        val list = parsePrinters("""{"schema":"eh3d.printers.status/1","printers":[
            {"id":"p1","origin":"list"},{"id":"p1","origin":"machine","machine":"p1"},{"id":"old"},{"id":"p1","origin":"machine"}]}""")!!
        assertEquals(listOf("list:p1", "machine:p1", "list:old"), list.map { it.key })
    }
}
