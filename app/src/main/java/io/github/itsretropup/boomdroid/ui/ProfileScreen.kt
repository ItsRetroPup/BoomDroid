package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
 *     1  maps.wad        (A picks it up, then ▲ ▼ move it; X removes it)
 *     2  music.wad
 *   + Add mod
 *   Engine: [Automatic] [Chocolate Doom] [UZDoom]
 *   Duplicate profile
 *   Delete profile
 *
 * Every change is saved straight away through [onChange]: there's no "Save" button to forget.
 * The screen gets a fresh [profile] from the database after each change and redraws.
 */
@Composable
fun ProfileScreen(
    profile: Profile,
    /** Which engine this profile plays in: the player's choice, if it can play these mods. */
    engine: Engine,
    /** The engines that can play this profile's game and mods (see CommandLine.compatibleEngines). */
    engines: List<Engine>,
    mods: List<GameFile>,
    onPlay: () -> Unit,
    onChange: (Profile) -> Unit,
    onAddMod: () -> Unit,
    onArtwork: () -> Unit,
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
            subtitle = "${profile.game.title} with ${modCount(mods.size)} · ${engineName(engine)}",
            focusFirst = true,
            actionLabel = "Play",
            onSelect = onPlay,
        )

        if (renaming) {
            TextEntry(
                label = "Profile name",
                initial = profile.name,
                onDone = { newName ->
                    renaming = false
                    if (newName.isNotBlank()) onChange(profile.copy(name = newName.trim()))
                },
            )
        } else {
            ListCard(
                title = "Name: ${profile.name}",
                actionLabel = "Rename",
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
            // key(mod.id): when a mod moves, its row (and the cursor on it) moves with it.
            key(mod.id) {
                // `position` is where the mod sits in modIds. It can differ from `index` if
                // a mod's file was deleted (we hide those rows), so always look it up.
                val position = profile.modIds.indexOf(mod.id)
                ModRow(
                    number = index + 1,
                    mod = mod,
                    onMove = { step -> onChange(profile.moved(position, step)) },
                    onRemove = { onChange(profile.withoutMod(mod.id)) },
                )
            }
        }
        ListCard(title = "+ Add mod", actionLabel = "Add", onSelect = onAddMod)

        EngineChoice(profile, engine, engines, onChange)

        SectionLabel("Profile")
        ListCard(
            title = "Artwork",
            subtitle = "A picture for this profile's pinned tile, from SteamGridDB",
            actionLabel = "Choose",
            onSelect = onArtwork,
        )
        ListCard(
            title = "Duplicate profile",
            subtitle = "A copy to try a different mod order",
            onSelect = onDuplicate,
        )
        ListCard(
            title = if (confirmDelete) "Press A again to delete" else "Delete profile",
            subtitle = "Your mod files and other profiles are kept",
            actionLabel = if (confirmDelete) "Delete" else "Select",
            onSelect = { if (confirmDelete) onDelete() else confirmDelete = true },
        )
    }
}

/**
 * One mod in the load order: a single stop for the cursor.
 *
 * A "picks it up": the row says MOVING, and ▲ ▼ on the D-pad move it up and down the list
 * instead of moving the cursor. A again (or B) puts it down. X removes it.
 *
 * How the D-pad is borrowed: `onPreviewKeyEvent` sees a key press *before* the normal
 * handlers do (focus movement is one of them). While moving, we act on Up and Down ourselves
 * and return true ("handled"), so the cursor stays put; the rest of the time we return false
 * and the D-pad moves the cursor as usual.
 */
@Composable
private fun ModRow(number: Int, mod: GameFile, onMove: (Int) -> Unit, onRemove: () -> Unit) {
    var moving by remember { mutableStateOf(false) }
    ListCard(
        title = "$number. ${mod.displayName}",
        subtitle = mod.kind.name.lowercase().replaceFirstChar { it.uppercase() },
        badge = if (moving) "Moving ▲▼" else null,
        actionLabel = if (moving) "Put down" else "Move",
        extra = if (moving) emptyMap() else mapOf(PadButton.X to PadAction("Remove", onRemove)),
        modifier = Modifier
            .onPreviewKeyEvent { event ->
                if (!moving) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                when (event.key) {
                    Key.DirectionUp -> { if (down) onMove(-1); true }
                    Key.DirectionDown -> { if (down) onMove(+1); true }
                    // B puts it down too, instead of leaving the screen.
                    Key.ButtonB, Key.Back -> { if (!down) moving = false; true }
                    // Left and Right would move the cursor away mid-move; ignore them.
                    Key.DirectionLeft, Key.DirectionRight -> true
                    else -> false
                }
            }
            // Leaving the row (say, by touch) puts the mod down.
            .onFocusChanged { if (!it.isFocused && !it.hasFocus) moving = false },
        onSelect = { moving = !moving },
    )
}

/**
 * Which engine plays this profile: "Automatic" (BoomDroid picks), or one of the engines that
 * can play its game and mods. Heretic and Hexen, and profiles with a PK3 mod, only have UZDoom,
 * so the Chocolate Doom button isn't shown for them.
 */
@Composable
private fun EngineChoice(profile: Profile, engine: Engine, engines: List<Engine>, onChange: (Profile) -> Unit) {
    SectionLabel("Engine")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallButton("Automatic", selected = profile.engine == null) { onChange(profile.copy(engine = null)) }
        for (choice in engines) {
            SmallButton(engineName(choice), selected = profile.engine == choice) {
                onChange(profile.copy(engine = choice))
            }
        }
    }
    val chosen = profile.engine
    Text(
        text = when {
            // You picked Chocolate Doom, then added a PK3: say why it's UZDoom for now.
            chosen != null && chosen != engine ->
                "${engineName(chosen)} can't play these mods (a PK3 needs UZDoom), so this profile " +
                    "plays in ${engineName(engine)} until that mod is removed."
            chosen == null -> "Automatic: ${engineName(engine)}. " + engineAbout(engine)
            else -> engineAbout(engine)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One line about what each engine is like. */
private fun engineAbout(engine: Engine): String = when (engine) {
    Engine.CHOCOLATE_DOOM -> "Plays exactly like the 1990s original. WAD mods and .deh patches."
    Engine.UZDOOM -> "Modern: smoother graphics, free look, and PK3 mods like Brutal Doom."
    Engine.RAZE -> "Plays the Build engine games, with modern graphics options and .zip/.grp mods."
}

private fun modCount(n: Int) = when (n) {
    0 -> "no mods"
    1 -> "1 mod"
    else -> "$n mods"
}
