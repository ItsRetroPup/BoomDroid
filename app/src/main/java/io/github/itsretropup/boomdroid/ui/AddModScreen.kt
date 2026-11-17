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
import io.github.itsretropup.boomdroid.library.db.GameFile

/**
 * Pick a mod to add to a profile: every imported mod that isn't in the profile yet. The chosen
 * mod goes at the end of the load order.
 *
 * PK3s can only be played in UZDoom. [switchesEngine] says which picks would move this profile
 * from Chocolate Doom to UZDoom, so the screen can warn before you pick.
 */
@Composable
fun AddModScreen(
    available: List<GameFile>,
    switchesEngine: (GameFile) -> Boolean,
    onPick: (GameFile) -> Unit,
    onImport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (available.isEmpty()) {
            Text(
                "No more mods to add for this game. Import some first (WADs, PK3s and .deh patches for Doom games; .zip and .grp files in mods/ for Build games).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        available.forEachIndexed { index, file ->
            val note = if (switchesEngine(file)) " · switches this profile to UZDoom" else ""
            ListCard(
                title = file.displayName,
                subtitle = "${file.kind.name} · ${file.sizeBytes / 1024} KB$note",
                focusFirst = index == 0,
                actionLabel = "Add",
                onSelect = { onPick(file) },
            )
        }
        ListCard(
            title = "Import files",
            subtitle = "Add more mods to your library",
            focusFirst = available.isEmpty(),
            actionLabel = "Import",
            onSelect = onImport,
        )
    }
}
