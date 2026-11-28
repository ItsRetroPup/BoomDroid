package io.github.itsretropup.boomdroid.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.Importer
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.ProfileBook
import io.github.itsretropup.boomdroid.library.ProfileStore
import io.github.itsretropup.boomdroid.library.StorageAccess
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.Toast
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.TopBar
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Which screen is showing. A sealed class is a closed list of kinds, like an enum, except each
 * kind can carry its own information: a hub knows its game, the profile form knows which profile.
 * [from] remembers which tab you came from, so B takes you back to it.
 */
private sealed class Screen {
    data object Launcher : Screen()
    data object Settings : Screen()
    data class Hub(val game: KnownGame, val from: Tab) : Screen()
    /** [profileId] null = a new profile. */
    data class Editor(val game: KnownGame, val profileId: String?, val from: Tab) : Screen()
}

/**
 * The whole app: the setup wizard the first time, then the launcher, the hubs, the profile
 * form and Settings.
 *
 * It owns the things every screen shares:
 *  - [AppData]: the games, mods and profiles, read again each time BoomDroid comes to the front,
 *  - which screen and tab are showing,
 *  - changes to profiles, which it saves to profiles.json straight away,
 *  - the file picker for "Import a file", and the toast.
 */
@Composable
fun BoomDroidApp() {
    val context = LocalContext.current
    // Set up = a BoomDroid folder is chosen and we may read it. Otherwise: the setup wizard.
    // (If you take file access away later in Android's settings, the wizard comes back.)
    var setUp by remember { mutableStateOf(DataFolder.get(context) != null && StorageAccess.granted(context)) }
    if (!setUp) {
        SetupWizard(onDone = { setUp = true })
        return
    }
    // The folder is kept as state, so changing it in Settings rebuilds everything for the new one.
    var folder by remember { mutableStateOf(DataFolder.get(context)) }
    val here = folder ?: return
    var screen by remember { mutableStateOf<Screen>(Screen.Launcher) }
    var tab by remember { mutableStateOf(Tab.Home) }
    val toast = remember { ToastState() }
    val scope = rememberCoroutineScope()

    // The scan. It runs again every time BoomDroid comes back to the front ("resumed"), so
    // files you copied over USB, or the save you just made, are picked up straight away.
    var data by remember { mutableStateOf<AppData?>(null) }
    var scans by remember { mutableIntStateOf(0) }
    val lifecycle = (context as ComponentActivity).lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!StorageAccess.granted(context)) setUp = false else scans++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // Keyed on the folder as well: a new folder from Settings means a fresh scan.
    LaunchedEffect(scans, here) {
        if (scans == 0) return@LaunchedEffect
        runCatching { withContext(Dispatchers.IO) { AppData.load(context, here) } }
            .onSuccess { data = it }
            .onFailure { toast.show("Couldn't read your BoomDroid folder: ${it.message}") }
    }

    /**
     * Changes the profiles and saves them. profiles.json is a few kilobytes, so writing it
     * right here on the main thread takes well under a millisecond.
     */
    fun change(edit: (ProfileBook) -> ProfileBook) {
        val now = data ?: return
        val book = edit(now.book)
        data = now.copy(book = book)
        runCatching { ProfileStore.save(here, book) }.onFailure { toast.show("Couldn't save your profiles: ${it.message}") }
    }

    // "Import a file from this device": Android's file picker. When you've picked, the files
    // are copied into the BoomDroid folder in the background, then everything is scanned again.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        toast.show("Copying ${LibraryCards.plural(uris.size, "file")}…")
        scope.launch {
            val outcomes = withContext(Dispatchers.IO) { Importer.copyIn(context, uris, here) }
            val copied = outcomes.mapNotNull { it.copiedTo }
            toast.show(
                outcomes.firstNotNullOfOrNull { it.message }
                    ?: if (copied.size == 1) "Added ${copied[0].name} to ${copied[0].parentFile?.name}/" else "Added ${copied.size} files",
            )
            scans++
        }
    }
    // "*/*": any kind of file. Android doesn't know what a .pk3 is, so we can't ask for "mods only".
    val importFiles = { picker.launch(arrayOf("*/*")) }

    val current = data
    if (screen == Screen.Settings) {
        SettingsScreen(onFolderChanged = { folder = it }, onClose = { screen = Screen.Launcher })
        return
    }
    // Until the first scan finishes (a moment), show just the background.
    if (current == null) {
        Box(Modifier.fillMaxSize().background(BoomColors.Background))
        return
    }
    val play = rememberPlay(toast, current) { started ->
        change { book -> book.update(started.id) { it.copy(lastPlayed = System.currentTimeMillis()) } }
    }

    Box(Modifier.fillMaxSize()) {
        when (val now = screen) {
            Screen.Launcher, Screen.Settings -> Launcher(
                current, tab,
                onTab = { tab = it },
                onPlay = { pin -> current.book.profiles.firstOrNull { it.id == pin.profileId }?.let(play) },
                onOpenHub = { game -> screen = Screen.Hub(game, tab) },
                onUnpin = { pin ->
                    change { book -> book.update(pin.profileId) { it.copy(pinned = false) } }
                    toast.show("Unpinned ${pin.name}. Pin it again with Y in the ${pin.game} hub.")
                },
                onAddGame = importFiles,
                onOpenSettings = { screen = Screen.Settings },
            )
            is Screen.Hub -> HubScreen(
                now.game, current,
                onPlay = play,
                onEdit = { profile -> screen = Screen.Editor(now.game, profile?.id, now.from) },
                onTogglePin = { profile ->
                    change { book -> book.update(profile.id) { it.copy(pinned = !it.pinned) } }
                    toast.show(if (profile.pinned) "Unpinned ${profile.name}" else "Pinned ${profile.name} to Home")
                },
                onImport = importFiles,
                onBack = { tab = now.from; screen = Screen.Launcher },
            )
            is Screen.Editor -> {
                val back = { screen = Screen.Hub(now.game, now.from) }
                ProfileEditor(
                    now.game,
                    original = current.book.profiles.firstOrNull { it.id == now.profileId },
                    data = current,
                    toast = toast,
                    onSave = { profile ->
                        change { it.put(profile) }
                        toast.show("Saved ${profile.name}")
                        back()
                    },
                    onDuplicate = { profile ->
                        val copy = profile.duplicate()
                        change { it.put(copy) }
                        toast.show("Made ${copy.name}")
                        back()
                    },
                    onDelete = { profile ->
                        change { it.remove(profile.id) }
                        toast.show("Deleted ${profile.name}")
                        back()
                    },
                    onImport = importFiles,
                    onBack = back,
                )
            }
        }
        Toast(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
}

/**
 * The launcher itself: background, top bar, the current tab and the hint bar.
 * LB and RB change the tab, B goes back to Home, Start opens Settings.
 */
@Composable
private fun Launcher(
    data: AppData,
    tab: Tab,
    onTab: (Tab) -> Unit,
    onPlay: (PinnedProfile) -> Unit,
    onOpenHub: (KnownGame) -> Unit,
    onUnpin: (PinnedProfile) -> Unit,
    onAddGame: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var glow by remember { mutableStateOf(BoomColors.Background) }
    // Fade between glow colours instead of jumping, as the cursor moves.
    val glowNow by animateColorAsState(glow, tween(400), label = "glow")

    Box(
        Modifier
            .fillMaxSize()
            .heroGlow(glowNow)
            // onPreviewKeyEvent sees every button press BEFORE the focused card does.
            // That's where buttons that work anywhere on the screen belong.
            // Returning true means "handled": the card underneath never sees it.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonL1 -> { onTab(tab.previous()); true }
                    Key.ButtonR1 -> { onTab(tab.next()); true }
                    Key.ButtonB -> if (tab != Tab.Home) { onTab(Tab.Home); true } else false
                    Key.ButtonStart -> { onOpenSettings(); true }
                    else -> false
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(selected = tab)
            // `when` picks which screen to build. Switching tab throws the old screen away and
            // builds the new one, which puts the cursor on its first card (FocusOnStart).
            Box(Modifier.weight(1f)) {
                when (tab) {
                    // remember(data): rebuild the cards only when the scan or the profiles change.
                    Tab.Home -> {
                        val pins = remember(data) { LibraryCards.pins(data.games, data.book) }
                        if (pins.isEmpty()) {
                            NothingPinned(onShowGames = { onTab(Tab.Games) })
                        } else {
                            HomeScreen(
                                pins, onGlow = { glow = it }, onPlay = onPlay,
                                onOpenHub = { pin -> pin.gameKey?.let(onOpenHub) },
                                onUnpin = onUnpin,
                            )
                        }
                    }
                    Tab.Games -> GamesScreen(
                        remember(data) { LibraryCards.games(data.games, data.book) },
                        onGlow = { glow = it },
                        onOpen = { card -> card.game?.let(onOpenHub) ?: onAddGame() },
                    )
                }
            }
            HintBar(if (tab == Tab.Home) HomeHints else GamesHints)
        }
    }
}

