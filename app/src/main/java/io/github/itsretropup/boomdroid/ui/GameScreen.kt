package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.ui.theme.Accent
import io.github.itsretropup.boomdroid.library.db.Profile

/**
 * One game: play it as it is, or play one of its profiles.
 *
 *   [ the game's picture, with its name over it ]
 *   Doom II              No mods · Chocolate Doom
 *   Brutal Doom          brutalv21.pk3 · UZDoom            PINNED
 *   + New profile
 *   Artwork
 *
 * Each profile is ONE stop for the cursor. A plays it, X opens the profile editor, Y pins it
 * to the home page; the button bar shows this. Before, Edit and Pin were buttons beside every
 * profile, so going down a list of five profiles meant passing fifteen things.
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
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GameBanner(entry, profiles.size)
        ListCard(
            title = entry.game.title,
            subtitle = "No mods · ${engineName(engineOf(null))}",
            focusFirst = true,
            actionLabel = "Play",
            onSelect = { onPlay(null) },
        )
        for (profile in profiles) {
            // key(): if the list changes, Compose keeps each row's state (like focus)
            // attached to the right profile instead of to a position in the list.
            key(profile.id) {
                val pinned = isPinned(profile)
                ListCard(
                    title = profile.name,
                    subtitle = summary(profile, modName) + " · ${engineName(engineOf(profile))}",
                    badge = if (pinned) "Pinned" else null,
                    actionLabel = "Play",
                    extra = mapOf(
                        PadButton.X to PadAction("Edit") { onEdit(profile) },
                        PadButton.Y to PadAction(if (pinned) "Unpin" else "Pin") { onTogglePin(profile) },
                    ),
                    onSelect = { onPlay(profile) },
                )
            }
        }
        ListCard(
            title = "+ New profile",
            subtitle = "Pick mods and the order they load in",
            actionLabel = "Create",
            onSelect = onNewProfile,
        )
        ListCard(
            title = "Artwork",
            subtitle = "Choose this game's picture from SteamGridDB",
            actionLabel = "Choose",
            onSelect = onArtwork,
        )
    }
}

/**
 * The top of a game's page: its picture as a wide banner, darkening towards the bottom, with
 * the name in the Doom-style font over it. With no picture, a glow in the game's colour.
 */
@Composable
private fun GameBanner(entry: LibraryEntry, profileCount: Int) {
    val picture = rememberArt(entry)
    val accent = Accent
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(lerp(accent, Color.Black, 0.45f), Color(0xFF1A0F0A)))),
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        // The scrim: see-through at the top, the page's colour at the bottom, so the name reads.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.Transparent, 1f to background.copy(alpha = 0.92f))),
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BoomTitle(entry.game.title, size = 40.sp, modifier = Modifier.weight(1f))
            Text(
                text = listOfNotNull(
                    (entry.state as? EntryState.Ready)?.file?.displayName,
                    when (profileCount) { 0 -> null; 1 -> "1 profile"; else -> "$profileCount profiles" },
                ).joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

/** "No mods", or the mod names in load order: "map pack.wad, then music.wad". */
private fun summary(profile: Profile, modName: (Long) -> String?): String {
    val names = profile.modIds.mapNotNull(modName)
    return if (names.isEmpty()) "No mods yet" else names.joinToString(", then ")
}
