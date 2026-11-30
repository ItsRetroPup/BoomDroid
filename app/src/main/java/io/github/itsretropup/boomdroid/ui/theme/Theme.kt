package io.github.itsretropup.boomdroid.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * How wide the design is, in "design units". The mock-ups were drawn on a 1280 x 720 canvas.
 */
const val DESIGN_WIDTH = 1280f

/**
 * Text is drawn this much bigger than the mock-ups (Alex: "very small" on the Thor). Only text
 * grows: boxes, cards and spacing stay as designed, so a long label can wrap sooner.
 */
const val TEXT_SCALE = 1.25f

/**
 * Wraps the whole app so that it looks the same on every screen size.
 *
 * The problem: Android measures layouts in "dp", and how many dp a screen has depends on the
 * device. The AYN Thor's 1920 x 1080 screen might be 640 dp wide on one firmware and 960 dp
 * on another, so a card that is 150 dp wide could be huge or tiny.
 *
 * The fix: we tell Compose that the screen is exactly 1280 "dp" wide, whatever it really is,
 * by replacing the Density (how many real pixels one dp covers). Then every number in our
 * screens means the same as in the mock-ups. 1920-pixel screen: 1 dp = 1.5 pixels.
 * fontScale = 1 keeps text in proportion too (sp then equals dp).
 *
 * BoxWithConstraints tells us the real size we have to fill, in pixels (constraints.maxWidth).
 */
@Composable
fun BoomDroidTheme(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scaled = Density(density = constraints.maxWidth / DESIGN_WIDTH, fontScale = TEXT_SCALE)
        // CompositionLocalProvider: "everything inside sees this value instead".
        CompositionLocalProvider(LocalDensity provides scaled) {
            content()
        }
    }
}
