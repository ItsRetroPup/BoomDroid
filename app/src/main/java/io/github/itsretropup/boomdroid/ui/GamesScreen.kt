package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.CatalogRow
import io.github.itsretropup.boomdroid.library.GameCatalog
import io.github.itsretropup.boomdroid.library.GameDownloads
import io.github.itsretropup.boomdroid.library.GameFamily
import io.github.itsretropup.boomdroid.library.GameSource
import io.github.itsretropup.boomdroid.library.GameStatus
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.BoxArt
import io.github.itsretropup.boomdroid.ui.components.CrumbBar
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.FocusRoom
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * WHY THIS FILE EXISTS (milestone G1)
 *
 * The Games screen: every game BoomDroid can play, under the Doom, Build, Wolfenstein and Quake
 * headings, each with its status and what you can do about it. Adding and removing games lives
 * here now, not in the profile wizard (Alex, 2026-12-19).
 *
 * The buttons:
 *   A  the row's main action: "Make a profile" for a game you have, "Download" for a free game
 *      or shareware you don't have (milestone G2), "Import" for any other missing game
 *   X  Remove, on a game you have (asks first; your saves are never touched); Import, on a
 *      game that can be downloaded (in case you already have its files)
 *   Y  switch between every game and only the games you have
 *   B  back to Home
 *
 * What's in the list, and each row's status, comes from library/GameCatalog.kt. This file only
 * draws it, so the rules can be tested without a screen.
 *
 * @param onImport open Android's file picker (Doom-family games are one WAD) or folder picker
 *   (Build, Wolfenstein and Quake games are whole folders) for this game.
 * @param onDownload fetch this row's free game or shareware (see library/GameDownloads.kt).
 * @param onMakeProfile start a new profile with this game already chosen.
 * @param onRemove delete the game's files (the caller asks GameCatalog what exactly).
 */
@Composable
fun GamesScreen(
    data: AppData,
    onImport: (KnownGame) -> Unit,
    onDownload: (GameDownloads.GameDownload) -> Unit,
    onMakeProfile: (KnownGame) -> Unit,
    onRemove: (CatalogRow) -> Unit,
    onBack: () -> Unit,
) {
    var onlyMine by remember { mutableStateOf(false) }
    // The row the remove question is open for (null = none).
    var removing by remember { mutableStateOf<CatalogRow?>(null) }
    // Bumped when the remove question closes, so the list is built again and the cursor comes back.
    var epoch by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val rows = remember(data, onlyMine) { GameCatalog.rows(data.games, onlyMine) }
    val ready = remember(data) { GameCatalog.rows(data.games, onlyMine = true).size }
    var focusedRow by remember { mutableStateOf<CatalogRow?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .background(BoomColors.Background)
            // Y and B work wherever the cursor is, so they're caught here before the row sees them.
            .onPreviewKeyEvent { event ->
                if (removing != null) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonY -> { if (event.type == KeyEventType.KeyUp) { onlyMine = !onlyMine; epoch++ }; true }
                    Key.ButtonB -> { if (event.type == KeyEventType.KeyUp) onBack(); true }
                    else -> false
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            CrumbBar(listOf("Games"))
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 56.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    BoomText("Games", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
                    BoomText(
                        "$ready ready · " + if (onlyMine) "showing only your games" else "showing every game BoomDroid plays",
                        Modifier.padding(bottom = 8.dp), size = 17.sp, color = BoomColors.TextDim,
                    )
                }
                if (rows.isEmpty()) {
                    BoomText("You haven't added any games yet. Press Y to see every game BoomDroid plays.", Modifier.padding(top = 24.dp), color = BoomColors.TextDim)
                }
                // key(epoch): a fresh list (and a fresh cursor) after the filter changes or a removal.
                androidx.compose.runtime.key(epoch) {
                    GameList(rows, data, onFocused = { focusedRow = it }, onSelect = { row ->
                        val download = GameDownloads.forRow(row.entry.id)
                        when {
                            row.status == GameStatus.READY -> onMakeProfile(row.entry.game)
                            download != null -> onDownload(download)
                            else -> onImport(row.entry.game)
                        }
                    }, onRemove = { removing = it }, onImport = { onImport(it.entry.game) })
                }
            }
            HintBar(hintsFor(focusedRow, onlyMine))
        }
        removing?.let { row ->
            RemoveQuestion(
                row, data,
                onConfirm = { onRemove(row); removing = null; epoch++ },
                onClose = { removing = null; epoch++ },
            )
        }
    }
}

