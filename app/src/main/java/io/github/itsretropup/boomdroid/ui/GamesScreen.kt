package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.CoverCard
import io.github.itsretropup.boomdroid.ui.components.CardRow
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.ToastState

/** The hints for this tab's bottom bar. BoomDroidApp shows them. */
val GamesHints = listOf(Hint("A", "Open hub"), Hint("B", "Home"), Hint("LB / RB", "Tabs"), Hint("Start", "Settings"))

/**
 * The Games tab: a hero banner for the game under the cursor, and a row of box-art covers.
 *
 * @param games the covers to show (see LibraryCards.games); never empty, "Add game" is always last.
 * @param onGlow tells BoomDroidApp which colour to tint the background with.
 * @param toast where to show "coming in a later milestone" messages.
 */
@Composable
fun GamesScreen(games: List<GameCard>, onGlow: (Color) -> Unit, toast: ToastState) {
    // Which card the cursor is on. "remember" keeps the value between redraws;
    // "mutableIntStateOf" makes Compose redraw whatever reads it when it changes.
    var current by remember { mutableIntStateOf(0) }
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
        val first = remember { FocusRequester() }
        // CardRow (a LazyRow) only builds the cards that are on screen, so a big library stays
        // fast, and scrolls so the focused card glides to the start of the row.
        CardRow(topRoom = 40.dp, verticalAlignment = Alignment.Bottom) {
            itemsIndexed(games) { index, item ->
                CoverCard(
                    game = item,
                    focusRequester = if (index == 0) first else null,
                    onFocused = { current = index; anyFocused = true },
                    onSelect = {
                        toast.show(
                            if (item.isAddCard) item.summary
                            else "The ${item.title} hub arrives in milestone 5",
                        )
                    },
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
