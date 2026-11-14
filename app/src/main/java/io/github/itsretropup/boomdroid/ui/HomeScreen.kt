package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.EntryState
import kotlinx.coroutines.delay
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.db.Profile
import io.github.itsretropup.boomdroid.settings.AccentChoice
import io.github.itsretropup.boomdroid.settings.LibraryView
import io.github.itsretropup.boomdroid.ui.theme.Accent
import io.github.itsretropup.boomdroid.ui.theme.WithAccent

/**
 * The home page:
 *
 *   PINNED     [Brutal Doom] [Sigil] ...           <- profiles you pinned, one press to play
 *   GAMES      your games, as a list, cards or a grid (chosen in Settings)
 *   [Import files]  [Settings]
 *
 * Like every screen, it doesn't decide what happens; it reports what the player picked and
 * BoomDroidApp decides.
 */
@Composable
fun HomeScreen(
    entries: List<LibraryEntry>,
    profiles: List<Profile>,
    /** The pinned profiles, in pin order. */
    pinned: List<Profile>,
    view: LibraryView,
    accent: AccentChoice,
    modCount: Int,
    /** A short description of a profile's mods, e.g. "brutal.pk3, then music.wad". */
    modSummary: (Profile) -> String,
    onOpen: (LibraryEntry) -> Unit,
    onPlayPinned: (Profile) -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
) {
    // Each scrolling list's position, kept here so we can scroll it ourselves.
    val page = rememberLazyListState()
    val pinsRow = rememberLazyListState()
    val cardsRow = rememberLazyListState()
    // While the app starts, keep every list at its start until the player presses something,
    // so the first tile is on screen (and built) to take the cursor (see `selectable`).
    val openedAt = LocalScreenOpenedAt.current ?: 0L
    LaunchedEffect(Unit) {
        PlayerInput.log("home: opened with ${entries.size} games, ${pinned.size} pinned, view $view")
        repeat(30) {
            if (PlayerInput.lastPressAt > openedAt) return@LaunchedEffect
            for (list in listOf(page, pinsRow, cardsRow)) {
                if (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) {
                    PlayerInput.log("home: a list scrolled by itself; back to the start")
                    list.scrollToItem(0)
                }
            }
            delay(100)
        }
    }

    // LazyColumn only builds the rows that are on screen, and it scrolls by itself to keep the
    // focused item visible as you move. Each `item { }` below is one row of the page.
    LazyColumn(
        state = page,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (pinned.isNotEmpty()) {
            item(key = "pinned-label") { SectionLabel("Pinned") }
            item(key = "pinned") {
                // A row inside the page that scrolls sideways. contentPadding leaves room for
                // the focused tile to grow and glow without being cut off at the edges.
                LazyRow(
                    state = pinsRow,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(pinned, key = { _, p -> p.id }) { index, profile ->
                        val entry = entries.firstOrNull { it.game == profile.game }
                        WithAccent(accentFor(accent, profile.game)) {
                            GameTile(
                                picture = entry?.let { rememberArt(it, profile) },
                                name = profile.name,
                                over = tileName(profile.game).let { listOfNotNull(it.over, it.name).joinToString(" ") },
                                footer = modSummary(profile),
                                badge = "Play",
                                nameSize = 24.sp,
                                modifier = Modifier.size(width = 240.dp, height = 120.dp),
                                focusFirst = index == 0,
                                onSelect = { onPlayPinned(profile) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "games-label") { SectionLabel("Games") }
        // Put the cursor on the first game, unless there are pins (then the first pin has it).
        val focusGames = pinned.isEmpty()
        when (view) {
            LibraryView.LIST -> itemsIndexed(entries, key = { _, e -> e.game.name }) { index, entry ->
                val (subtitle, badge) = describe(entry, profiles.count { it.game == entry.game })
                WithAccent(accentFor(accent, entry.game)) {
                    ListCard(
                        title = entry.game.title,
                        picture = rememberArt(entry),
                        subtitle = subtitle,
                        badge = badge,
                        badgeColor = if (entry.state is EntryState.Locked) Grey else Accent,
                        focusFirst = focusGames && index == 0,
                        onSelect = { onOpen(entry) },
                    )
                }
            }

            LibraryView.CARDS -> item(key = "cards") {
                LazyRow(
                    state = cardsRow,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    itemsIndexed(entries, key = { _, e -> e.game.name }) { index, entry ->
                        GameEntryTile(
                            entry, profiles, accent,
                            modifier = Modifier.size(width = 240.dp, height = 210.dp),
                            nameSize = 34.sp,
                            focusFirst = focusGames && index == 0,
                            onOpen = onOpen,
                        )
                    }
                }
            }

            LibraryView.GRID -> item(key = "grid") {
                // BoxWithConstraints tells us how wide the page is, so we can fit as many
                // columns as there's room for (at least 2), each tile about 180 dp wide.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = maxOf(2, (maxWidth / 190.dp).toInt())
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // chunked(3) turns [a, b, c, d, e] into [[a, b, c], [d, e]]: one list per row.
                        entries.chunked(columns).forEachIndexed { row, rowEntries ->
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                rowEntries.forEachIndexed { col, entry ->
                                    GameEntryTile(
                                        entry, profiles, accent,
                                        modifier = Modifier.weight(1f).height(120.dp),
                                        nameSize = 24.sp,
                                        focusFirst = focusGames && row == 0 && col == 0,
                                        onOpen = onOpen,
                                    )
                                }
                                // A short last row: empty space keeps its tiles the same width.
                                repeat(columns - rowEntries.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }

        // The last row: import and settings, side by side.
        item(key = "tools") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ListCard(
                    title = "Import files",
                    subtitle = if (modCount == 0) "WADs, PK3s and .deh patches" else
                        "$modCount mod${if (modCount == 1) "" else "s"} imported",
                    badge = "+",
                    modifier = Modifier.weight(1f),
                    onSelect = onImport,
                )
                ListCard(
                    title = "Settings",
                    subtitle = "Colours, layout, sounds, data folder",
                    badge = "⚙",
                    modifier = Modifier.weight(1f),
                    onSelect = onSettings,
                )
            }
        }
    }
}

/** One game as a tile, in its own colour. Shared by the Cards and Grid views. */
@Composable
private fun GameEntryTile(
    entry: LibraryEntry,
    profiles: List<Profile>,
    accent: AccentChoice,
    modifier: Modifier,
    nameSize: TextUnit,
    focusFirst: Boolean,
    onOpen: (LibraryEntry) -> Unit,
) {
    val name = tileName(entry.game)
    val count = profiles.count { it.game == entry.game }
    val locked = entry.state is EntryState.Locked
    WithAccent(accentFor(accent, entry.game)) {
        GameTile(
            name = name.name,
            over = name.over,
            picture = rememberArt(entry),
            footer = when {
                locked -> "Press A to import ${entry.game.defaultFileName}"
                count == 0 -> engineName(entry.game.engine)
                count == 1 -> "1 profile"
                else -> "$count profiles"
            },
            badge = when (entry.state) {
                EntryState.Bundled -> "Free"
                is EntryState.Ready -> null
                EntryState.Locked -> "Locked"
            },
            dimmed = locked,
            nameSize = nameSize,
            modifier = modifier,
            focusFirst = focusFirst,
            onSelect = { onOpen(entry) },
        )
    }
}

/** The List view's grey line under a game's title, and the badge on the right. */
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
