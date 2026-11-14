package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.data.Availability
import io.github.itsretropup.boomdroid.data.Game
import io.github.itsretropup.boomdroid.data.placeholderGames
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import io.github.itsretropup.boomdroid.ui.theme.BoomOrange
import kotlinx.coroutines.launch

/**
 * The launcher's main screen: a list of games you move through with the D-pad.
 *
 * Pressing A on an included game calls [onLaunch], which starts Chocolate Doom. The screen
 * itself doesn't know how launching works: it only reports *which* game was picked. Keeping
 * UI and "what happens next" apart makes the screen easy to preview and to reuse.
 */
@Composable
fun GameListScreen(
    games: List<Game> = placeholderGames,
    // `suspend` because launching can take a moment (the first time, the WAD is copied).
    onLaunch: suspend (Game) -> Unit = {},  // default does nothing, so the @Preview still works
) {
    // `remember { mutableStateOf(...) }` is Compose's memory: when `selected` changes,
    // Compose redraws only the parts of the screen that read it.
    var selected by remember { mutableStateOf<Game?>(null) }
    var status by remember { mutableStateOf<LaunchStatus>(LaunchStatus.Idle) }

    // A coroutine scope tied to this screen: work started here is cancelled automatically
    // if the screen goes away, so nothing keeps running for a screen nobody can see.
    val scope = rememberCoroutineScope()

    // Scaffold handles the screen edges for us (status bar, navigation bar, display cutouts).
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = "BoomDroid",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = BoomOrange,
            )
            Text(
                text = "Up/Down to move, A to select",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // LazyColumn only builds the rows that are on screen, and it scrolls by itself
            // to keep the focused row visible as you press down.
            LazyColumn(
                modifier = Modifier
                    .weight(1f)  // take all the height left over after the header and status line
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(games, key = { _, game -> game.id }) { index, game ->
                    GameCard(
                        game = game,
                        focusFirst = index == 0,
                        onSelect = {
                            selected = game
                            // Only included games can start; the rest still need importing.
                            // Ignore presses while a launch is already being prepared.
                            if (game.availability == Availability.Bundled &&
                                status != LaunchStatus.Preparing
                            ) {
                                status = LaunchStatus.Preparing
                                scope.launch {
                                    status = try {
                                        onLaunch(game)
                                        LaunchStatus.Idle
                                    } catch (e: Exception) {
                                        // e.g. storage full. Show it instead of crashing.
                                        LaunchStatus.Failed(e.message ?: e.toString())
                                    }
                                }
                            }
                        },
                    )
                }
            }

            StatusLine(selected, status)
        }
    }
}

/**
 * One row in the list. The important part for handhelds is how it handles focus:
 * with no touch screen, the *focused* card is the player's cursor, so it must be obvious.
 */
@Composable
private fun GameCard(game: Game, focusFirst: Boolean, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    // On the first frame, put the cursor on the first card. Without this, nothing is focused
    // and the first D-pad press is "wasted" just to get focus into the list.
    if (focusFirst) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .scale(if (focused) 1.02f else 1f)    // grow slightly when focused
            .focusRequester(focusRequester)       // lets the code above move focus here
            .onFocusChanged { focused = it.isFocused } // must come BEFORE clickable to observe it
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
            .clickable(onClick = onSelect),       // makes the card focusable + works with touch
        border = if (focused) BorderStroke(3.dp, BoomOrange) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = game.iwadFile,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AvailabilityBadge(game.availability)
        }
    }
}

@Composable
private fun AvailabilityBadge(availability: Availability) {
    // `when` on a sealed type: if we add a new Availability later, this stops compiling
    // until we decide how to show it. That's the point of making it sealed.
    val (label, color) = when (availability) {
        Availability.Bundled -> "Included" to BoomOrange
        Availability.ImportToUnlock -> "Import to unlock" to Color(0xFF8A817A)
    }
    Text(text = label, style = MaterialTheme.typography.labelLarge, color = color)
}

/** What the launcher is doing right now, shown in the status line. */
private sealed interface LaunchStatus {
    data object Idle : LaunchStatus
    data object Preparing : LaunchStatus
    data class Failed(val reason: String) : LaunchStatus
}

@Composable
private fun StatusLine(selected: Game?, status: LaunchStatus) {
    val message = when {
        selected == null -> "Pick a game."
        status == LaunchStatus.Preparing -> "Preparing ${selected.title}..."
        status is LaunchStatus.Failed -> "Couldn't start ${selected.title}: ${status.reason}"
        selected.availability == Availability.Bundled ->
            "${selected.title}: Start opens the menu, B backs out of it."
        else ->
            "${selected.title}: import your own ${selected.iwadFile} to unlock (milestone 4)."
    }
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/** Shows the screen in Android Studio's design view without running the app. */
@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun GameListScreenPreview() {
    BoomDroidTheme { GameListScreen() }
}
