package io.github.itsretropup.boomdroid.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Every colour in the "Big Screen" design, in one place.
 *
 * Why an `object` full of vals instead of typing hex codes in each screen? If we later want
 * a lighter background or a different logo gradient, we change it here once and every screen
 * follows. Colours are written as 0xAARRGGBB: two hex digits each for alpha (opacity), red,
 * green and blue. FF alpha means fully opaque.
 */
object BoomColors {
    /** The near-black behind everything. Same value as res/values/colors.xml. */
    val Background = Color(0xFF0D0F13)

    /** Main text, the focus outline and the selected tab pill. */
    val Text = Color.White

    /** Secondary text: still white, but see-through, so it reads as "less important". */
    val TextDim = Color.White.copy(alpha = 0.75f)

    /** Quiet text, such as the hint bar. */
    val TextQuiet = Color.White.copy(alpha = 0.62f)

    /** Card and pill backgrounds that sit on top of the background. */
    val Surface = Color.White.copy(alpha = 0.08f)

    /** Dark text on a white pill (the selected tab, the main hero button). */
    val OnWhite = Color(0xFF111318)

    /** The small coloured line above a hero title ("HELL ON EARTH"). */
    val Kicker = Color(0xFFFFB48A)

    /**
     * The BoomDroid logo's fire gradient, top to bottom: yellow, orange, deep red.
     * A Brush paints with many colours at once; Compose can fill text with one.
     */
    val LogoFire = Brush.verticalGradient(
        listOf(Color(0xFFFFD166), Color(0xFFFF7A1A), Color(0xFFC2340F)),
    )
}
