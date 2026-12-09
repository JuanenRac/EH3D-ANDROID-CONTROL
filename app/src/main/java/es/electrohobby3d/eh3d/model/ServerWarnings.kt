// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/ServerWarnings.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the sentence of every warning of a job view in the eight languages of the suite (English, Spanish, Italian, German, French, European Portuguese, Chinese, Japanese).
// The table is assets/warning-codes.json, the file docs/warning-codes.json of EH3D-SERVER copied as it is by tools/sync_settings_contract.py (a list of {code, message: {language: sentence}}, the
// languages named as the server names them: en, es, de, fr, it, ja, zh, pt-PT). A language of the app that is not one of the eight shows the English sentence; a code that a newer server has and this
// table does not is not hidden: the caller shows the code. The same table and the same rules as the iPhone app (ServerWarnings.swift).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray

object ServerWarnings {
    /** The languages of the app, in the order of the picker, and the name each has in the catalog of the server. */
    val LANGUAGES = mapOf("en" to "en", "es" to "es", "it" to "it", "de" to "de", "fr" to "fr", "pt" to "pt-PT", "zh" to "zh", "ja" to "ja")

    @Volatile private var table: Map<String, Map<String, String>> = emptyMap()

    /** True once a table has been installed. */
    val loaded: Boolean get() = table.isNotEmpty()

    /** The table of the JSON text `[{"code": ..., "message": {language: sentence}}]`; an entry with no code or no message is left out. */
    fun parse(json: String): Map<String, Map<String, String>> {
        val list = JSONArray(json)
        val out = LinkedHashMap<String, Map<String, String>>()
        for (i in 0 until list.length()) {
            val entry = list.optJSONObject(i) ?: continue
            val code = entry.optString("code")
            val message = entry.optJSONObject("message") ?: continue
            if (code.isEmpty()) continue
            out[code] = message.keys().asSequence().associateWith { message.optString(it) }
        }
        return out
    }

    /** Puts a table in place (the tests do it without a context). */
    fun install(json: String) { table = parse(json) }

    /** Loads the table once with [read]; a table that cannot be read leaves the app with the texts it already has. */
    fun ensureLoaded(read: () -> String) {
        if (loaded) return
        try { install(read()) } catch (_: Exception) { }
    }

    /** The codes of the table. */
    fun codes(): Set<String> = table.keys

    /** The name of a language of the app in the catalog: the language, its main language for a variant (`pt-br` is `pt`), else English. */
    fun catalogLanguage(language: String): String = LANGUAGES[language.lowercase().substringBefore('-')] ?: "en"

    /** The sentence of a code in the language of the app (English when that language has none), or null when the table does not have the code. */
    fun text(code: String, language: String): String? {
        val row = table[code] ?: return null
        return row[catalogLanguage(language)]?.takeIf { it.isNotBlank() } ?: row["en"]?.takeIf { it.isNotBlank() }
    }

    /** The sentence of a code followed by the name it gives in [detail] (the field a rack has that the server does not know), or null when the table does not have the code. */
    fun line(code: String, language: String, detail: String = ""): String? =
        text(code, language)?.let { if (detail.isBlank()) it else "$it ($detail)" }
}
