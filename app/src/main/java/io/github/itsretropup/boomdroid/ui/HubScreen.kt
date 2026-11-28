package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.BoxArt
import io.github.itsretropup.boomdroid.ui.components.CrumbBar
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The hub's four sections. LB and RB move between them, like the launcher's tabs. */
private enum class HubTab(val label: String) { Profiles("Profiles"), Mods("Mods"), Saves("Saves"), BoxArt("Box art") }

/**
 * A game's hub, as in the approved "Game hub" mock-up: the cover on the left; on the right the
 * title, a summary line, and three sections.
 *   Profiles  your ways to play it. A plays, X edits. "New profile" is last.
 *   Mods      the mods in this game's own folder, and "Import a file from this device".
 *   Saves     each profile's saved games.
 *
 * The hub only shows things and reports button presses; BoomDroidApp does the work (saving
 * profiles, starting the engine). That keeps this file about layout.
 */
@Composable
fun HubScreen(
    game: KnownGame,
    data: AppData,
    onPlay: (Profile) -> Unit,
    onEdit: (Profile?) -> Unit,
    onImport: () -> Unit,
    onMoveHere: (ModFile) -> Unit,
    onArtChanged: () -> Unit,
    onBack: () -> Unit,
) {
    var tab by remember { mutableStateOf(HubTab.Profiles) }
    val profiles = data.book.forGame(game)
    val mods = data.modsFor(game)
    val iwad = data.iwad(game)
    val (artTop, artBottom) = LibraryCards.colours(game)

    // The saves are read from the folder in the background (produceState runs the block and
    // hands back its result as state). Keyed on the profiles, so they're read again after a game.
    // null until they've been read.
    val saves by produceState<List<Pair<Profile, List<File>>>?>(null, profiles, iwad) {
        value = if (iwad == null) emptyList() else withContext(Dispatchers.IO) {
            profiles.map { profile ->
                profile to profile.saveFolder(data.folder, iwad).listFiles().orEmpty()
                    .filter { it.isFile }
                    .sortedByDescending { it.lastModified() }
            }.filter { it.second.isNotEmpty() }
        }
    }
    var hints by remember { mutableStateOf(emptyList<Hint>()) }
    // True while the keyboard is typing in the box-art search: then B and the shoulder buttons are the box's.
    var typing by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                // The mock-up's glow, from the top right, in the game's colour.
                drawRect(BoomColors.Background)
                drawRect(
                    Brush.radialGradient(
                        0f to lerp(artTop, BoomColors.Background, 0.1f),
                        0.45f to lerp(artTop, BoomColors.Background, 0.7f),
                        1f to BoomColors.Background,
                        center = Offset(size.width * 0.78f, size.height * 0.1f),
                        radius = size.width * 0.75f,
                    ),
                )
            }
            .onPreviewKeyEvent { event ->
                if (typing) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonL1 -> { if (event.type == KeyEventType.KeyDown) tab = HubTab.entries.getOrElse(tab.ordinal - 1) { tab }; true }
                    Key.ButtonR1 -> { if (event.type == KeyEventType.KeyDown) tab = HubTab.entries.getOrElse(tab.ordinal + 1) { tab }; true }
                    Key.ButtonB -> { if (event.type == KeyEventType.KeyUp) onBack(); true }
                    else -> false
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            CrumbBar(listOf(game.title))
            Row(Modifier.weight(1f).padding(start = 56.dp, end = 56.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                Cover(game, artTop, artBottom, data.art[game])
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    BoomText(game.title, size = 56.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
                    TabRow(tab)
                    // key(tab): each section is built fresh when you switch, so its cursor starts on its first item.
                    key(tab) {
                        when (tab) {
                            HubTab.Profiles -> ProfilesSection(profiles, data, onPlay, onEdit) { hints = it }
                            HubTab.Mods -> ModsSection(game, mods, data.looseMods, profiles, onImport, onMoveHere) { hints = it }
                            HubTab.Saves -> SavesSection(saves, onPlay) { hints = it }
                            HubTab.BoxArt -> BoxArtSection(game, data.folder, onArtChanged, { typing = it }) { hints = it }
                        }
                    }
                }
            }
            HintBar(hints + listOf(Hint("LB / RB", "Sections"), Hint("B", "Back")))
        }
    }
}

/** The game's box art on the left of the hub (a name card if it has none). */
@Composable
private fun Cover(game: KnownGame, top: Color, bottom: Color, art: ArtSource?) {
    BoxArt(
        game.title, top, bottom, art,
        Modifier.width(210.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)),
        titleSize = 28.sp,
        maxWidthPx = 520,
    )
}

