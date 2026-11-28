package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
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
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.ToastState

/** The hints for this tab's bottom bar. BoomDroidApp shows them. */
val GamesHints = listOf(Hint("A", "Open hub"), Hint("B", "Home"), Hint("LB / RB", "Tabs"), Hint("Start", "Settings"))

/**
 * The Games tab: a hero banner for the game under the cursor, and a row of box-art covers.
 *
 * @param onGlow tells BoomDroidApp which colour to tint the background with.
 * @param toast where to show "coming in a later milestone" messages.
 */
@Composable
fun GamesScreen(onGlow: (Color) -> Unit, toast: ToastState) {
    val games = SampleData.games
    // Which card the cursor is on. "remember" keeps the value between redraws;
    // "mutableIntStateOf" makes Compose redraw whatever reads it when it changes.
    var current by remember { mutableIntStateOf(0) }
    var anyFocused by remember { mutableStateOf(false) }
    val game = games[current]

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
        // LazyRow only builds the cards that are on screen, so a library of 50 games stays fast.
        // It also scrolls by itself to keep the focused card visible.
        LazyRow(
            // The vertical padding leaves room for the outline, which is drawn outside the card
            // and would otherwise be cut off by the row's edges.
            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier,
        ) {
            itemsIndexed(games) { index, item ->
                CoverCard(
                    game = item,
                    focusRequester = if (index == 0) first else null,
                    onFocused = { current = index; anyFocused = true },
                    onSelect = {
                        toast.show(
                            if (item.isAddCard) "Adding games arrives in milestone 4"
                            else "The ${item.title} hub arrives in milestone 5",
                        )
                    },
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
