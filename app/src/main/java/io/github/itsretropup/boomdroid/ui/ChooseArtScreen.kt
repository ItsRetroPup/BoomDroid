package io.github.itsretropup.boomdroid.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.ui.theme.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Something being fetched from the internet: still loading, failed (with why), or here. */
private sealed interface Fetch<out T> {
    data object Loading : Fetch<Nothing>
    data class Failed(val reason: String) : Fetch<Nothing>
    data class Loaded<T>(val items: List<T>) : Fetch<T>
}

/**
 * Pick artwork for a game or a profile from SteamGridDB:
 *
 *   Search: Doom II                      (A to search for something else)
 *   Use the title screen instead         (only if you've set a picture)
 *   RESULTS        DOOM II (1994) ✓  /  Doom II: Hell on Earth  /  ...
 *      -> [Wide] [Box] [Banner]
 *         [picture] [picture] [picture]   (A saves it; B back to the results)
 *
 * The chosen picture is saved in the data folder as art/<name>.png, like a picture you copied
 * there yourself, so it works offline from then on.
 */
@Composable
fun ChooseArtScreen(
    /** What to search for first: the game's or profile's name. */
    searchFor: String,
    /** Whose picture this is, for the messages ("Doom II", "Brutal Doom"). */
    displayName: String,
    steamGridKey: String,
    hasCustom: Boolean,
    onSave: suspend (bytes: ByteArray, extension: String) -> Unit,
    onUseTitleScreen: () -> Unit,
    onOpenSettings: () -> Unit,
    /** Finished: go back, showing [message] in the status line. */
    onDone: (message: String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (hasCustom) {
            ListCard(
                title = "Use the title screen instead",
                subtitle = "Removes the picture you chose for $displayName",
                onSelect = onUseTitleScreen,
            )
        }
        if (steamGridKey.isBlank()) {
            Text(
                "To find artwork on SteamGridDB, add your free SteamGridDB API key in Settings. " +
                    "Make one at ${SteamGridDb.KEY_PAGE} (you'll need a free account).\n" +
                    "Or copy your own picture into the art folder: see Settings, Artwork.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ListCard(title = "Open Settings", focusFirst = true, actionLabel = "Open", onSelect = onOpenSettings)
        } else {
            Search(searchFor, displayName, steamGridKey, onSave, onDone)
        }
    }
}

@Composable
private fun Search(
    searchFor: String,
    displayName: String,
    key: String,
    onSave: suspend (ByteArray, String) -> Unit,
    onDone: (String) -> Unit,
) {
    val sgdb = remember(key) { SteamGridDb(key) }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(searchFor) }
    var editing by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf<Fetch<SteamGridDb.Game>>(Fetch.Loading) }
    var game by remember { mutableStateOf<SteamGridDb.Game?>(null) }
    var kind by remember { mutableStateOf(SteamGridDb.Kind.WIDE) }
    var pictures by remember { mutableStateOf<Fetch<SteamGridDb.Picture>>(Fetch.Loading) }
    var saving by remember { mutableStateOf<String?>(null) }

    // LaunchedEffect(query): runs when the screen opens, and again each time the search
    // changes (the old search is cancelled). The network part runs on Dispatchers.IO.
    LaunchedEffect(query) {
        games = Fetch.Loading
        games = fetch { sgdb.search(query) }
    }
    LaunchedEffect(game, kind) {
        val chosen = game ?: return@LaunchedEffect
        pictures = Fetch.Loading
        pictures = fetch { sgdb.pictures(chosen.id, kind) }
    }
    // B while looking at pictures goes back to the search results, not out of the screen.
    BackHandler(enabled = game != null) { game = null }

    // When each list appears. A list's first item takes the cursor only if you haven't pressed
    // anything since it appeared (see LocalScreenOpenedAt), so the cursor lands in the right place.
    val shownAt = remember(game, kind, games is Fetch.Loaded) { SystemClock.uptimeMillis() }

    if (editing) {
        TextEntry("Search SteamGridDB", query) { text ->
            editing = false
            if (text.isNotBlank()) {
                query = text.trim()
                game = null
            }
        }
    } else {
        ListCard(
            title = "Search: $query",
            subtitle = "Press A to search for something else, like a mod's name",
            actionLabel = "Edit",
            onSelect = { editing = true },
        )
    }
    saving?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Accent) }

    CompositionLocalProvider(LocalScreenOpenedAt provides shownAt) {
        val chosen = game
        if (chosen == null) {
            SectionLabel("Results on SteamGridDB")
            when (val g = games) {
                Fetch.Loading -> Hint("Searching...")
                is Fetch.Failed -> Hint(g.reason)
                is Fetch.Loaded -> {
                    if (g.items.isEmpty()) Hint("Nothing found. Try another name: press A on Search.")
                    g.items.forEachIndexed { index, result ->
                        key(result.id) {
                            ListCard(
                                title = result.name,
                                subtitle = listOfNotNull(
                                    result.year?.toString(),
                                    if (result.verified) "Verified" else null,
                                ).joinToString(" · ").ifEmpty { null },
                                actionLabel = "See pictures",
                                focusFirst = index == 0,
                                onSelect = { game = result },
                            )
                        }
                    }
                }
            }
        } else {
            SectionLabel(chosen.name)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (k in SteamGridDb.Kind.entries) {
                    SmallButton(k.label, selected = k == kind) { kind = k }
                }
            }
            when (val p = pictures) {
                Fetch.Loading -> Hint("Loading pictures...")
                is Fetch.Failed -> Hint(p.reason)
                is Fetch.Loaded -> {
                    if (p.items.isEmpty()) Hint("No ${kind.label.lowercase()} pictures for this one. Try another shape.")
                    PictureGrid(p.items, kind) { picture ->
                        if (saving != null) return@PictureGrid
                        saving = "Saving the picture..."
                        scope.launch {
                            try {
                                val bytes = withContext(Dispatchers.IO) { SteamGridDb.download(picture.url) }
                                val extension = picture.url.substringAfterLast('.').lowercase()
                                    .takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "png"
                                onSave(bytes, extension)
                                onDone("Saved new artwork for $displayName.")
                            } catch (e: Exception) {
                                saving = "Couldn't save it: ${e.message ?: e}"
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Runs [block] in the background, turning its result or error into a [Fetch]. */
private suspend fun <T> fetch(block: () -> List<T>): Fetch<T> = withContext(Dispatchers.IO) {
    try {
        Fetch.Loaded(block())
    } catch (e: Exception) {
        Fetch.Failed(
            if (e is java.net.UnknownHostException) "No internet connection." else e.message ?: e.toString(),
        )
    }
}

/**
 * The pictures in rows. How many fit in a row depends on their shape: wide ones three to a row,
 * box art (tall) four, banners two.
 */
@Composable
private fun PictureGrid(pictures: List<SteamGridDb.Picture>, kind: SteamGridDb.Kind, onPick: (SteamGridDb.Picture) -> Unit) {
    val (columns, height) = when (kind) {
        SteamGridDb.Kind.WIDE -> 3 to 110.dp
        SteamGridDb.Kind.TALL -> 4 to 200.dp
        SteamGridDb.Kind.BANNER -> 2 to 100.dp
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        pictures.chunked(columns).forEachIndexed { row, rowPictures ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                rowPictures.forEachIndexed { col, picture ->
                    key(picture.id) {
                        GameTile(
                            name = "",
                            picture = rememberWebPicture(picture.thumb),
                            footer = picture.author?.let { "by $it" },
                            modifier = Modifier.weight(1f).height(height),
                            focusFirst = row == 0 && col == 0,
                            onSelect = { onPick(picture) },
                        )
                    }
                }
                repeat(columns - rowPictures.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
