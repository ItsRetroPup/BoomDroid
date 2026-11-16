package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.GameFamily
import io.github.itsretropup.boomdroid.library.ImportGuide

/**
 * "How to add games": which of your files each game needs, where to find them in your GOG or
 * Steam copy, and where they go. The words come from [ImportGuide].
 *
 * Each game is a card so the D-pad can move down the list one game at a time (plain text
 * can't take focus, so a controller couldn't scroll through it). Pressing a card does nothing.
 */
@Composable
fun GuideScreen(dataFolder: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "BoomDroid comes with Freedoom. For any other game, use your own copy's files: copy " +
                "them into $dataFolder/iwads over USB or with a file manager, then come back to " +
                "BoomDroid and it finds them. Games that are a single file can also be added with " +
                "Import files on the home page.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (family in GameFamily.entries) {
            SectionLabel(family.heading)
            ImportGuide.entries.filter { it.game.family == family }.forEachIndexed { i, entry ->
                ListCard(
                    title = entry.game.title,
                    subtitle = "${entry.files}\nFrom: ${entry.from}\nGoes in: ${entry.to}",
                    subtitleLines = 6,
                    focusFirst = family == GameFamily.entries.first() && i == 0,
                    onSelect = {},
                )
            }
        }
        SectionLabel("Mods")
        ListCard(
            title = "Mods",
            subtitle = "Doom mods (.wad, .pk3, .deh) and Build mods (.zip, .grp) go in " +
                "$dataFolder/mods, or use Import files. Then add them to a profile from the game's page.",
            subtitleLines = 4,
            onSelect = {},
        )
    }
}
