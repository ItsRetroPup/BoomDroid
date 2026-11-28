package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.CardRow
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.PinCard

val HomeHints = listOf(Hint("A", "Play"), Hint("X", "Open hub"), Hint("Y", "Unpin"), Hint("LB / RB", "Tabs"), Hint("Start", "Settings"))

/**
 * The Home tab: your pinned profiles (pin one with Y in a game's hub). The hero shows the one under the cursor, so pressing A
 * starts exactly what the banner says.
 * Works the same way as [GamesScreen]; see the comments there.
 */
@Composable
fun HomeScreen(
    pins: List<PinnedProfile>,
    onGlow: (Color) -> Unit,
    onPlay: (PinnedProfile) -> Unit,
    onOpenHub: (PinnedProfile) -> Unit,
    onUnpin: (PinnedProfile) -> Unit,
) {
    var current by remember { mutableIntStateOf(0) }
    var anyFocused by remember { mutableStateOf(false) }
    val pin = pins[current.coerceAtMost(pins.lastIndex)]  // the list can shrink after a rescan

    LaunchedEffect(current) { onGlow(pin.artTop) }

    Column {
        Hero(
            kicker = "${pin.game} · ${pin.details}",
            title = pin.name,
            summary = "Last played ${pin.lastPlayed}",
            primary = Hint("A", "Play"),
            secondary = Hint("X", "Open ${pin.game} hub"),
        )
        BoomText("Pinned", Modifier.padding(start = 56.dp, top = 28.dp), weight = FontWeight.Bold)
        val first = remember { FocusRequester() }
        // CardRow (a LazyRow) only builds the cards that are on screen, so a big library stays
        // fast, and scrolls so the focused card glides to the start of the row.
        CardRow(topRoom = 24.dp, verticalAlignment = Alignment.Top) {
            itemsIndexed(pins) { index, item ->
                PinCard(
                    pin = item,
                    focusRequester = if (index == 0) first else null,
                    onFocused = { current = index; anyFocused = true },
                    onSelect = { onPlay(item) },
                    onX = { onOpenHub(item) },
                    onY = { onUnpin(item) },
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
