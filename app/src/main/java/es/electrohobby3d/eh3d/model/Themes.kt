// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/Themes.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the four themes of EH3D-STUDIO (Forge, Paper, Neon, Midnight) as plain ARGB numbers, so that a test without a phone can hold them and measure their contrast.
// Forge is the look the app has always had. The other three take their colours from the variables of the themes of Studio (src/styles.css); what Studio has no variable for is derived from them.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

/** The colours of one theme. `onAccent` is written on a fill of the accent, `onSignal` on a fill of danger, green or orange, `onHeld` on a held button while it acts. */
data class Palette(
    val background: Long,
    val panel: Long,
    val raised: Long,
    val accent: Long,
    val orange: Long,
    val green: Long,
    val blue: Long,
    val danger: Long,
    val text: Long,
    val dim: Long,
    val grid: Long,
    val board: Long,
    val table: Long,
    val boardSide: Long,
    val shaft: Long,
    val outline: Long,
    val accentBox: Long,
    val orangeBox: Long,
    val dangerBox: Long,
    val onDangerBox: Long,
    val onPrimary: Long,
    val onAccent: Long,
    val onSignal: Long,
    val onHeld: Long,
    val splashGlow: Long,
    val signInGlow: Long,
)

/**
 * The ink for a word written large on a fill of danger, green or orange: the one of the theme, or black where that one cannot be read
 * (a contrast under 4 as WCAG measures it). Colours are ARGB numbers.
 */
fun readableInk(fill: Long, onSignal: Long): Long {
    fun light(argb: Long): Double {
        fun part(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }
    val a = light(fill)
    val b = light(onSignal)
    return if ((maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05) >= 4.0) onSignal else 0xFF000000
}

/** A theme: the id that is saved, whether its surfaces are light, and its colours. */
enum class ThemeId(val id: String, val light: Boolean, val palette: Palette) {
    Forge("forge", false, Palette(
            background = 0xFF0F0D0B, panel = 0xFF171310, raised = 0xFF221C17, accent = 0xFFFFB000, orange = 0xFFFF5A1F,
            green = 0xFF9BE34A, blue = 0xFF4CC9F0, danger = 0xFFFF5470, text = 0xFFF4ECE0, dim = 0xFF9C8D7A,
            grid = 0xFF2B241D, board = 0xFF1D2B1F, table = 0xFF14110E, boardSide = 0xFF0E1710, shaft = 0xFF8F8372,
            outline = 0xFF4A3A1E, accentBox = 0xFF3A2A08, orangeBox = 0xFF3A1D0F, dangerBox = 0xFF3A1319, onDangerBox = 0xFFFFD9DD,
            onPrimary = 0xFF1A1100, onAccent = 0xFF000000, onSignal = 0xFFFFFFFF, onHeld = 0xFF000000, splashGlow = 0xFF3A2A08,
            signInGlow = 0xFF2A1E08,
    )),
    Paper("paper", true, Palette(
            background = 0xFFF4EFE4, panel = 0xFFFFFDF7, raised = 0xFFF0E9D8, accent = 0xFFB36B00, orange = 0xFFC25E00,
            green = 0xFF2E7D32, blue = 0xFF01579B, danger = 0xFFC62828, text = 0xFF2A2418, dim = 0xFF75694F,
            grid = 0xFFCDBF9F, board = 0xFFDDDEC7, table = 0xFFF0E9D8, boardSide = 0xFFB6C9A6, shaft = 0xFF75694F,
            outline = 0xFFCDBF9F, accentBox = 0xFFF1E3CB, orangeBox = 0xFFF4E0CB, dangerBox = 0xFFF5D7D2, onDangerBox = 0xFF2A2418,
            onPrimary = 0xFFFFFFFF, onAccent = 0xFFFFFFFF, onSignal = 0xFFFFFFFF, onHeld = 0xFFFFFFFF, splashGlow = 0xFFEEE2CD,
            signInGlow = 0xFFEFE6D4,
    )),
    Neon("neon", false, Palette(
            background = 0xFF07060D, panel = 0xFF0E0C1A, raised = 0xFF181330, accent = 0xFF00E5FF, orange = 0xFFFFD600,
            green = 0xFF39FFB6, blue = 0xFF4D8DFF, danger = 0xFFFF3D71, text = 0xFFF0ECFF, dim = 0xFF9A93C8,
            grid = 0xFF5A2CFF, board = 0xFF1B2B3D, table = 0xFF181330, boardSide = 0xFF225A58, shaft = 0xFF9A93C8,
            outline = 0xFF5A2CFF, accentBox = 0xFF0B3343, orangeBox = 0xFF393015, dangerBox = 0xFF39152A, onDangerBox = 0xFFF0ECFF,
            onPrimary = 0xFF001014, onAccent = 0xFF001014, onSignal = 0xFF07060D, onHeld = 0xFF07060D, splashGlow = 0xFF062E39,
            signInGlow = 0xFF06212A,
    )),
    Midnight("midnight", false, Palette(
            background = 0xFF050912, panel = 0xFF0A1020, raised = 0xFF111B36, accent = 0xFF8DA2FF, orange = 0xFFFFD168,
            green = 0xFF7CF0A4, blue = 0xFF4CC9F0, danger = 0xFFFF7B8E, text = 0xFFE8ECFF, dim = 0xFF8E9AD8,
            grid = 0xFF26357F, board = 0xFF1C3041, table = 0xFF111B36, boardSide = 0xFF315B57, shaft = 0xFF8E9AD8,
            outline = 0xFF26357F, accentBox = 0xFF222A48, orangeBox = 0xFF36332D, dangerBox = 0xFF362334, onDangerBox = 0xFFE8ECFF,
            onPrimary = 0xFF050A26, onAccent = 0xFF050A26, onSignal = 0xFF050912, onHeld = 0xFF050912, splashGlow = 0xFF1D253D,
            signInGlow = 0xFF151B2E,
    ));

    companion object {
        /** The saved theme, else Forge. */
        fun pick(saved: String?): ThemeId = entries.firstOrNull { it.id == saved } ?: Forge
    }
}
