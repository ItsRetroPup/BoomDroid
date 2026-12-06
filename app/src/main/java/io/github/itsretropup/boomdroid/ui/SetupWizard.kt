package io.github.itsretropup.boomdroid.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.GameFamily
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Library
import io.github.itsretropup.boomdroid.library.StorageAccess
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.ui.components.BoomLogo
import io.github.itsretropup.boomdroid.ui.components.LogoSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The wizard's five steps, in order. Their labels are the pills along the top. */
private enum class Step(val label: String) { Welcome("Welcome"), Access("File access"), Folder("Folder"), Art("Box art"), Scan("Scan") }

/**
 * The first-run setup wizard, as in the approved "Setup" mock-up:
 *   1. Welcome     the logo and one line about BoomDroid
 *   2. File access switch on "All files access" (the engines open files by path)
 *   3. Folder      where the BoomDroid folder lives: internal storage, SD card, or any folder
 *   4. Box art     an optional SteamGridDB key, so covers can be fetched (can be skipped)
 *   5. Scan        create the folders, find your games
 *
 * A goes forward, B goes back a step. [onDone] is called after the scan, and BoomDroidApp
 * then shows the tabs. Steps are kept in one `step` value; changing it swaps what's shown.
 */
@Composable
fun SetupWizard(onDone: () -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(Step.Welcome) }
    var granted by remember { mutableStateOf(StorageAccess.granted(context)) }
    // True while the folder browser is open on the Folder step. It handles B itself then.
    var browsing by remember { mutableStateOf(false) }
    // True while the keyboard is typing the SteamGridDB key: then B belongs to the text box.
    var typing by remember { mutableStateOf(false) }

    // When you come back from Android's Settings page, check the permission again. A
    // lifecycle observer is told when the screen is paused and resumed; ON_RESUME is "back".
    val lifecycle = (context as ComponentActivity).lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = StorageAccess.granted(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // As soon as access is given on the File access step, move on by ourselves.
    LaunchedEffect(granted, step) { if (granted && step == Step.Access) step = Step.Folder }

    // Android 10's pop-up. rememberLauncherForActivityResult asks Android, and calls us back
    // with the answer.
    val askLegacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = StorageAccess.granted(context)
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                // The fiery glow from the top of the mock-up.
                drawRect(BoomColors.Background)
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFF5A240C), 0.5f to Color(0xFF24100A), 1f to BoomColors.Background,
                        center = Offset(size.width / 2, 0f), radius = size.width * 0.7f,
                    ),
                )
            }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.ButtonB && event.type == KeyEventType.KeyUp && !browsing && !typing && step != Step.Welcome && step != Step.Scan) {
                    step = Step.entries[step.ordinal - 1]
                    true
                } else {
                    false
                }
            },
    ) {
        Column(Modifier.fillMaxSize().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoomLogo(height = if (step == Step.Welcome) LogoSize.WizardWelcome else LogoSize.Wizard)
            StepPills(step, Modifier.padding(top = 22.dp))
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 26.dp), contentAlignment = Alignment.TopCenter) {
                // key(step): a fresh copy of the step each time, so its cursor starts on its button.
                androidx.compose.runtime.key(step) {
                    when (step) {
                        Step.Welcome -> WelcomeStep { step = if (granted) Step.Folder else Step.Access }
                        Step.Access -> AccessStep {
                            if (StorageAccess.usesSettingsPage) StorageAccess.openSettings(context)
                            else askLegacy.launch(StorageAccess.LEGACY_PERMISSIONS)
                        }
                        Step.Folder -> FolderStep(browsing, onBrowse = { browsing = it }) { browsing = false; step = Step.Art }
                        Step.Art -> ArtStep(onTyping = { typing = it }) { step = Step.Scan }
                        Step.Scan -> ScanStep(onDone)
                    }
                }
            }
            HintBar(
                when (step) {
                    Step.Welcome -> listOf(Hint("A", "Get started"))
                    Step.Access -> listOf(Hint("A", "Allow"), Hint("B", "Back"))
                    Step.Folder -> if (browsing) listOf(Hint("A", "Select"), Hint("B", "Up a level"))
                        else listOf(Hint("A", "Use this folder"), Hint("B", "Back"))
                    Step.Art -> if (typing) listOf(Hint("Done", "Finish typing")) else listOf(Hint("A", "Choose"), Hint("B", "Back"))
                    Step.Scan -> listOf(Hint("A", "Start playing"))
                },
            )
        }
    }
}

