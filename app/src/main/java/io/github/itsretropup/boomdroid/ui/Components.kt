package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.ui.theme.BoomOrange
import kotlinx.coroutines.delay

/*
 * The building blocks every screen uses. They used to live inside GameListScreen.kt; now that
 * there are four screens, they have their own file so all screens look and behave the same.
 */

val Grey = Color(0xFF8A817A)

/**
 * The focus-and-select behaviour shared by cards and buttons. With no touch screen, the
 * *focused* item is the player's cursor, so it must be obvious, and the A button must work.
 *
 * Returns a Modifier (a list of "how this element behaves" instructions) and tells the caller,
 * through [onFocus], when the item gains or loses focus so it can draw itself highlighted.
 */
@Composable
private fun Modifier.selectable(
    focusFirst: Boolean,
    onFocus: (Boolean) -> Unit,
    onSelect: () -> Unit,
): Modifier {
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    // When the screen opens, put the cursor here. Without this, nothing is focused and the
    // first D-pad press is "wasted" just to get focus onto the screen.
    //
    // Why try more than once? On the app's very first frame the window may not be ready to
    // take focus yet, and then a request is quietly ignored. That's what happened on the
    // wizard's first screen: nothing was highlighted. (The game list got away with it because
    // its rows appear a moment later.) So: ask, wait 50 ms, and ask again until it sticks,
    // for at most a second.
    if (focusFirst) {
        LaunchedEffect(Unit) {
            repeat(20) {
                if (hasFocus) return@LaunchedEffect
                // runCatching: a request before the item is fully attached throws; just retry.
                runCatching { focusRequester.requestFocus() }
                delay(50)
            }
        }
    }
    return this
        .focusRequester(focusRequester)            // lets the code above move focus here
        .onFocusChanged {                          // must come BEFORE clickable to observe it
            hasFocus = it.isFocused
            onFocus(it.isFocused)
        }
        // Gamepad A button. Compose's clickable reacts to Enter and D-pad centre, but
        // handheld A buttons send their own key code (BUTTON_A), so we handle it ourselves.
        .onKeyEvent { event ->
            if (event.key == Key.ButtonA) {
                if (event.type == KeyEventType.KeyUp) onSelect()
                true   // "consumed": stops Android from also treating it as another key
            } else {
                false  // not ours: let other handlers (like D-pad movement) see it
            }
        }
        .clickable(onClick = onSelect)              // makes it focusable + works with touch
}

/** One row in a list: a title, an optional grey line under it, and an optional badge. */
@Composable
fun ListCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    badgeColor: Color = BoomOrange,
    focusFirst: Boolean = false,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(if (focused) 1.02f else 1f)    // grow slightly when focused
            .selectable(focusFirst, { focused = it }, onSelect),
        border = if (focused) BorderStroke(3.dp, BoomOrange) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (badge != null) {
                Text(text = badge, style = MaterialTheme.typography.labelLarge, color = badgeColor)
            }
        }
    }
}

/** A small square button, such as the move up / move down / remove buttons next to a mod. */
@Composable
fun SmallButton(label: String, focusFirst: Boolean = false, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)  // at least a thumb-sized square
            .selectable(focusFirst, { focused = it }, onSelect),
        border = if (focused) BorderStroke(3.dp, BoomOrange) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (focused) BoomOrange else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (focused) Color.Black else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A small heading inside a screen, e.g. "Load order". */
@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = BoomOrange,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** How an engine's name appears in the launcher. */
fun engineName(engine: Engine): String = when (engine) {
    Engine.CHOCOLATE_DOOM -> "Chocolate Doom"
    Engine.UZDOOM -> "UZDoom"
}

