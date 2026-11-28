package io.github.itsretropup.boomdroid.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.itsretropup.boomdroid.R

/**
 * The two fonts BoomDroid uses. Both are free (SIL Open Font License, copies in
 * assets/licenses) and both are bundled in res/font, so they work offline.
 *
 * A FontFamily groups the files of one font by weight. When a Text asks for
 * FontWeight.Bold, Compose picks inter_bold.ttf by itself.
 */
object BoomFonts {
    /** Inter: the clean, very readable font for everything except the logo. */
    val Inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),     // 400
        Font(R.font.inter_medium, FontWeight.Medium),      // 500
        Font(R.font.inter_semibold, FontWeight.SemiBold),  // 600
        Font(R.font.inter_bold, FontWeight.Bold),          // 700
        Font(R.font.inter_extrabold, FontWeight.ExtraBold), // 800
    )

    /** New Rocker: the Doom-style font, used ONLY for the BoomDroid logo. */
    val NewRocker = FontFamily(Font(R.font.new_rocker))
}