/** "Profiles  Mods  Saves", the current one white and underlined. */
@Composable
private fun TabRow(current: HubTab) {
    Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
        for (tab in HubTab.entries) {
            val now = tab == current
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BoomText(tab.label, size = 19.sp, weight = FontWeight.SemiBold, color = if (now) BoomColors.Text else BoomColors.TextQuiet)
                Box(Modifier.width(if (now) 40.dp else 0.dp).height(3.dp).background(BoomColors.Text, RoundedCornerShape(2.dp)))
            }
        }
    }
}

// --- Profiles ------------------------------------------------------------------------

@Composable
private fun ProfilesSection(
    profiles: List<Profile>,
    data: AppData,
    onPlay: (Profile) -> Unit,
    onEdit: (Profile?) -> Unit,
    setHints: (List<Hint>) -> Unit,
) {
    // Which card the cursor is on; profiles.size means the "New profile" card.
    var current by remember { mutableIntStateOf(0) }
    var anyFocused by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    val focusedProfile = profiles.getOrNull(current)
    LaunchedEffect(focusedProfile) {
        setHints(
            if (focusedProfile == null) listOf(Hint("A", "New profile"))
            else listOf(Hint("A", "Play"), Hint("X", "Edit")),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            // Room around the cards for the white outline, which is drawn just outside them.
            contentPadding = PaddingValues(8.dp),
        ) {
            itemsIndexed(profiles, key = { _, it -> it.id }) { index, profile ->
                ProfileCard(
                    profile,
                    requester = if (index == 0) first else null,
                    onFocused = { current = index; anyFocused = true },
                    onSelect = { onPlay(profile) },
                    onX = { onEdit(profile) },
                )
            }
            item {
                NewProfileCard(
                    requester = if (profiles.isEmpty()) first else null,
                    onFocused = { current = profiles.size; anyFocused = true },
                    onSelect = { onEdit(null) },
                )
            }
        }
        LoadOrder(focusedProfile, data)
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/** A profile card: engine on top, name and details at the bottom, like the mock-up. */
@Composable
private fun ProfileCard(
    profile: Profile,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    onX: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    val (top, bottom) = LibraryCards.colours(profile.game)
    val modCount = profile.mods.count { it.enabled }
    val details = listOfNotNull(
        if (modCount == 0) "No mods" else LibraryCards.plural(modCount, "mod"),
        profile.lastPlayed.takeIf { it > 0 }?.let { LibraryCards.whenPlayed(it) },
    ).joinToString(" · ")
    Column(
        Modifier
            .width(240.dp)
            .height(150.dp)
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester, onX = onX)
            // The focused card takes on the game's colours, so where the cursor is reads at a glance.
            .background(
                if (focused) Brush.linearGradient(listOf(lerp(top, Color.White, 0.08f), bottom))
                else Brush.linearGradient(listOf(BoomColors.Surface, BoomColors.Surface)),
                RoundedCornerShape(14.dp),
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BoomText(profile.engine.displayName, size = 14.sp, weight = FontWeight.SemiBold, color = BoomColors.TextDim)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BoomText(profile.name, size = 24.sp, weight = FontWeight.ExtraBold)
            BoomText(details, size = 15.sp, color = BoomColors.TextDim)
        }
    }
}

@Composable
private fun NewProfileCard(requester: FocusRequester?, onFocused: () -> Unit, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Column(
        Modifier
            .size(150.dp)
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            .border(2.dp, BoomColors.Text.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoomText("+", size = 30.sp, color = BoomColors.TextDim)
        BoomText("New profile", size = 16.sp, weight = FontWeight.SemiBold, color = BoomColors.TextDim)
    }
}

/** "Load order  1 · brutalv21.pk3  2 · DoomMetalVol5.wad" for the profile under the cursor. */
@Composable
private fun LoadOrder(profile: Profile?, data: AppData) {
    if (profile == null) {
        BoomText("Pick an engine and mods, and give it a name.", size = 15.sp, color = BoomColors.TextDim)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        BoomText("Load order", size = 15.sp, color = BoomColors.TextDim)
        if (profile.mods.isEmpty()) {
            BoomText("None: the game as it shipped", size = 15.sp, color = BoomColors.TextQuiet)
        }
        profile.mods.forEachIndexed { index, ref ->
            val mod = data.modsByPath[ref.path]
            // Dim the ones that won't load: switched off, missing, or not for this engine.
            val note = when {
                mod == null -> " (missing)"
                !ref.enabled -> " (off)"
                mod.problemWith(profile.engine) != null -> " (needs UZDoom)"
                else -> ""
            }
            BoomText(
                "${index + 1} · ${File(ref.path).name}$note",
                Modifier.background(BoomColors.Text.copy(alpha = 0.1f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                size = 15.sp,
                color = if (note.isEmpty()) BoomColors.Text else BoomColors.TextQuiet,
            )
        }
    }
}

// --- Mods ----------------------------------------------------------------------------

/**
 * The mods in this game's own folder (mods/doom2 for Doom II), then any "loose" mods sitting
 * straight in mods/, which A moves into this game's folder, then "Import a file".
 */
@Composable
private fun ModsSection(
    game: KnownGame,
    mods: List<ModFile>,
    loose: List<ModFile>,
    profiles: List<Profile>,
    onImport: () -> Unit,
    onMoveHere: (ModFile) -> Unit,
    setHints: (List<Hint>) -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(8.dp),
    ) {
        if (mods.isEmpty()) {
            item {
                BoomText(
                    "No mods for ${game.title} yet. Copy them into BoomDroid/mods/${game.folder}, or import one.",
                    Modifier.padding(bottom = 6.dp), size = 16.sp, color = BoomColors.TextDim, maxLines = 2,
                )
            }
        }
        itemsIndexed(mods, key = { _, it -> it.path }) { index, mod ->
            val usedBy = profiles.filter { p -> p.mods.any { it.path == mod.path } }.map { it.name }
            ListRow(
                title = mod.name,
                detail = listOfNotNull(
                    mod.type,
                    formatSize(mod.sizeBytes),
                    mod.uzdoomOnly?.let { "needs UZDoom" },
                    if (usedBy.isEmpty()) "not in a profile yet" else "used by ${usedBy.joinToString(", ")}",
                ).joinToString(" · "),
                requester = if (index == 0) first else null,
                onFocused = { anyFocused = true; setHints(emptyList()) },
                onSelect = {},
            )
        }
        if (loose.isNotEmpty()) {
            item(key = "loose-head") {
                BoomText(
                    "Not in a game's folder yet · A moves it into ${game.title}'s",
                    Modifier.padding(top = 10.dp), size = 15.sp, weight = FontWeight.Bold, color = BoomColors.Kicker,
                )
            }
            itemsIndexed(loose, key = { _, it -> "loose-" + it.path }) { index, mod ->
                ListRow(
                    title = mod.name,
                    detail = "${mod.type} · ${formatSize(mod.sizeBytes)} · in BoomDroid/mods",
                    requester = if (mods.isEmpty() && index == 0) first else null,
                    onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Move into ${game.title}"))) },
                    onSelect = { onMoveHere(mod) },
                )
            }
        }
        item(key = "import") {
            ListRow(
                title = "+ Import a file from this device",
                detail = "Copies it into BoomDroid/mods/${game.folder}",
                requester = if (mods.isEmpty() && loose.isEmpty()) first else null,
                dashed = true,
                onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Import"))) },
                onSelect = onImport,
            )
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

// --- Saves ---------------------------------------------------------------------------

/**
 * Every section must always have something the cursor can sit on. If nothing on the screen
 * has the cursor, Android doesn't send button presses to any of it, so even LB, RB and B stop
 * working and the hub looks frozen (Alex found this on an empty Saves section). That's why
 * "No saves yet" is a row you can select, not just text.
 */
@Composable
private fun SavesSection(saves: List<Pair<Profile, List<File>>>?, onPlay: (Profile) -> Unit, setHints: (List<Hint>) -> Unit) {
    if (saves == null) {
        // Still reading the folders (a moment). The cursor is placed once they're in.
        BoomText("Reading saves…", size = 16.sp, color = BoomColors.TextDim)
        return
    }
    LaunchedEffect(saves.isEmpty()) { setHints(if (saves.isEmpty()) emptyList() else listOf(Hint("A", "Play this profile"))) }
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val format = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(8.dp)) {
        if (saves.isEmpty()) {
            item {
                ListRow(
                    title = "No saves yet",
                    detail = "Saves appear here, under their profile, once you save in a game",
                    requester = first,
                    onFocused = { anyFocused = true },
                    onSelect = {},
                )
            }
        }
        saves.forEachIndexed { group, (profile, files) ->
            item(key = "head-${profile.id}") {
                BoomText(
                    "${profile.name} · ${profile.engine.displayName}",
                    Modifier.padding(top = if (group == 0) 0.dp else 10.dp),
                    size = 15.sp, weight = FontWeight.Bold, color = BoomColors.Kicker,
                )
            }
            itemsIndexed(files, key = { _, it -> it.path }) { index, file ->
                ListRow(
                    title = file.name,
                    detail = format.format(Date(file.lastModified())),
                    requester = if (group == 0 && index == 0) first else null,
                    onFocused = { anyFocused = true },
                    onSelect = { onPlay(profile) },
                )
            }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/** One row in the Mods and Saves lists. */
@Composable
internal fun ListRow(
    title: String,
    detail: String,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    dashed: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Column(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 12.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            .then(
                if (dashed) Modifier.border(2.dp, BoomColors.Text.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                else Modifier.background(BoomColors.Surface, RoundedCornerShape(12.dp)),
            )
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        BoomText(title, size = 18.sp, weight = FontWeight.SemiBold)
        BoomText(detail, Modifier.padding(top = 2.dp), size = 14.sp, color = BoomColors.TextDim)
    }
}
