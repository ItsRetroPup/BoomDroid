package io.github.itsretropup.boomdroid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.itsretropup.boomdroid.R
import io.github.itsretropup.boomdroid.settings.AccentChoice

// Colours in one place, so every screen looks consistent and a re-theme is one edit.
val BoomOrange = Color(0xFFFF6A1A)
private val BoomBackground = Color(0xFF14110F)
private val BoomSurface = Color(0xFF241F1B)
private val FireYellow = Color(0xFFFFE680)

// --- Fonts -----------------------------------------------------------------------------------
// Font files live in res/font/. Android turns each file name into an id (R.font.new_rocker),
// and a FontFamily groups the files of one font, one per weight (regular, bold...), so
// `fontWeight = FontWeight.Bold` picks the bold file. Both fonts are free under the SIL Open
// Font License; the licence texts ship in the app (assets/licenses/).

/** New Rocker: a heavy, flared "metal" font, our stand-in for the Doom logo's lettering. Logo and headings only. */
val DoomFont = FontFamily(Font(R.font.new_rocker))

/** Barlow: clean and easy to read at a glance. Everything else. */
val BodyFont = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

/**
 * Material's text styles, each with our fonts. Material names its styles by job: "display"
 * and "headline" are big headings (Doom font), "title" is a card's title, "body" is reading
 * text, "label" is small text like a badge (all Barlow).
 */
private val BoomTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.copy(fontFamily = DoomFont),
        displayMedium = displayMedium.copy(fontFamily = DoomFont),
        displaySmall = displaySmall.copy(fontFamily = DoomFont),
        headlineLarge = headlineLarge.copy(fontFamily = DoomFont),
        headlineMedium = headlineMedium.copy(fontFamily = DoomFont),
        headlineSmall = headlineSmall.copy(fontFamily = DoomFont),
        titleLarge = titleLarge.copy(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = BodyFont),
        bodyMedium = bodyMedium.copy(fontFamily = BodyFont),
        bodySmall = bodySmall.copy(fontFamily = BodyFont),
        labelLarge = labelLarge.copy(fontFamily = BodyFont, fontWeight = FontWeight.Bold),
        labelMedium = labelMedium.copy(fontFamily = BodyFont, fontWeight = FontWeight.Bold),
        labelSmall = labelSmall.copy(fontFamily = BodyFont, fontWeight = FontWeight.Bold),
    )
}

// --- Accent colour ---------------------------------------------------------------------------

/**
 * The accent colour for whatever is being drawn right now.
 *
 * A "CompositionLocal" is a value handed down to everything inside it without passing it to
 * every function by hand. BoomDroidApp wraps a game's screens in that game's colour, and the
 * home page wraps each game's tile in its own, so the same card code draws Doom tiles red and
 * Heretic tiles green. Read it with [Accent].
 */
val LocalAccent = compositionLocalOf { BoomOrange }

/** The current accent colour (see [LocalAccent]). */
val Accent: Color
    @Composable @ReadOnlyComposable
    get() = LocalAccent.current

/** Draws [content] with [color] as its accent. */
@Composable
fun WithAccent(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccent provides color, content = content)
}

/** The app-wide accent for a choice: its own colour, or BoomDroid orange for "Game colours". */
fun baseAccent(choice: AccentChoice): Color = choice.argb?.let { Color(it) } ?: BoomOrange

/**
 * The "fire" look of the logo and headings: from pale yellow at the top, through [accent],
 * to a dark version of it at the bottom. lerp ("linear interpolation") mixes two colours:
 * lerp(a, b, 0.3f) is 70% a and 30% b.
 */
fun fireBrush(accent: Color): Brush = Brush.verticalGradient(
    listOf(lerp(accent, FireYellow, 0.65f), accent, lerp(accent, Color.Black, 0.45f)),
)

/**
 * Always dark: handhelds are often played in dim rooms, and dark UI saves battery on OLED
 * screens like the AYN Thor's.
 */
private fun boomColors(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.Black,
    background = BoomBackground,
    onBackground = Color(0xFFF2EDE8),
    surface = BoomSurface,
    onSurface = Color(0xFFF2EDE8),
    surfaceVariant = Color(0xFF2E2823),
    onSurfaceVariant = Color(0xFFB8AEA6),
)

/** Wrap any screen in this so Material components pick up BoomDroid's colours and fonts. */
@Composable
fun BoomDroidTheme(accent: Color = BoomOrange, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = boomColors(accent), typography = BoomTypography) {
        WithAccent(accent, content)
    }
}
