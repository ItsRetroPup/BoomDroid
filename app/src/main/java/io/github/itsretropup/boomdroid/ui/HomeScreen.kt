package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.CoverCard
import io.github.itsretropup.boomdroid.ui.components.CardRow
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint

/** The hints for the home page's bottom bar. BoomDroidApp shows them. */
val HomeHints = listOf(Hint("A", "Select"), Hint("X", "Manage"), Hint("Y", "Move"), Hint("Start", "Settings"))

/** While a card is picked up with Y. */
val MoveHints = listOf(Hint("◀ ▶", "Move"), Hint("A / Y", "Drop here"), Hint("B", "Cancel"))

/**
 * The home page: a hero banner for the profile under the cursor, and a row of profile cards
 * with box art, ending in "+ New profile". Each profile is like a game of its own.
 *
 * @param cards the cards to show (see LibraryCards.profiles); never empty, "+ New profile" is always last.
 * @param startAt the card to put the cursor on (where you were before opening Settings or the editor).
 * @param onCursor called whenever the cursor lands on a card, so the caller can remember it.
 * @param onGlow tells BoomDroidApp which colour to tint the background with.
 * @param onOpen A on a card: start that profile, or open the new profile wizard.
 * @param onEdit X on a profile card: open it in the wizard.
 * @param moving the profile that's picked up with Y, or null. While one is, ◀ ▶ move it along
 *   the row, A or Y puts it down, and B puts everything back as it was.
 * @param onReorder the profile ids in their new order (the caller saves them).
 */
@Composable
fun HomeScreen(
    games: List<GameCard>,
    startAt: Int,
    onCursor: (Int) -> Unit,
    onGlow: (Color) -> Unit,
    onOpen: (GameCard) -> Unit,
    onEdit: (GameCard) -> Unit,
    moving: String? = null,
    onMoving: (String?) -> Unit = {},
    onReorder: (List<String>) -> Unit = {},
) {
    // Which card the cursor is on. "remember" keeps the value between redraws;
    // "mutableIntStateOf" makes Compose redraw whatever reads it when it changes.
    var current by remember { mutableIntStateOf(startAt.coerceIn(0, games.lastIndex)) }
    var anyFocused by remember { mutableStateOf(false) }
    val game = games[current.coerceAtMost(games.lastIndex)]  // the list can shrink after a rescan

    // Whenever the cursor moves to another game, tint the background with its colour.
    LaunchedEffect(current) { onGlow(game.artTop) }

    // The order before the pick-up, so B can put it back.
    var before by remember { mutableStateOf<List<String>>(emptyList()) }
    // The card that was picked up last keeps this focus requester, so the cursor can be sent
    // back to it after the cards have been put in order again.
    val mover = remember { FocusRequester() }
    var lastMoved by remember { mutableStateOf<String?>(null) }
    var refocus by remember { mutableIntStateOf(0) }
    LaunchedEffect(refocus) {
        if (refocus > 0) {
            withFrameNanos { }   // wait one frame: the cards are being rearranged
            runCatching { mover.requestFocus() }
        }
    }
    val ids = games.mapNotNull { it.profile?.id }

    /** Picked up: the ◀ ▶ buttons move the card, A/Y drop it, B cancels. All other buttons do nothing. */
    fun moveKeys(event: KeyEvent): Boolean {
        val id = moving ?: return false
        // Both the press and the release are swallowed, or A's release would start the game.
        val down = event.type == KeyEventType.KeyDown
        when (event.key) {
            Key.DirectionLeft, Key.DirectionRight -> if (down) {
                val from = ids.indexOf(id)
                val to = from + if (event.key == Key.DirectionLeft) -1 else 1
                if (from >= 0 && to in ids.indices) {
                    onReorder(ids.toMutableList().also { it.add(to, it.removeAt(from)) })
                    current = to
                    onCursor(to)
                }
            }
            Key.ButtonA, Key.ButtonY, Key.Enter, Key.DirectionCenter -> if (event.type == KeyEventType.KeyUp) onMoving(null)
            Key.ButtonB, Key.Back -> if (event.type == KeyEventType.KeyUp) {
                onReorder(before)
                onMoving(null)
                // Back where it started: the cursor and the banner above follow the card.
                val home = before.indexOf(id)
                if (home >= 0) { current = home; onCursor(home) }
                refocus++
            }
        }
        return true
    }

    Column(Modifier.onPreviewKeyEvent { moveKeys(it) }) {
        Hero(
            kicker = game.kicker,
            title = game.title,
            summary = game.summary,
            primary = Hint("A", if (game.isAddCard) "New profile" else "Play"),
            secondary = if (game.isAddCard) null else Hint("X", "Manage"),
        )
        // The cover that gets the cursor when the screen appears: the one you left.
        val first = remember { FocusRequester() }
        val start = remember { current }
        val row = rememberLazyListState(initialFirstVisibleItemIndex = start)
        // CardRow (a LazyRow) only builds the cards that are on screen, so a big library stays
        // fast, and scrolls so the focused card glides to the start of the row.
        CardRow(topRoom = 40.dp, verticalAlignment = Alignment.Bottom, state = row) {
            // key: each card keeps its identity when the order changes, so the cursor goes with
            // the card you moved instead of staying in the same slot.
            itemsIndexed(games, key = { _, item -> item.profile?.id ?: "add" }) { index, item ->
                CoverCard(
                    game = item,
                    focusRequester = if (item.profile?.id != null && item.profile.id == lastMoved) mover else if (index == start) first else null,
                    onFocused = { current = index; onCursor(index); anyFocused = true },
                    onSelect = { onOpen(item) },
                    onEdit = if (item.isAddCard) null else ({ onEdit(item) }),
                    onMove = item.profile?.let { p -> { before = ids; lastMoved = p.id; onMoving(p.id) } },
                    lifted = item.profile?.id == moving,
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
