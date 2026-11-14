package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.db.Profile
import io.github.itsretropup.boomdroid.ui.theme.BoomOrange

/**
 * The first screen: your games, then an "Import files" row.
 *
 * Like every screen, it doesn't decide what happens; it reports what the player picked
 * ([onOpen], [onImport]) and [BoomDroidApp] decides. Header, status line and the B button
 * are handled by BoomDroidApp too, so each screen is only its list.
 */
@Composable
fun GameListScreen(
    entries: List<LibraryEntry>,
    profiles: List<Profile>,
    modCount: Int,
    onOpen: (LibraryEntry) -> Unit,
    onImport: () -> Unit,
    onChangeFolder: () -> Unit = {},
) {
    // LazyColumn only builds the rows that are on screen, and it scrolls by itself
    // to keep the focused row visible as you press down.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(entries, key = { _, entry -> entry.game.name }) { index, entry ->
            val count = profiles.count { it.game == entry.game }
            val (subtitle, badge) = describe(entry, count)
            ListCard(
                title = entry.game.title,
                subtitle = subtitle,
                badge = badge,
                badgeColor = if (entry.state is EntryState.Locked) Grey else BoomOrange,
                focusFirst = index == 0,
                onSelect = { onOpen(entry) },
            )
        }
        // One more row at the end, for mods or any game file.
        item(key = "import") {
            ListCard(
                title = "Import files",
                subtitle = if (modCount == 0) "WADs, PK3s and .deh patches" else
                    "$modCount mod${if (modCount == 1) "" else "s"} imported",
                badge = "+",
                onSelect = onImport,
            )
        }
        // And one to see or change where BoomDroid keeps its files (the onboarding wizard).
        item(key = "folder") {
            ListCard(
                title = "Data folder",
                subtitle = "Where your games, mods and saves are kept",
                badge = "Change",
                onSelect = onChangeFolder,
            )
        }
    }
}

/** The small grey line under a game's title, and the badge on the right. */
private fun describe(entry: LibraryEntry, profileCount: Int): Pair<String, String> {
    val profiles = when (profileCount) {
        0 -> ""
        1 -> " · 1 profile"
        else -> " · $profileCount profiles"
    }
    return when (val state = entry.state) {
        EntryState.Bundled -> "Freedoom, free to play$profiles" to "Included"
        is EntryState.Ready -> state.file.displayName + profiles to "Ready"
        EntryState.Locked -> "Press A to import your ${entry.game.defaultFileName}" to "Import to unlock"
    }
}
