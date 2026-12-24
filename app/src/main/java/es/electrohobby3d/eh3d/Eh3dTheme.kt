// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/Eh3dTheme.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the look of the app in the chosen theme (Forge, the look of the EH3D programs, unless another is chosen) and the pieces every screen shares.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.electrohobby3d.eh3d.model.ThemeId

/**
 * The colours of the chosen theme; the names are those of Forge, the first one. Each is read from a state, so a change of theme redraws the screens that use it.
 */
object Forge {
    private const val PREFERENCES = "eh3d-control"
    private const val KEY = "theme"

    var theme by mutableStateOf(ThemeId.Forge)
        private set

    /** The theme the person chose, else Forge. */
    fun init(context: Context) { theme = ThemeId.pick(context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEY, null)) }

    /** Chooses a theme and remembers it. */
    fun choose(context: Context, chosen: ThemeId) {
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putString(KEY, chosen.id).apply()
        theme = chosen
    }

    val Background get() = Color(theme.palette.background)
    val Panel get() = Color(theme.palette.panel)
    val PanelRaised get() = Color(theme.palette.raised)
    val Amber get() = Color(theme.palette.accent)
    val Orange get() = Color(theme.palette.orange)
    val Green get() = Color(theme.palette.green)
    val Blue get() = Color(theme.palette.blue)
    val Danger get() = Color(theme.palette.danger)
    val Text get() = Color(theme.palette.text)
    val Dim get() = Color(theme.palette.dim)
    val Grid get() = Color(theme.palette.grid)
    val Board get() = Color(theme.palette.board)
    val Table get() = Color(theme.palette.table)
    val BoardSide get() = Color(theme.palette.boardSide)
    val Shaft get() = Color(theme.palette.shaft)
    val OnAccent get() = Color(theme.palette.onAccent)
    val OnSignal get() = Color(theme.palette.onSignal)
    val OnHeld get() = Color(theme.palette.onHeld)
    val SplashGlow get() = Color(theme.palette.splashGlow)
    val SignInGlow get() = Color(theme.palette.signInGlow)
    /** The colours of the tools, as the programs on the computer paint them. */
    val Tools get() = listOf(Amber, Green, Blue, Orange)
}

/** The name of a theme, the one EH3D-STUDIO gives it, in the language of the app. */
fun themeName(theme: ThemeId): String = when (theme) {
    ThemeId.Forge -> tr("Forge (como BUNGARD-GUI)")
    ThemeId.Paper -> tr("Papel (claro)")
    ThemeId.Neon -> tr("Neón")
    ThemeId.Midnight -> tr("Medianoche")
}

/** The Material colours of a theme. Forge leaves to Material what it always left to it; the others set the surfaces of dialogs and menus too. */
private fun scheme(theme: ThemeId): ColorScheme {
    val p = theme.palette
    val base = if (theme.light) lightColorScheme() else darkColorScheme()
    val colors = base.copy(
        primary = Color(p.accent), onPrimary = Color(p.onPrimary), primaryContainer = Color(p.accentBox), onPrimaryContainer = Color(p.text),
        secondary = Color(p.orange), secondaryContainer = Color(p.orangeBox), onSecondaryContainer = Color(p.text), tertiary = Color(p.green),
        background = Color(p.background), onBackground = Color(p.text), surface = Color(p.panel), onSurface = Color(p.text),
        surfaceVariant = Color(p.raised), onSurfaceVariant = Color(p.dim), outline = Color(p.outline), outlineVariant = Color(p.grid),
        error = Color(p.danger), errorContainer = Color(p.dangerBox), onErrorContainer = Color(p.onDangerBox),
    )
    if (theme == ThemeId.Forge) return colors
    return colors.copy(
        onSecondary = Color(p.onSignal), onTertiary = Color(p.onSignal), onError = Color(p.onSignal), surfaceTint = Color(p.accent),
        surfaceContainerLowest = Color(p.background), surfaceContainerLow = Color(p.panel), surfaceContainer = Color(p.panel),
        surfaceContainerHigh = Color(p.raised), surfaceContainerHighest = Color(p.raised),
        inverseSurface = Color(p.text), inverseOnSurface = Color(p.background), inversePrimary = Color(p.accentBox),
    )
}

private val Type = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun Eh3dTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme(Forge.theme), typography = Type) { Surface(Modifier.background(Forge.Background), color = Forge.Background, content = content) }
}

/** A card with a thin amber edge, the cut corner of the Forge theme approximated by a small radius. */
@Composable
fun Card(modifier: Modifier = Modifier, accent: Color = Forge.Amber, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(6.dp), color = Forge.Panel, border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** The small capital title that heads a card. */
@Composable
fun Title(text: String) = Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Amber, letterSpacing = 1.2.sp)

/** A state shown as a small pill: the colour says whether it is well, waiting or wrong. */
@Composable
fun Pill(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f), border = BorderStroke(1.dp, color.copy(alpha = 0.6f))) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), color = color, style = MaterialTheme.typography.labelSmall)
    }
}

/** A light that breathes slowly while [live] is true: the machine is working and the screen is alive. */
@Composable
fun Light(color: Color, live: Boolean, size: Dp = 10.dp) {
    val transition = rememberInfiniteTransition(label = "light")
    val breath by transition.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "breath")
    Box(Modifier.size(size).alpha(if (live) breath else 1f).background(color, CircleShape))
}

/** The bar of the progress of a job: amber, with the percentage at its end. */
@Composable
fun Progress(percent: Int, color: Color = Forge.Amber) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LinearProgressIndicator(progress = { percent.coerceIn(0, 100) / 100f }, modifier = Modifier.weight(1f).height(8.dp), color = color, trackColor = Forge.Grid, drawStopIndicator = {})
        Text("$percent %", color = Forge.Text, style = MaterialTheme.typography.titleMedium)
    }
}

/** A figure with its name under it: the tiles of the head (turns, temperature...). */
@Composable
fun Tile(value: String, name: String, modifier: Modifier = Modifier, color: Color = Forge.Text) {
    Column(modifier.background(Forge.PanelRaised, RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(value, color = color, style = MaterialTheme.typography.titleLarge)
        Text(name, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun FullWidth(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth()) { content() }

/** The mark of the program: an amber tile with the first letter, as the apps of the other programs have theirs. */
@Composable
fun Eh3dLogo(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier.size(size).clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFD25A), Color(0xFFD98A00))))
            .border(BorderStroke(size * 0.03f, Color(0x66FFB000)), shape),
        contentAlignment = Alignment.Center,
    ) { Text("E", color = Color(0xFF1A1100), fontWeight = FontWeight.Black, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = (size.value * 0.55f).sp) }
}

/** A raised panel with a thin edge and a faint amber wash on its top: the container of the sign-in and of the groups of a screen. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Surface(modifier.clip(shape), shape = shape, color = Forge.PanelRaised, border = BorderStroke(1.dp, Forge.Amber.copy(alpha = 0.35f))) {
        Column(Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Forge.Amber.copy(alpha = 0.05f), Color.Transparent))), content = content)
    }
}