/** "✓ Welcome  ✓ File access  3 · Folder  4 · Scan": where you are in the wizard. */
@Composable
private fun StepPills(current: Step, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (step in Step.entries) {
            val done = step.ordinal < current.ordinal
            val now = step == current
            BoomText(
                if (done) "✓ ${step.label}" else "${step.ordinal + 1} · ${step.label}",
                Modifier
                    .background(
                        when { now -> BoomColors.Text; done -> BoomColors.Surface; else -> Color.Transparent },
                        RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                size = 15.sp,
                weight = FontWeight.SemiBold,
                color = when { now -> BoomColors.OnWhite; done -> BoomColors.TextDim; else -> BoomColors.TextQuiet },
            )
        }
    }
}

@Composable
private fun Title(text: String, line: String) {
    BoomText(text, size = 40.sp, weight = FontWeight.ExtraBold, maxLines = 2)
    BoomText(line, Modifier.padding(top = 10.dp).width(820.dp), size = 18.sp, color = BoomColors.TextDim, maxLines = 3, align = TextAlign.Center)
}

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Title("Doom on your handheld", "Your games and mods in one place, ready to play from the couch with a controller.")
        WizardButton("Get started", Modifier.padding(top = 34.dp), onNext)
    }
}

@Composable
private fun AccessStep(onAllow: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Title(
            "Allow file access",
            "The game engines read your games and mods straight from the BoomDroid folder, like on a PC. " +
                if (StorageAccess.usesSettingsPage) "Android will open a page: switch on \"Allow access to manage all files\", then come back."
                else "Android will ask you to allow access to files.",
        )
        WizardButton("Allow", Modifier.padding(top = 34.dp), onAllow)
    }
}

/**
 * The cards side by side: internal storage, the SD card (when there is one), and "Somewhere
 * else", which opens the [FolderBrowser] so you can pick any folder. The cursor starts on
 * internal storage, marked "Recommended" because it loads fastest.
 *
 * [browsing] is kept by the wizard, not here, because the wizard's B button must know about
 * it: while browsing, B means "up a level" rather than "back a step".
 */
