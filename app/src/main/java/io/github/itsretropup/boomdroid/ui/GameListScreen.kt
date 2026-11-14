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
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.buildLibrary
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import io.github.itsretropup.boomdroid.ui.theme.BoomOrange
import kotlinx.coroutines.launch

/**
 * The launcher's main screen: your games, then an "Import files" row.
 *
 * The screen doesn't know how launching or importing work. It only reports what the player
 * picked through [onLaunch] and [onImport], and shows what it's given: the [entries], the
 * number of imported mods, and a [notice] such as the result of the last import. Keeping UI
 * and "what happens next" apart makes the screen easy to preview and to reuse.
 */
@Composable
fun GameListScreen(
    entries: List<LibraryEntry>,
    modCount: Int = 0,
    notice: String? = null,
    // `suspend` because launching can take a moment (the first time, Freedoom is copied).
    onLaunch: suspend (LibraryEntry) -> Unit = {},
    onImport: () -> Unit = {},
    onDismissNotice: () -> Unit = {},
) {
    // `remember { mutableStateOf(...) }` is Compose's memory: when `selected` changes,
    // Compose redraws only the parts of the screen that read it.
    var selected by remember { mutableStateOf<LibraryEntry?>(null) }
    var status by remember { mutableStateOf<LaunchStatus>(LaunchStatus.Idle) }

    // A coroutine scope tied to this screen: work started here is cancelled automatically
    // if the screen goes away, so nothing keeps running for a screen nobody can see.
    val scope = rememberCoroutineScope()

    fun select(entry: LibraryEntry) {
        selected = entry
        onDismissNotice()  // a new choice replaces the old message
        when (entry.state) {
            EntryState.Bundled, is EntryState.Ready -> {
                if (status == LaunchStatus.Preparing) return  // already starting a game
                status = LaunchStatus.Preparing
                scope.launch {
                    status = try {
                        onLaunch(entry)
                        LaunchStatus.Idle
                    } catch (e: Exception) {
                        // e.g. storage full. Show it instead of crashing.
                        LaunchStatus.Failed(e.message ?: e.toString())
                    }
                }
            }
            // A locked game: open the file picker so the player can import it.
            EntryState.Locked -> onImport()
            // Heretic/Hexen: imported, but there's no engine for them yet. The status line says so.
            is EntryState.NeedsEngine -> Unit
        }
    }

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
                itemsIndexed(entries, key = { _, entry -> entry.game.name }) { index, entry ->
                    val (subtitle, badge) = describe(entry)
                    ListCard(
                        title = entry.game.title,
                        subtitle = subtitle,
                        badge = badge,
                        badgeColor = if (entry.state is EntryState.Locked) Grey else BoomOrange,
                        focusFirst = index == 0,
                        onSelect = { select(entry) },
                    )
                }
                // One more row at the end, for mods or any game file.
                item(key = "import") {
                    ListCard(
                        title = "Import files",
                        subtitle = if (modCount == 0) "WADs, PK3s and .deh patches" else
                            "$modCount mod${if (modCount == 1) "" else "s"} imported (used from milestone 5)",
                        badge = "+",
                        badgeColor = BoomOrange,
                        focusFirst = false,
                        onSelect = {
                            selected = null
                            onImport()
                        },
                    )
                }
            }

            Text(
                text = statusMessage(selected, status, notice),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

private val Grey = Color(0xFF8A817A)

/** The small grey line under a game's title, and the badge on the right. */
private fun describe(entry: LibraryEntry): Pair<String, String> = when (val state = entry.state) {
    EntryState.Bundled -> "Freedoom, free to play" to "Included"
    is EntryState.Ready -> state.file.displayName to "Ready"
    is EntryState.NeedsEngine -> state.file.displayName to "Imported"
    EntryState.Locked -> "Press A to import your ${entry.game.defaultFileName}" to "Import to unlock"
}

/**
 * One row in the list. The important part for handhelds is how it handles focus:
 * with no touch screen, the *focused* card is the player's cursor, so it must be obvious.
 */
@Composable
private fun ListCard(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    focusFirst: Boolean,
    onSelect: () -> Unit,
) {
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
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = badge, style = MaterialTheme.typography.labelLarge, color = badgeColor)
        }
    }
}

/** What the launcher is doing right now, shown in the status line. */
private sealed interface LaunchStatus {
    data object Idle : LaunchStatus
    data object Preparing : LaunchStatus
    data class Failed(val reason: String) : LaunchStatus
}

/**
 * The line at the bottom. The most urgent thing wins: a launch in progress or failing, then a
 * notice (like an import result), then a hint about the highlighted choice.
 */
private fun statusMessage(selected: LibraryEntry?, status: LaunchStatus, notice: String?): String {
    val title = selected?.game?.title
    return when {
        status == LaunchStatus.Preparing && title != null -> "Preparing $title..."
        status is LaunchStatus.Failed && title != null -> "Couldn't start $title: ${status.reason}"
        notice != null -> notice
        selected == null -> "Pick a game, or import your own."
        selected.state is EntryState.NeedsEngine ->
            "$title is imported. It needs UZDoom, which arrives in milestone 6."
        else -> "$title: Start opens the menu, B backs out of it."
    }
}

/** Shows the screen in Android Studio's design view without running the app. */
@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun GameListScreenPreview() {
    BoomDroidTheme { GameListScreen(entries = buildLibrary(emptyList())) }
}
