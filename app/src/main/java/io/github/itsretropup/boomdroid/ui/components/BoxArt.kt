package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.ArtSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A game's box art, filling whatever size it is given (the callers make it 2:3).
 *
 *  - With art: the picture, cropped to fill (ContentScale.Crop: SteamGridDB covers are 2:3 already,
 *    but your own image might not be, and a slightly cropped cover beats a squashed one).
 *  - Without: the "name card", the game's colours as a gradient with its name at the bottom.
 *
 * While the picture is still being read the card shows just the gradient, with no name, so a
 * name doesn't flash up and then vanish when the picture arrives.
 *
 * produceState runs the block in a coroutine and hands back its result as state; it starts
 * again whenever one of its keys changes (a different picture, or the same file replaced).
 * The decoding is real work, so it runs on Dispatchers.IO and not on the main thread.
 */
@Composable
fun BoxArt(
    title: String,
    top: Color,
    bottom: Color,
    art: ArtSource?,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 20.sp,
    maxWidthPx: Int = 400,
) {
    val context = LocalContext.current
    val image: ImageBitmap? by produceState<ImageBitmap?>(null, art) {
        value = art?.let { withContext(Dispatchers.IO) { Art.decode(context, it, maxWidthPx)?.asImageBitmap() } }
    }
    Box(modifier.background(Brush.linearGradient(listOf(top, bottom)))) {
        val picture = image
        when {
            picture != null -> Image(picture, contentDescription = title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            art == null -> Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.BottomStart) {
                // A long word ("DESTRUCTION") is wider than the card at full size and would break in the middle
                // of the word, so long words get a smaller size and stay in one piece.
                val longest = title.split(' ').maxOfOrNull { it.length } ?: 0
                val size = if (longest > 9) titleSize * (9f / longest) else titleSize
                BoomText(title.uppercase(), size = size, weight = FontWeight.ExtraBold, maxLines = 3)
            }
        }
    }
}
