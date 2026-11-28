package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import io.github.itsretropup.boomdroid.ui.theme.BoomFonts

/**
 * All text in BoomDroid goes through this one function.
 *
 * Why not use Compose's Text? That one comes from the Material library, which brings
 * Google's own look (and a lot of code we'd only fight against). BasicText is the plain
 * building block underneath it. Wrapping it here gives us sensible defaults (Inter, white,
 * 17 size), so each screen only says what is different.
 *
 * @param brush paints the letters with a gradient instead of one colour (the logo's fire).
 * @param maxLines long names are cut with "…" instead of wrapping onto a second line.
 * @param align where each line sits: Start (left), Center or End.
 */
@Composable
fun BoomText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = BoomColors.Text,
    family: FontFamily = BoomFonts.Inter,
    letterSpacing: TextUnit = 0.em,
    brush: Brush? = null,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
) {
    val style = TextStyle(
        fontFamily = family,
        fontSize = size,
        fontWeight = weight,
        letterSpacing = letterSpacing,
        // Line height a little above the font size keeps big titles tight, like the mock-up.
        lineHeight = size * 1.1f,
        textAlign = align,
    )
    BasicText(
        text = text,
        modifier = modifier,
        // A brush and a colour can't both apply; TextStyle has a version for each.
        style = if (brush != null) style.merge(TextStyle(brush = brush)) else style.copy(color = color),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