/**
 * Home with nothing pinned. It's a card you can select (A goes to the Games tab), not just
 * text, because a screen with nothing for the cursor to sit on gets no button presses at all:
 * LB and RB would stop working.
 */
@Composable
private fun NothingPinned(onShowGames: () -> Unit) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .padding(56.dp)
            .focusOutline(if (focused) 1f else 0f, corner = 16.dp)
            .selectable(onFocusChange = { focused = it }, onSelect = onShowGames, focusRequester = requester)
            .background(BoomColors.Surface, RoundedCornerShape(16.dp))
            .padding(28.dp),
    ) {
        BoomText("Nothing pinned yet", size = 26.sp, weight = FontWeight.ExtraBold)
        BoomText(
            "Open a game on the Games tab and press Y on a profile to pin it here. A to go to Games.",
            Modifier.padding(top = 8.dp), color = BoomColors.TextDim, maxLines = 2,
        )
    }
    FocusOnStart(requester, key = Unit) { focused }
}

/**
 * Paints the background: near-black, with a soft glow of [color] coming from the top left,
 * behind the hero title. drawBehind gives us the real size, so the glow's centre and
 * reach scale with the screen.
 *
 * The glow is the item's colour, then a darker mix of it, then the plain background:
 * three stops of a radial (circular) gradient.
 */
private fun Modifier.heroGlow(color: Color): Modifier = drawBehind {
    drawRect(BoomColors.Background)
    drawRect(
        Brush.radialGradient(
            0.0f to lerp(color, BoomColors.Background, 0.15f),
            0.45f to lerp(color, BoomColors.Background, 0.7f),
            1.0f to BoomColors.Background,
            center = Offset(size.width * 0.22f, size.height * 0.18f),
            radius = size.width * 0.62f,
        ),
    )
}