@Composable
private fun FolderStep(browsing: Boolean, onBrowse: (Boolean) -> Unit, onChosen: () -> Unit) {
    val context = LocalContext.current
    if (browsing) {
        FolderBrowser(
            "Choose your BoomDroid folder",
            onPick = { folder ->
                if (DataFolder.choose(context, folder)) { onChosen(); null }
                else "Couldn't create folders in ${folder.path}. Try another folder."
            },
            onCancel = { onBrowse(false) },
        )
        return
    }
    val places = remember { DataFolder.places(context) }
    var error by remember { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Title("Where should your BoomDroid folder live?", "Games, mods, saves and box art all go in this one folder. You can copy files into it from a computer.")
        Row(Modifier.padding(top = 34.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            places.forEachIndexed { index, place ->
                FolderCard(
                    title = place.name,
                    lines = listOf(
                        place.folder.path,
                        "${formatSize(place.freeBytes)} free · " + if (place.removable) "easy to swap between devices" else "fastest loading",
                    ),
                    recommended = index == 0,
                    requester = if (index == 0) first else null,
                    onFocused = { anyFocused = true },
                ) {
                    if (DataFolder.choose(context, place.folder)) onChosen()
                    else error = "Couldn't create ${place.folder.path}. Is the card full or read-only?"
                }
            }
            FolderCard(
                title = "Somewhere else",
                lines = listOf("Pick any folder on internal storage or the SD card", "Handy if you already keep your WADs somewhere"),
                recommended = false,
                requester = null,
                onFocused = { anyFocused = true },
            ) { onBrowse(true) }
        }
        Row(Modifier.padding(top = 30.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BoomText("We'll create", size = 15.sp, color = BoomColors.TextDim)
            for (name in DataFolder.SUBFOLDERS) {
                BoomText(
                    "$name/",
                    Modifier.background(BoomColors.Surface, RoundedCornerShape(12.dp)).padding(horizontal = 11.dp, vertical = 5.dp),
                    size = 15.sp,
                )
            }
        }
        error?.let { BoomText(it, Modifier.padding(top = 16.dp), size = 16.sp, color = BoomColors.Kicker) }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/** One choice on the Folder step. The recommended one gets the orange fill and a badge. */
@Composable
private fun FolderCard(
    title: String,
    lines: List<String>,
    recommended: Boolean,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Column(
        Modifier
            .width(370.dp)
            .focusOutline(outline, corner = 16.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            .background(
                if (recommended) Brush.linearGradient(listOf(Color(0xE6A3360C), Color(0xE64A1406)))
                else Brush.linearGradient(listOf(BoomColors.Surface, BoomColors.Surface)),
                RoundedCornerShape(16.dp),
            )
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BoomText(title, size = 24.sp, weight = FontWeight.ExtraBold)
            if (recommended) {
                BoomText(
                    "Recommended",
                    Modifier.background(BoomColors.Text, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                    size = 13.sp, weight = FontWeight.Bold, color = BoomColors.OnWhite,
                )
            }
        }
        for (line in lines) BoomText(line, size = 15.sp, color = BoomColors.TextDim, maxLines = 2)
    }
}

/**
 * Optional: paste a SteamGridDB key so BoomDroid can fetch box art. The key is saved as you type
 * (like in Settings), so there's nothing to confirm: "Continue" just moves on, and leaving the
 * box empty is fine. The Scan step after this starts the downloads on its own once the launcher
 * opens, because the launcher fetches covers whenever it has a key and a game without one.
 */
@Composable
private fun ArtStep(onTyping: (Boolean) -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf(SteamGridDb.savedKey(context)) }
    val first = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.width(860.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Title(
            "Box art (optional)",
            "BoomDroid can fetch covers from steamgriddb.com. Make a free account, open Preferences, then API, and paste your key here. You can skip this and add it later in Settings.",
        )
        TextOption(
            "SteamGridDB key", apiKey, secret = true,
            placeholder = "Leave empty to skip",
            onChange = { apiKey = it.trim(); SteamGridDb.saveKey(context, apiKey) },
            onTyping = onTyping,
            onFocused = { focused = true },
            requester = first,
        )
        WizardButton(if (apiKey.isBlank()) "Skip" else "Continue", Modifier.padding(top = 14.dp), onNext)
    }
    FocusOnStart(first, key = Unit) { focused }
}

/**
 * Creates nothing new itself (the Folder step made the folders); it runs the library scan,
 * which finds your games, then lists what it found. BoomDroid ships no games, so on a fresh
 * folder it finds none and says where to put them.
 */
@Composable
private fun ScanStep(onDone: () -> Unit) {
    val context = LocalContext.current
    var found by remember { mutableStateOf<List<FoundGame>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val folder = DataFolder.get(context) ?: return@LaunchedEffect
        // Off the main thread: the scan reads files, and a big folder takes a moment.
        runCatching { withContext(Dispatchers.IO) { Library.scan(folder) } }
            .onSuccess { found = it }
            .onFailure { failed = it.message ?: "Scan failed" }
    }
    val games = found
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            failed != null -> Title("Something went wrong", failed!!)
            games == null -> Title("Getting things ready…", "Looking for games in your folder.")
            else -> {
                Title(
                    when (games.size) { 0 -> "No games yet"; 1 -> "Found 1 game"; else -> "Found ${games.size} games" },
                    if (games.isEmpty()) "Copy your game files (doom2.wad, heretic.wad and so on, free ones like freedoom2.wad, or a whole game folder such as Blood, Wolfenstein 3D or Quake) into ${DataFolder.get(context)?.path}/iwads and they'll appear next time you open BoomDroid."
                    else "More can go in ${DataFolder.get(context)?.path}/iwads at any time.",
                )
                Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Doom games you don't have show as a to-do list; Build games only once found
                    // (there are many, and most people have a few).
                    for (game in KnownGame.entries.filter { it.family == GameFamily.DOOM || games.any { found -> found.game == it } }) {
                        val have = games.any { it.game == game }
                        BoomText(
                            (if (have) "✓  " else "·  ") + game.title,
                            size = 18.sp,
                            weight = if (have) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (have) BoomColors.Text else BoomColors.TextQuiet,
                        )
                    }
                }
                WizardButton(if (games.isEmpty()) "Continue" else "Start playing", Modifier.padding(top = 26.dp), onDone)
            }
        }
    }
}

/** The wizard's one big button per step: white when the cursor is on it, like the hero's Play. */
@Composable
private fun WizardButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    BoomText(
        label,
        modifier
            .selectable(onFocusChange = { focused = it }, onSelect = onClick, focusRequester = requester)
            .background(if (focused) BoomColors.Text else BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 34.dp, vertical = 14.dp),
        size = 21.sp,
        weight = FontWeight.Bold,
        color = if (focused) BoomColors.OnWhite else BoomColors.Text,
    )
    FocusOnStart(requester, key = Unit) { focused }
}