/** The hint bar changes with the row under the cursor: Remove only shows on a game you have. */
private fun hintsFor(row: CatalogRow?, onlyMine: Boolean): List<Hint> = buildList {
    when {
        row == null -> {}
        row.status == GameStatus.READY -> { add(Hint("A", "Make a profile")); add(Hint("X", "Remove")) }
        GameDownloads.forRow(row.entry.id) != null -> { add(Hint("A", "Download")); add(Hint("X", "Import")) }
        else -> add(Hint("A", "Import"))
    }
    add(Hint("Y", if (onlyMine) "Every game" else "Only my games"))
    add(Hint("B", "Back"))
}

@Composable
private fun GameList(
    rows: List<CatalogRow>,
    data: AppData,
    onFocused: (CatalogRow) -> Unit,
    onSelect: (CatalogRow) -> Unit,
    onRemove: (CatalogRow) -> Unit,
    onImport: (CatalogRow) -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val groups = GameFamily.entries
        .map { family -> family to rows.filter { it.entry.game.family == family } }
        .filter { it.second.isNotEmpty() }
    val firstId = groups.firstOrNull()?.second?.firstOrNull()?.entry?.id
    LazyColumn(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = FocusRoom, vertical = 16.dp),
    ) {
        for ((family, inFamily) in groups) {
            item(key = "heading-${family.name}") {
                BoomText(
                    family.heading.uppercase(), Modifier.padding(top = 10.dp),
                    size = 14.sp, weight = FontWeight.Bold, color = BoomColors.TextQuiet, letterSpacing = 0.14.em,
                )
            }
            items(inFamily, key = { it.entry.id }) { row ->
                GameRow(
                    row, data,
                    requester = if (row.entry.id == firstId) first else null,
                    onFocused = { anyFocused = true; onFocused(row) },
                    onSelect = { onSelect(row) },
                    onX = when {
                        row.status == GameStatus.READY -> ({ onRemove(row) })
                        GameDownloads.forRow(row.entry.id) != null -> ({ onImport(row) })
                        else -> null
                    },
                )
            }
        }
    }
    if (firstId != null) FocusOnStart(first, key = Unit) { anyFocused }
}

/**
 * One game: a small cover on the left, the name and what file to look for, then its status
 * and the action A takes on the right (so a touch user sees it too: tapping the row does it).
 */
@Composable
private fun GameRow(
    row: CatalogRow,
    data: AppData,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    onX: (() -> Unit)?,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    val entry = row.entry
    val (top, bottom) = LibraryCards.colours(entry.game)
    Row(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 12.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester, onX = onX)
            .background(BoomColors.Surface, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 2:3 like every cover in BoomDroid. Only games you have can have art (it's found next to the game).
        // Without art, the full name is far too long for a 44 dp tile (it broke as "TN / T:"),
        // so the tile shows short initials in the game's colours instead.
        val art = if (row.status == GameStatus.READY) data.art[entry.game] else null
        val tile = Modifier.width(44.dp).height(66.dp).clip(RoundedCornerShape(6.dp))
        if (art != null) {
            BoxArt(entry.title, top, bottom, art = art, modifier = tile, titleSize = 8.sp, maxWidthPx = 120)
        } else {
            Box(tile.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(top, bottom))), contentAlignment = Alignment.Center) {
                BoomText(initials(entry.title), size = 15.sp, weight = FontWeight.ExtraBold)
            }
        }
        Column(Modifier.weight(1f)) {
            BoomText(entry.title, size = 19.sp, weight = FontWeight.SemiBold)
            BoomText(detailLine(row), Modifier.padding(top = 2.dp), size = 14.sp, color = BoomColors.TextDim)
        }
        StatusPill(row.status)
        val action = when {
            row.status == GameStatus.READY -> "Make a profile"
            GameDownloads.forRow(entry.id) != null -> "Download"
            else -> "Import"
        }
        ActionPill(action, strong = focused)
    }
}

/**
 * Up to three letters for a game's tile: the first letter of each word ("Duke Nukem 3D" = DN3),
 * or the first two letters of a one-word name ("Plutonia" = PL). Punctuation is ignored.
 */
internal fun initials(title: String): String {
    // Little joining words like "of" and "the" are skipped, so "Dimension of the Past" is DP,
    // not DOT (which it would share with "Dimension of the Machine").
    val small = setOf("of", "the", "a", "an", "and")
    val all = title.split(' ', '-', ':', '·').map { w -> w.filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
    val words = all.filter { it.lowercase() !in small }.ifEmpty { all }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> words.take(3).joinToString("") { it.take(1) }.uppercase()
    }
}

