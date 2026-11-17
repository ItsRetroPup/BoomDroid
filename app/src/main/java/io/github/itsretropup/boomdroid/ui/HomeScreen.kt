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
import io.github.itsretropup.boomdroid.library.GameFamily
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
 *   DOOM       the games you have, as a list, cards or a grid (chosen in Settings)
 *   BUILD      ...                     [+ Add games]
 *
 * Only games you can play are here. The ones you don't have yet live behind "Add games", so
 * a fresh install shows two Freedoom tiles and one way to add more, not a dozen locked tiles.
 * Settings is the gear at the top, or the Start button.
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
    onEditPinned: (Profile) -> Unit,
    onUnpin: (Profile) -> Unit,
    onAddGames: () -> Unit,
) {
    // Each scrolling list's position, kept here so we can scroll it ourselves.
    val page = rememberLazyListState()
    val pinsRow = rememberLazyListState()
    // One sideways row of cards per family ("Doom", "Build"), each remembering its own scroll.
    // associateWith makes a map: DOOM -> its row's state, BUILD -> its row's state.
    val cardsRows = GameFamily.entries.associateWith { rememberLazyListState() }
    // While the app starts, keep every list at its start until the player presses something,
    // so the first tile is on screen (and built) to take the cursor (see `selectable`).
    val openedAt = LocalScreenOpenedAt.current ?: 0L
    LaunchedEffect(Unit) {
        PlayerInput.log("home: opened with ${entries.size} games, ${pinned.size} pinned, view $view")
        repeat(30) {
            if (PlayerInput.lastPressAt > openedAt) return@LaunchedEffect
            for (list in listOf(page, pinsRow) + cardsRows.values) {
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
                                nameSize = 24.sp,
                                modifier = Modifier.size(width = 240.dp, height = 120.dp),
                                focusFirst = index == 0,
                                actionLabel = "Play",
                                extra = mapOf(
                                    PadButton.X to PadAction("Edit") { onEditPinned(profile) },
                                    PadButton.Y to PadAction("Unpin") { onUnpin(profile) },
                                ),
                                onSelect = { onPlayPinned(profile) },
                            )
                        }
                    }
                }
            }
        }

        // The games, under one heading per family: "Doom" (Doom, Heretic, Hexen...), then
        // "Build" (Duke Nukem 3D, Blood, Shadow Warrior...). groupBy keeps the order the games
        // come in, and they come in KnownGame's order, Doom family first.
        // Only the games you have; the rest wait behind "Add games".
        val families = entries.filter { it.state !is EntryState.Locked }.groupBy { it.game.family }
        // Put the cursor on the first game, unless there are pins (then the first pin has it).
        val focusGames = pinned.isEmpty()
        families.entries.forEachIndexed { familyIndex, (family, games) ->
            val firstFamily = focusGames && familyIndex == 0
            // The "Add games" tile goes at the end of the last row.
            val addHere = familyIndex == families.size - 1
            item(key = "label-${family.name}") { SectionLabel(family.heading) }
            when (view) {
                LibraryView.LIST -> {
                    itemsIndexed(games, key = { _, e -> e.game.name }) { index, entry ->
                        WithAccent(accentFor(accent, entry.game)) {
                            ListCard(
                                title = entry.game.title,
                                picture = rememberArt(entry),
                                subtitle = describe(entry, profiles.count { it.game == entry.game }),
                                badge = if (entry.state == EntryState.Bundled) "Free" else null,
                                focusFirst = firstFamily && index == 0,
                                actionLabel = "Open",
                                onSelect = { onOpen(entry) },
                            )
                        }
                    }
                    if (addHere) item(key = "add-games") {
                        ListCard(
                            title = "Add games",
                            subtitle = "Doom, Heretic, Duke Nukem 3D, Blood and more, from your own files",
                            onSelect = onAddGames,
                        )
                    }
                }

                LibraryView.CARDS -> item(key = "cards-${family.name}") {
                    LazyRow(
                        state = cardsRows.getValue(family),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(games, key = { _, e -> e.game.name }) { index, entry ->
                            GameEntryTile(
                                entry, profiles, accent,
                                modifier = Modifier.size(width = 240.dp, height = 210.dp),
                                nameSize = 34.sp,
                                focusFirst = firstFamily && index == 0,
                                onOpen = onOpen,
                            )
                        }
                        if (addHere) item(key = "add-games") {
                            AddGamesTile(Modifier.size(width = 240.dp, height = 210.dp), onAddGames)
                        }
                    }
                }

                LibraryView.GRID -> item(key = "grid-${family.name}") {
                    // BoxWithConstraints tells us how wide the page is, so we can fit as many
                    // columns as there's room for (at least 2), each tile about 180 dp wide.
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = maxOf(2, (maxWidth / 190.dp).toInt())
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // The games, plus null for the "Add games" tile in the last family.
                            val cells: List<LibraryEntry?> = if (addHere) games + null else games
                            // chunked(3) turns [a, b, c, d, e] into [[a, b, c], [d, e]]: one list per row.
                            cells.chunked(columns).forEachIndexed { row, rowEntries ->
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    rowEntries.forEachIndexed { col, entry ->
                                        val cell = Modifier.weight(1f).height(120.dp)
                                        if (entry == null) AddGamesTile(cell, onAddGames)
                                        else GameEntryTile(
                                            entry, profiles, accent,
                                            modifier = cell,
                                            nameSize = 24.sp,
                                            focusFirst = firstFamily && row == 0 && col == 0,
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
                locked -> lockedHint(entry.game)
                count == 0 -> engineName(entry.game.engine)
                count == 1 -> "1 profile"
                else -> "$count profiles"
            },
            // Badges only for news: Freedoom is free, a locked game is locked. "Ready" isn't news.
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

/** The List view's grey line under a game's title. */
private fun describe(entry: LibraryEntry, profileCount: Int): String {
    val profiles = when (profileCount) {
        0 -> ""
        1 -> " · 1 profile"
        else -> " · $profileCount profiles"
    }
    return when (val state = entry.state) {
        EntryState.Bundled -> engineName(entry.game.engine) + profiles
        is EntryState.Ready -> state.file.displayName + profiles
        EntryState.Locked -> lockedHint(entry.game)
    }
}

/**
 * The last tile on the home page: a dashed outline with a +, leading to the games you can add.
 * Quieter than a game tile on purpose, so your games stay the stars.
 */
@Composable
private fun AddGamesTile(modifier: Modifier, onAddGames: () -> Unit) {
    GameTile(
        name = "+",
        over = "Add games",
        footer = "Doom, Heretic, Blood and more",
        dimmed = true,
        nameSize = 30.sp,
        modifier = modifier,
        onSelect = onAddGames,
    )
}
