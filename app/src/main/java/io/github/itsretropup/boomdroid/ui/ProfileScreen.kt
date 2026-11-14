package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.db.GameFile
import io.github.itsretropup.boomdroid.library.db.Profile

/**
 * The profile editor.
 *
 *   Play
 *   Name: Profile 1                 (A to rename, with the on-screen keyboard)
 *   Load order
 *     1  maps.wad        [▲] [▼] [✕]
 *     2  music.wad       [▲] [▼] [✕]
 *   + Add mod
 *   Duplicate profile
 *   Delete profile
 *
 * Every change is saved straight away through [onChange]: there's no "Save" button to forget.
 * The screen gets a fresh [profile] from the database after each change and redraws.
 */
@Composable
fun ProfileScreen(
    profile: Profile,
    /** Which engine this profile plays in (UZDoom once it has a PK3 mod). */
    engine: Engine,
    mods: List<GameFile>,
    onPlay: () -> Unit,
    onChange: (Profile) -> Unit,
    onAddMod: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ListCard(
            title = "Play",
            subtitle = "${profile.game.title} with ${modCount(mods.size)}, in ${engineName(engine)}",
            badge = "Play",
            focusFirst = true,
            onSelect = onPlay,
        )

        if (renaming) {
            RenameField(
                current = profile.name,
                onDone = { newName ->
                    renaming = false
                    if (newName.isNotBlank()) onChange(profile.copy(name = newName.trim()))
                },
            )
        } else {
            ListCard(
                title = "Name: ${profile.name}",
                subtitle = "Press A to rename",
                onSelect = { renaming = true },
            )
        }

        SectionLabel("Load order: first loads first, later mods win any clashes")
        if (mods.isEmpty()) {
            Text(
                "No mods yet. Add some below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        mods.forEachIndexed { index, mod ->
            // key(mod.id): when a mod moves, its row (and the button you're on) moves with it,
            // so you can press ▲ several times in a row to move a mod up several places.
            key(mod.id) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${index + 1}. ${mod.displayName}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            mod.kind.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // `position` is where the mod sits in modIds. It can differ from `index` if
                    // a mod's file was deleted (we hide those rows), so always look it up.
                    val position = profile.modIds.indexOf(mod.id)
                    SmallButton("▲") { onChange(profile.moved(position, -1)) }
                    SmallButton("▼") { onChange(profile.moved(position, +1)) }
                    SmallButton("✕") { onChange(profile.withoutMod(mod.id)) }
                }
            }
        }
        ListCard(title = "Add mod", badge = "+", onSelect = onAddMod)

        SectionLabel("Profile")
        ListCard(
            title = "Duplicate profile",
            subtitle = "A copy to try a different mod order",
            onSelect = onDuplicate,
        )
        ListCard(
            title = if (confirmDelete) "Press A again to delete" else "Delete profile",
            subtitle = "Your mod files and other profiles are kept",
            badgeColor = Grey,
            onSelect = { if (confirmDelete) onDelete() else confirmDelete = true },
        )
    }
}

private fun modCount(n: Int) = when (n) {
    0 -> "no mods"
    1 -> "1 mod"
    else -> "$n mods"
}

/**
 * A text box for the new name. It takes focus and opens the on-screen keyboard as soon as it
 * appears, so on a handheld you can type straight away; the keyboard's Done key saves.
 */
@Composable
private fun RenameField(current: String, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Profile name") },
        singleLine = true,
        // Show "Done" on the keyboard's enter key, and treat pressing it as "save".
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            keyboard?.hide()
            onDone(text)
        }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
    )
}
