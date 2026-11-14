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
 * Pick a mod to add to a profile. Lists the imported mods this game's engine can load that
 * aren't in the profile yet. The chosen mod goes at the end of the load order.
 */
@Composable
fun AddModScreen(
    available: List<GameFile>,
    unsupportedCount: Int,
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
                "No more mods to add. Import some WADs or .deh patches first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        available.forEachIndexed { index, file ->
            ListCard(
                title = file.displayName,
                subtitle = "${file.kind.name} · ${file.sizeBytes / 1024} KB",
                badge = "Add",
                focusFirst = index == 0,
                onSelect = { onPick(file) },
            )
        }
        ListCard(
            title = "Import files",
            subtitle = "Add more mods to your library",
            badge = "+",
            focusFirst = available.isEmpty(),
            onSelect = onImport,
        )
        if (unsupportedCount > 0) {
            Text(
                "$unsupportedCount PK3 mod${if (unsupportedCount == 1) "" else "s"} not shown: " +
                    "PK3s need UZDoom, which arrives in milestone 6.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
