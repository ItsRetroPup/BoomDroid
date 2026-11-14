package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.db.Profile

/**
 * One game: play it as it is, or play one of its profiles.
 *
 *   Play Doom II              (no mods)
 *   Profile 1     [Edit]      2 mods
 *   + New profile
 *
 * Each profile row is three things side by side: the card plays it, the Edit button (press
 * Right to reach it) opens the profile editor, and Pin puts it on the home page.
 */
@Composable
fun GameScreen(
    entry: LibraryEntry,
    profiles: List<Profile>,
    modName: (Long) -> String?,
    /** Which engine plays a profile (null = the game with no mods). */
    engineOf: (Profile?) -> Engine,
    onPlay: (Profile?) -> Unit,
    onEdit: (Profile) -> Unit,
    isPinned: (Profile) -> Boolean,
    onTogglePin: (Profile) -> Unit,
    onNewProfile: () -> Unit,
    onArtwork: () -> Unit,
) {
    Column(
        // Short list, so a plain scrolling Column is enough (no need for LazyColumn).
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ListCard(
            title = "Play ${entry.game.title}",
            subtitle = "No mods, in ${engineName(engineOf(null))}",
            badge = "Play",
            focusFirst = true,
            onSelect = { onPlay(null) },
        )
        if (profiles.isNotEmpty()) SectionLabel("Profiles")
        for (profile in profiles) {
            // key(): if the list changes, Compose keeps each row's state (like focus)
            // attached to the right profile instead of to a position in the list.
            key(profile.id) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ListCard(
                        title = profile.name,
                        subtitle = summary(profile, modName) + ", in ${engineName(engineOf(profile))}",
                        badge = "Play",
                        modifier = Modifier.weight(1f),
                        onSelect = { onPlay(profile) },
                    )
                    SmallButton("Edit", onSelect = { onEdit(profile) })
                    // "selected" outlines it while pinned, so you can see at a glance.
                    val pinned = isPinned(profile)
                    SmallButton(if (pinned) "Unpin" else "Pin", selected = pinned, onSelect = { onTogglePin(profile) })
                }
            }
        }
        ListCard(
            title = "New profile",
            subtitle = "Pick mods and the order they load in",
            badge = "+",
            onSelect = onNewProfile,
        )
        ListCard(
            title = "Artwork",
            subtitle = "Choose this game's picture from SteamGridDB",
            badge = "Pick",
            onSelect = onArtwork,
        )
    }
}

/** "No mods", or the mod names in load order: "map pack.wad, then music.wad". */
private fun summary(profile: Profile, modName: (Long) -> String?): String {
    val names = profile.modIds.mapNotNull(modName)
    return if (names.isEmpty()) "No mods yet" else names.joinToString(", then ")
}
