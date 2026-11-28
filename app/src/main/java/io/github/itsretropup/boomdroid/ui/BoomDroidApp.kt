package io.github.itsretropup.boomdroid.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.Library
import io.github.itsretropup.boomdroid.library.StorageAccess
import io.github.itsretropup.boomdroid.ui.components.BoomText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.Toast
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.TopBar
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * The whole app: the setup wizard the first time, then the launcher.
 *
 * The launcher owns the things that are shared by both tabs:
 *  - which tab is showing (LB and RB change it, B goes back to Home),
 *  - the background glow colour (the tabs report the colour of whatever the cursor is on),
 *  - the toast.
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
    // The folder is kept as state, so changing it in Settings rebuilds the launcher for the new one.
    var folder by remember { mutableStateOf(DataFolder.get(context)) }
    val here = folder ?: return
    var settingsOpen by remember { mutableStateOf(false) }

    // The library scan. It runs again every time BoomDroid comes back to the front ("resumed"),
    // so games you copied over USB, or a game you just quit, are picked up straight away.
    var found by remember { mutableStateOf<List<FoundGame>?>(null) }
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
        found = runCatching { withContext(Dispatchers.IO) { Library.scan(context, here) } }.getOrDefault(found ?: emptyList())
    }
    if (settingsOpen) {
        SettingsScreen(onFolderChanged = { folder = it }, onClose = { settingsOpen = false })
        return
    }
    // Until the first scan finishes (a moment), show just the background.
    val games = found ?: run { Box(Modifier.fillMaxSize().background(BoomColors.Background)); return }
    Launcher(games, here, onOpenSettings = { settingsOpen = true })
}

/**
 * The launcher itself: background, top bar, the current tab, the hint bar and the toast.
 * [found] is the library scan's result, and [folder] the BoomDroid folder. Start opens Settings.
 */
@Composable
private fun Launcher(found: List<FoundGame>, folder: File, onOpenSettings: () -> Unit) {
    var tab by remember { mutableStateOf(Tab.Home) }
    var glow by remember { mutableStateOf(BoomColors.Background) }
    val toast = remember { ToastState() }
    val play = rememberPlay(toast)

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
                    Key.ButtonL1 -> { tab = tab.previous(); true }
                    Key.ButtonR1 -> { tab = tab.next(); true }
                    Key.ButtonB -> if (tab != Tab.Home) { tab = Tab.Home; true } else false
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
                    // remember(found): rebuild the cards only when the scan's result changes.
                    Tab.Home -> {
                        val pins = remember(found) { LibraryCards.pins(found) }
                        if (pins.isEmpty()) {
                            BoomText("No games found. Copy WADs into ${folder.path}/iwads", Modifier.padding(56.dp))
                        } else {
                            HomeScreen(pins, onGlow = { glow = it }, toast = toast, onPlay = play)
                        }
                    }
                    Tab.Games -> GamesScreen(remember(found) { LibraryCards.games(found, folder) }, onGlow = { glow = it }, toast = toast)
                }
            }
            HintBar(if (tab == Tab.Home) HomeHints else GamesHints)
        }
        Toast(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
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
