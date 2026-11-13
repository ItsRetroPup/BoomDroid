package io.github.itsretropup.boomdroid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colours in one place, so every screen looks consistent and a re-theme is one edit.
val BoomOrange = Color(0xFFFF6A1A)
private val BoomBackground = Color(0xFF14110F)
private val BoomSurface = Color(0xFF241F1B)

/**
 * Always dark: handhelds are often played in dim rooms, and dark UI saves battery on OLED
 * screens like the AYN Thor's.
 */
private val BoomColors = darkColorScheme(
    primary = BoomOrange,
    onPrimary = Color.Black,
    background = BoomBackground,
    onBackground = Color(0xFFF2EDE8),
    surface = BoomSurface,
    onSurface = Color(0xFFF2EDE8),
    onSurfaceVariant = Color(0xFFB8AEA6),
)

/** Wrap any screen in this so Material components pick up BoomDroid's colours. */
@Composable
fun BoomDroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BoomColors, content = content)
}
