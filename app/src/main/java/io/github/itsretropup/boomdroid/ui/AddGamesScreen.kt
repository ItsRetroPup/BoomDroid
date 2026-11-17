package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.settings.AccentChoice
import io.github.itsretropup.boomdroid.ui.theme.WithAccent

/**
 * "Add games": the games BoomDroid can play that you haven't added yet.
 *
 *   Import files                          (the file picker: game files and mods)
 *   DOOM    Ultimate Doom     Press A to import your doom.wad
 *           Heretic           ...
 *   BUILD   Blood             Copy your Blood folder into iwads/
 *
 * These used to sit on the home page as dimmed "locked" tiles. They're useful once, when you
 * set things up, so they live one press away instead of crowding the games you play.
 */
@Composable
fun AddGamesScreen(
    /** The games you don't have yet (locked), in KnownGame's order. */
    missing: List<LibraryEntry>,
    accent: AccentChoice,
    onImport: () -> Unit,
    onPick: (LibraryEntry) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "import") {
            ListCard(
                title = "Import files",
                subtitle = "Game files (WAD, GRP) and mods (WAD, PK3, .deh, .zip). BoomDroid sorts them out.",
                focusFirst = true,
                actionLabel = "Import",
                onSelect = onImport,
            )
        }
        if (missing.isEmpty()) {
            item(key = "all") {
                Text(
                    "You have every game BoomDroid knows about.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // One heading per family, like the home page.
        for ((family, games) in missing.groupBy { it.game.family }) {
            item(key = "label-${family.name}") { SectionLabel(family.heading) }
            items(games, key = { it.game.name }) { entry ->
                WithAccent(accentFor(accent, entry.game)) {
                    ListCard(
                        title = entry.game.title,
                        subtitle = lockedHint(entry.game),
                        actionLabel = if (entry.game.needsFolder) "How to add" else "Import",
                        onSelect = { onPick(entry) },
                    )
                }
            }
        }
    }
}
