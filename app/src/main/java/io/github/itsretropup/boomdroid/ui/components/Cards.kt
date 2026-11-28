package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.GameCard
import io.github.itsretropup.boomdroid.ui.PinnedProfile
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/** How long the focus animations take. Short and smooth, no bounce ("calm and quiet"). */
private const val FOCUS_MS = 160

/**
 * A base game's box-art card on the Games tab: portrait 2:3, like Steam's library art.
 * The focused card grows 12% and gets the white outline.
 *
 * animate...AsState: give it a target value, and it moves smoothly there over FOCUS_MS
 * milliseconds whenever the target changes, redrawing each frame.
 *
 * Why graphicsLayer scale and not a bigger width? Changing the width changes the LAYOUT:
 * every card after it shifts along, and the row has to re-scroll mid-animation, which made
 * the row jump (Alex spotted it on the Thor). graphicsLayer only changes how the card is
 * DRAWN, like zooming a photo: its space in the row stays the same, so nothing else moves.
 */
@Composable
fun CoverCard(
    game: GameCard,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (focused) 1.12f else 1f, tween(FOCUS_MS), label = "grow")
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(FOCUS_MS), label = "outline")
    val shape = RoundedCornerShape(12.dp)

    Box(
        Modifier
            .width(160.dp)
            .aspectRatio(2f / 3f)               // height follows width: always box-art shaped
            .growFromBottom(grow)
            .focusOutline(outline, corner = 12.dp)
            .selectable(
                onFocusChange = { isFocused -> focused = isFocused; if (isFocused) onFocused() },
                onSelect = onSelect,
                focusRequester = focusRequester,
            )
            .clip(shape)
            .then(coverBackground(game))
            .padding(14.dp),
        contentAlignment = if (game.isAddCard) Alignment.Center else Alignment.BottomStart,
    ) {
        if (game.isAddCard) {
            BoomText("+ Add game", size = 18.sp, weight = FontWeight.SemiBold, color = BoomColors.TextDim)
        } else {
            // Placeholder cover until real box art arrives (milestone 6): the title on a gradient.
            BoomText(
                game.title.uppercase(),
                size = 20.sp,
                weight = FontWeight.ExtraBold,
                maxLines = 3,
            )
        }
    }
}

/** The placeholder art: a diagonal gradient, or a dashed-looking plain card for "Add game". */
private fun coverBackground(game: GameCard): Modifier =
    if (game.isAddCard) {
        Modifier
            .background(BoomColors.Surface)
            .border(2.dp, BoomColors.Text.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
    } else {
        Modifier.background(Brush.linearGradient(listOf(game.artTop, game.artBottom)))
    }

/**
 * A pinned profile on the Home tab: landscape 16:9, so it looks different from the portrait
 * game covers, with the profile's name and details underneath.
 */
@Composable
fun PinCard(
    pin: PinnedProfile,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    onX: () -> Unit,
    onY: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (focused) 1.08f else 1f, tween(FOCUS_MS), label = "grow")
    val width = 256.dp
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(FOCUS_MS), label = "outline")
    val shape = RoundedCornerShape(12.dp)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .width(width)
                .aspectRatio(16f / 9f)
                .growFromBottom(grow)
                .focusOutline(outline, corner = 12.dp)
                .selectable(
                    onFocusChange = { isFocused -> focused = isFocused; if (isFocused) onFocused() },
                    onSelect = onSelect,
                    focusRequester = focusRequester,
                    onX = onX,
                    onY = onY,
                )
                .clip(shape)
                .background(Brush.linearGradient(listOf(pin.artTop, pin.artBottom)))
                .padding(14.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            BoomText(pin.game.uppercase(), size = 20.sp, weight = FontWeight.ExtraBold)
        }
        BoomText(pin.name, Modifier.width(width), weight = FontWeight.Bold)
        BoomText(pin.details, Modifier.width(width), size = 14.sp, color = BoomColors.TextQuiet)
    }
}

/**
 * Draws the card [scale] times bigger, growing upwards from its bottom-centre so the cards
 * stay lined up along the bottom. It goes before the outline in the chain, so the outline
 * grows with the card.
 */
private fun Modifier.growFromBottom(scale: Float): Modifier = graphicsLayer {
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(0.5f, 1f)  // (0.5, 1) = middle of the bottom edge
}