/**
 * A download's size for the detail line, rounded to the nearest MB. Under 1 MB it's shown in KB
 * instead, so the 676 KB Wolfenstein 3D shareware doesn't say "0 MB".
 */
internal fun downloadSize(bytes: Long): String =
    if (bytes < 1_000_000) "${(bytes + 500) / 1000} KB" else "${(bytes + 500_000) / 1_000_000} MB"

/**
 * The small line under the name. For a game you have: where it is. Otherwise: its tagline, the
 * file to look for, and for a free game or shareware a note that it costs nothing.
 */
private fun detailLine(row: CatalogRow): String {
    val entry = row.entry
    row.found?.let { return "${entry.detail} · ${it.file.parentFile?.name}/${it.file.name}" }
    val free = when (entry.source) {
        GameSource.FREE -> " · Free"
        GameSource.SHAREWARE -> " · Free to try"
        GameSource.BUY -> ""
    }
    val needs = entry.game.requires?.takeIf { row.status == GameStatus.NEEDS_BASE }?.let { " · Needs ${it.title}" } ?: ""
    GameDownloads.forRow(entry.id)?.let { return "${entry.detail} · Free download, ${downloadSize(it.bytes)}" }
    return "Look for ${entry.fileHint}$free$needs"
}

@Composable
private fun StatusPill(status: GameStatus) {
    val (label, colour) = when (status) {
        GameStatus.READY -> "Ready" to Color(0xFF3FB86B)
        GameStatus.MISSING -> "Missing" to BoomColors.TextQuiet
        GameStatus.NEEDS_BASE -> "Needs main game" to Color(0xFFE0A23A)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).background(colour, RoundedCornerShape(5.dp)))
        BoomText(label, size = 15.sp, weight = FontWeight.SemiBold, color = colour)
    }
}

/** The action A takes, as a pill. White when the row has the cursor, so the eye finds it. */
@Composable
private fun ActionPill(label: String, strong: Boolean) {
    BoomText(
        label,
        Modifier
            .width(170.dp)
            .background(if (strong) BoomColors.Text else BoomColors.Surface, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        size = 15.sp, weight = FontWeight.Bold,
        color = if (strong) BoomColors.OnWhite else BoomColors.Text,
        align = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/**
 * "Remove Duke Nukem 3D?" Says exactly what will be deleted, and which other games go with
 * it (a Build game's folder often holds its add-ons too). Your saves and profiles stay. Like
 * profile Delete, it needs A twice: game files can be big to copy in again.
 */
@Composable
private fun RemoveQuestion(row: CatalogRow, data: AppData, onConfirm: () -> Unit, onClose: () -> Unit) {
    val found = row.found
    if (found == null) {
        // Only games you have can be removed. Closing is a side effect, so it runs in an effect,
        // never in the middle of drawing.
        androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
        return
    }
    val target = GameCatalog.removalTarget(java.io.File(data.folder, "iwads"), found.file)
    val others = target?.let { GameCatalog.alsoRemoved(it, found.game, data.games) }.orEmpty()
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.ButtonB) {
                    if (event.type == KeyEventType.KeyUp) onClose()
                    true
                } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(700.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BoomText("Remove ${row.entry.title}?", size = 40.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em, maxLines = 2)
            if (target == null) {
                BoomText("This game isn't inside your BoomDroid folder's iwads/, so BoomDroid won't delete it.", color = BoomColors.TextDim, maxLines = 3)
            } else {
                BoomText("Deletes iwads/${target.name}${if (target.isDirectory) "/ and everything in it" else ""}.", color = BoomColors.TextDim, maxLines = 3)
                if (others.isNotEmpty()) {
                    BoomText("This also removes: " + others.joinToString(", ") { it.title }, color = Color(0xFFE0A23A), maxLines = 3)
                }
                BoomText("Your profiles and saves stay. Import the game again and they work as before.", color = BoomColors.TextDim, maxLines = 2)
                ListRow(
                    title = if (confirm) "Press A again to remove" else "Remove",
                    detail = "Can't be undone",
                    requester = first, onFocused = { anyFocused = true },
                    onSelect = { if (confirm) onConfirm() else confirm = true },
                )
            }
            ListRow(title = "Keep it", detail = "Back to the list", requester = if (target == null) first else null, onFocused = { anyFocused = true; confirm = false }, onSelect = onClose)
        }
        HintBar(listOf(Hint("A", "Choose"), Hint("B", "Back")), Modifier.align(Alignment.BottomCenter))
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}
