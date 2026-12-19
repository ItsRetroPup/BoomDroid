package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.UiSounds
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import kotlinx.coroutines.delay

/**
 * Makes something "selectable" with a controller: the D-pad can move onto it, and A (or a
 * tap) selects it.
 *
 * Three pieces, in this order (order matters in a modifier chain: each piece wraps the next):
 *  1. focusRequester: lets code move the cursor here on purpose (see [FocusOnStart]).
 *  2. onFocusChanged: tells the caller when the cursor arrives or leaves, so it can draw the
 *     outline and update the hero banner. It must come BEFORE clickable to hear about it.
 *  3. onKeyEvent for the A button (and X and Y, when the caller gives [onX] / [onY]). Compose's clickable reacts to Enter and the D-pad centre,
 *     but handheld A buttons send their own key code (BUTTON_A), so we catch it ourselves.
 *     We act when the button is RELEASED (KeyUp), and swallow both press and release so
 *     Android doesn't also treat the press as some other key.
 *  4. clickable: makes it focusable and makes touch work. indication = null turns off
 *     Android's grey ripple; our white outline is the only highlight.
 */
fun Modifier.selectable(
    onFocusChange: (Boolean) -> Unit,
    onSelect: () -> Unit,
    focusRequester: FocusRequester? = null,
    onX: (() -> Unit)? = null,
    onY: (() -> Unit)? = null,
): Modifier = this
    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
    .onFocusChanged {
        onFocusChange(it.isFocused)
        if (it.isFocused) UiSounds.tick()   // the cursor arrived here: a soft tick
    }
    .onKeyEvent { event ->
        when {
            event.key == Key.ButtonA -> {
                if (event.type == KeyEventType.KeyUp) { UiSounds.select(); onSelect() }
                true   // consumed
            }
            event.key == Key.ButtonX && onX != null -> {
                if (event.type == KeyEventType.KeyUp) onX()
                true
            }
            event.key == Key.ButtonY && onY != null -> {
                if (event.type == KeyEventType.KeyUp) onY()
                true
            }
            else -> false  // not ours: let D-pad movement and other handlers see it
        }
    }
    .clickable(interactionSource = null, indication = null, onClick = { UiSounds.select(); onSelect() })

/**
 * The white outline around the focused item, drawn 4 units outside its edge like the mock-up.
 *
 * drawBehind runs our own drawing code before the item's content. Drawing is not clipped to
 * the item's bounds, so we can draw slightly outside it. [alpha] goes from 0 (hidden) to 1
 * (fully shown); the caller animates it so the outline fades in calmly instead of popping.
 */
/**
 * Room to leave inside the edge of a scrolling list, so the outline of its first and last rows
 * isn't cut off. A scrolling list clips whatever is drawn outside it, and [focusOutline] draws
 * up to 4 + 3/2 units outside a row: with no room, the last row's outline lost its bottom line.
 */
val FocusRoom: Dp = 12.dp

fun Modifier.focusOutline(alpha: Float, corner: Dp, gap: Dp = 4.dp, width: Dp = 3.dp): Modifier =
    drawBehind {
        if (alpha <= 0f) return@drawBehind
        val out = (gap + width / 2).toPx()   // how far outside the edge the line's centre sits
        drawRoundRect(
            color = BoomColors.Text.copy(alpha = alpha),
            topLeft = Offset(-out, -out),
            size = Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = CornerRadius((corner + gap).toPx()),
            style = Stroke(width = width.toPx()),
        )
    }

/**
 * Puts the cursor on [requester] when a screen opens, so the first D-pad press isn't wasted
 * just getting focus onto the screen.
 *
 * Lesson from the first BoomDroid: on real handhelds a single request is often ignored,
 * because the app's window isn't ready yet while it starts. So we first wait until the
 * window has focus, then try every 50 ms for up to 3 seconds until it sticks.
 * requestFocusFromTouch also takes Android out of "touch mode", which a launcher driven by
 * buttons wants.
 *
 * @param key change it (for example, to the current tab) to run this again.
 * @param isFocused lets us stop as soon as the request has worked.
 */
@Composable
fun FocusOnStart(requester: FocusRequester, key: Any?, isFocused: () -> Boolean) {
    val view = LocalView.current
    LaunchedEffect(key) {
        UiSounds.hush()   // the cursor landing on the first item isn't your doing: no tick
        while (!view.hasWindowFocus()) delay(50)
        repeat(60) {
            if (isFocused()) return@LaunchedEffect
            if (!view.hasFocus()) view.requestFocusFromTouch()
            // runCatching: asking before the item is fully on screen throws; we just try again.
            runCatching { requester.requestFocus() }
            delay(50)
        }
    }
}
