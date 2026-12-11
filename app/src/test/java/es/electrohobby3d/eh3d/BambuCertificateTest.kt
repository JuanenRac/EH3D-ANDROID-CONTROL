// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/test/java/es/electrohobby3d/eh3d/BambuCertificateTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.BambuCertificate
import es.electrohobby3d.eh3d.model.ServerErrors
import es.electrohobby3d.eh3d.model.parseWorkMachines
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The certificate of a Bambu printer that the server remembers: when the button to forget it is offered, what is sent and what the person is told. Nothing here has talked to a printer. */
class BambuCertificateTest {
    private fun machine(detail: String): String = "{\"machines\":[{\"id\":\"a1\",\"plugin\":\"bambu\",\"detail\":$detail}]}"

    @Test fun theButtonIsOfferedOnlyWhenTheServerSaysItKeepsACertificate() {
        assertTrue(parseWorkMachines(machine("{\"access\":{\"certificate_remembered\":true}}")).single().certificateRemembered)
        for (detail in listOf("{}", "{\"access\":{}}", "{\"access\":{\"certificate_remembered\":false}}", "{\"access\":{\"certificate_remembered\":\"true\"}}", "{\"access\":\"yes\"}")) {
            assertFalse(detail, parseWorkMachines(machine(detail)).single().certificateRemembered)
        }
        assertFalse(BambuCertificate.remembered(null))
    }

    @Test fun theOrderIsConfirmedAndNothingElseIsSent() {
        val body = JSONObject(BambuCertificate.forgetBody())
        assertEquals(setOf("confirm"), body.keys().asSequence().toSet())
        assertEquals(true, body.getBoolean("confirm"))
    }

    @Test fun onlyAnAnswerThatKeptNoneIsToldAsNothingToForget() {
        assertTrue(BambuCertificate.wasForgotten("{\"forgotten\":true}"))
        assertFalse(BambuCertificate.wasForgotten("{\"forgotten\":false}"))
        assertTrue(BambuCertificate.wasForgotten("{}"))
        assertTrue(BambuCertificate.wasForgotten("not json"))
    }

    @Test fun aChangedCertificateHasItsSentenceInTheEightLanguagesAndSaysWhoCanFixIt() {
        ServerErrors.install(File("src/main/assets/server-errors.json").readText(Charsets.UTF_8))
        for (language in ServerErrors.LANGUAGES) {
            val text = ServerErrors.text("bambu_certificate_changed", language)
            assertTrue(language, !text.isNullOrBlank())
        }
        assertTrue(ServerErrors.text("bambu_certificate_changed", "en")!!.contains("administrator"))
        assertTrue(ServerErrors.text("bambu_certificate_changed", "pt")!!.contains("impressora"))
    }

    @Test fun theSentencesOfTheButtonAreInEveryTable() {
        val phrases = listOf(
            "Olvidar el certificado", "El certificado se ha olvidado.", "El servidor no tenía ningún certificado que olvidar.", "OLVIDAR", "No olvidar",
            "El servidor recuerda el certificado de esta impresora. Solo un administrador puede hacer que lo olvide.",
            "¿Olvidar el certificado de esta impresora? Se confiará en el siguiente que muestre.",
        )
        for (code in listOf("en", "it", "de", "fr", "pt", "zh", "ja")) {
            val table = JSONObject(File("src/main/assets/i18n/$code.json").readText(Charsets.UTF_8))
            for (phrase in phrases) assertTrue("$code: $phrase", table.optString(phrase).isNotBlank())
        }
    }
}
