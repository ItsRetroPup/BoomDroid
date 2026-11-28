package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.CoverCard
import io.github.itsretropup.boomdroid.ui.components.CardRow
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint

/** The hints for this tab's bottom bar. BoomDroidApp shows them. */
val GamesHints = listOf(Hint("A", "Open hub"), Hint("Start", "Settings"))

/**
 * The launcher's one screen (it used to be the Games tab, next to a Home tab of pinned
 * profiles, until Alex asked for just the games): a hero banner for the game under the cursor, and a row of box-art covers.
 *
 * @param games the covers to show (see LibraryCards.games); never empty, "Add game" is always last.
 * @param startAt the cover to put the cursor on (where you were before opening a hub).
 * @param onCursor called whenever the cursor lands on a cover, so the caller can remember it.
 * @param onGlow tells BoomDroidApp which colour to tint the background with.
 * @param onOpen A on a cover: open that game's hub, or the file picker for "Add game".
 */
@Composable
fun GamesScreen(
    games: List<GameCard>,
    startAt: Int,
    onCursor: (Int) -> Unit,
    onGlow: (Color) -> Unit,
    onOpen: (GameCard) -> Unit,
) {
    // Which card the cursor is on. "remember" keeps the value between redraws;
    // "mutableIntStateOf" makes Compose redraw whatever reads it when it changes.
    var current by remember { mutableIntStateOf(startAt.coerceIn(0, games.lastIndex)) }
    var anyFocused by remember { mutableStateOf(false) }
    val game = games[current.coerceAtMost(games.lastIndex)]  // the list can shrink after a rescan

    // Whenever the cursor moves to another game, tint the background with its colour.
    LaunchedEffect(current) { onGlow(game.artTop) }

    Column {
        Hero(
            kicker = game.kicker,
            title = game.title,
            summary = game.summary,
            primary = Hint("A", if (game.isAddCard) "Add game" else "Open hub"),
            secondary = null,
        )
        // The cover that gets the cursor when the screen appears: the one you left.
        val first = remember { FocusRequester() }
        val start = remember { current }
        val row = rememberLazyListState(initialFirstVisibleItemIndex = start)
        // CardRow (a LazyRow) only builds the cards that are on screen, so a big library stays
        // fast, and scrolls so the focused card glides to the start of the row.
        CardRow(topRoom = 40.dp, verticalAlignment = Alignment.Bottom, state = row) {
            itemsIndexed(games) { index, item ->
                CoverCard(
                    game = item,
                    focusRequester = if (index == start) first else null,
                    onFocused = { current = index; onCursor(index); anyFocused = true },
                    onSelect = { onOpen(item) },
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
