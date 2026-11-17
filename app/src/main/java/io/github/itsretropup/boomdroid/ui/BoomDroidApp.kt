package io.github.itsretropup.boomdroid.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.engine.CommandLine
import io.github.itsretropup.boomdroid.library.ArtLoader
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.buildLibrary
import io.github.itsretropup.boomdroid.library.db.GameFile
import io.github.itsretropup.boomdroid.library.db.Profile
import io.github.itsretropup.boomdroid.library.mods
import io.github.itsretropup.boomdroid.settings.UiSettings
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import io.github.itsretropup.boomdroid.ui.theme.WithAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Which screen is showing. A `sealed interface` is a closed list of choices: the compiler
 * knows every kind of Screen, so a `when` over them must handle each one.
 * Screens that show one thing carry what they need to find it (the game, or a profile's id).
 */
sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    /** The games you haven't added yet, and how to add each. */
    data object AddGames : Screen
    data class Game(val game: KnownGame) : Screen
    data class EditProfile(val profileId: Long) : Screen
    data class AddMod(val profileId: Long) : Screen
    /** Choose artwork for a game, or for one of its profiles ([profileId] set). */
    data class ChooseArt(val game: KnownGame, val profileId: Long? = null) : Screen
}

/**
 * Everything that changes saved data: the launcher's Activity provides these, and the screens
 * only call them. `suspend` ones touch the database, so they run in a coroutine.
 */
class AppActions(
    val launch: suspend (LibraryEntry, Profile?) -> Unit = { _, _ -> },
    val import: () -> Unit = {},
    val createProfile: suspend (KnownGame) -> Long = { 0 },
    val duplicateProfile: suspend (Profile) -> Long = { 0 },
    val saveProfile: suspend (Profile) -> Unit = {},
    val deleteProfile: suspend (Profile) -> Unit = {},
    /** Opens the onboarding wizard again, to move BoomDroid's files to another folder. */
    val changeFolder: () -> Unit = {},
    /** Saves a change to the look-and-feel settings (colours, view, sounds, pins). */
    val updateSettings: (UiSettings) -> Unit = {},
    /** Saves the SteamGridDB API key ("" removes it). */
    val saveSteamGridKey: (String) -> Unit = {},
    /** Whether there's a picture of yours called this in art/ (see ArtLoader). */
    val hasCustomArt: (String) -> Boolean = { false },
    /** Saves a downloaded picture as art/<name>.<extension>. */
    val saveArt: suspend (name: String, bytes: ByteArray, extension: String) -> Unit = { _, _, _ -> },
    /** Removes your picture called this, so the title screen shows again. */
    val removeArt: (String) -> Unit = {},
)

/**
 * The whole launcher UI: a header, the current screen, and the button bar at the bottom.
 *
 * Colours: each screen about a game is drawn in that game's accent colour (when the player
 * chose "Game colours" in Settings), by wrapping it in [WithAccent].
 *
 * Navigation is a **back stack**: a list of screens where the last one is showing. Opening a
 * screen adds it to the end; B (Android's Back) removes the last one. Because the list is
 * Compose state (mutableStateListOf), changing it redraws the UI with the new screen.
 *
 * Data comes in from the database ([files], [profiles]) and always reflects what's saved, so
 * a screen never shows a stale copy. When a profile changes, the database sends the new list
 * and every screen that shows that profile updates.
 */
@Composable
fun BoomDroidApp(
    files: List<GameFile>,
    profiles: List<Profile>,
    settings: UiSettings,
    /** Your SteamGridDB API key, or "" (see SteamGridKey). */
    steamGridKey: String,
    /** Where BoomDroid keeps its files, shown in Settings. */
    dataFolder: String,
    notice: String?,
    onDismissNotice: () -> Unit,
    actions: AppActions,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val screen = stack.last()
    var status by remember { mutableStateOf<LaunchStatus>(LaunchStatus.Idle) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val library = buildLibrary(files)
    // A game's entry. buildLibrary leaves out add-ons you don't have, so if one's file has just
    // gone, show it as locked rather than crash.
    fun entryFor(game: KnownGame): LibraryEntry =
        library.firstOrNull { it.game == game } ?: LibraryEntry(game, EntryState.Locked)
    val sounds = LocalMenuSounds.current
    // What the button bar shows (see ButtonBar.kt). One board for the whole app.
    val hints = remember { HintBoard() }

    fun open(next: Screen) {
        message = null
        onDismissNotice()
        stack.add(next)
    }
    fun back() {
        message = null
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    // B button / Back gesture: go back a screen. On the first screen this handler is off,
    // so Android does its usual thing (leave the app).
    BackHandler(enabled = stack.size > 1) {
        sounds?.back()
        back()
    }

    fun play(entry: LibraryEntry, profile: Profile?) {
        if (status == LaunchStatus.Preparing) return  // already starting a game
        status = LaunchStatus.Preparing
        message = null
        scope.launch {
            status = try {
                actions.launch(entry, profile)
                LaunchStatus.Idle
            } catch (e: Exception) {
                // e.g. storage full. Show it instead of crashing.
                LaunchStatus.Failed(e.message ?: e.toString())
            }
        }
    }

    fun openEntry(entry: LibraryEntry) {
        when (entry.state) {
            EntryState.Bundled, is EntryState.Ready -> open(Screen.Game(entry.game))
            // A locked game: open the file picker so the player can import it. A game that's a
            // whole folder of files (Blood) can't be picked as one file, so explain instead.
            EntryState.Locked -> if (entry.game.needsFolder) {
                message = "Copy your ${entry.game.title} folder into iwads/ in BoomDroid's folder " +
                    "(for example iwads/Blood/). BoomDroid finds it when you come back to the app."
            } else actions.import()
        }
    }

    // The profile a screen is about, looked up fresh from the database list each time.
    // If it's gone (just deleted), go back instead of showing nothing.
    fun profileFor(id: Long): Profile? = profiles.firstOrNull { it.id == id }

    // The kinds of file in a profile (to work out which engine it plays in).
    fun modKinds(profile: Profile): List<FileKind> =
        profile.modIds.mapNotNull { id -> files.firstOrNull { it.id == id }?.kind }

    // "map pack.wad, then music.wad", or "No mods yet".
    fun modSummary(profile: Profile): String {
        val names = profile.modIds.mapNotNull { id -> files.firstOrNull { it.id == id }?.displayName }
        return if (names.isEmpty()) "No mods yet" else names.joinToString(", then ")
    }

    fun togglePin(profile: Profile) {
        val pinning = !settings.isPinned(profile.id)
        actions.updateSettings(settings.togglePin(profile.id))
        message = if (pinning) "Pinned ${profile.name} to the home page." else "Unpinned ${profile.name}."
    }

    // Pinned profiles, in pin order. A pin whose profile was deleted is skipped.
    val pinned = settings.pins.mapNotNull { id -> profiles.firstOrNull { it.id == id } }

    // Which game this screen is about (for its accent colour), if any.
    val screenGame: KnownGame? = when (screen) {
        Screen.Home, Screen.Settings, Screen.AddGames -> null
        is Screen.Game -> screen.game
        is Screen.EditProfile -> profileFor(screen.profileId)?.game
        is Screen.AddMod -> profileFor(screen.profileId)?.game
        is Screen.ChooseArt -> screen.game
    }

    // The buttons that work anywhere on this screen, for the button bar: Start opens Settings,
    // B goes back. (The item under the cursor adds its own A, X and Y.)
    val openSettings = { if (screen != Screen.Settings) open(Screen.Settings) }
    // SideEffect: hand them over after this screen has been drawn (changing state while Compose
    // is still drawing is frowned upon).
    SideEffect {
        hints.screen = buildMap {
            if (screen != Screen.Settings) put(PadButton.START, PadAction("Settings", openSettings))
            if (stack.size > 1) put(PadButton.B, PadAction("Back") { sounds?.back(); back() })
        }
    }

    // What the bar says on the left: a launch starting or failing, then a message.
    val barMessage = statusLine(status, notice ?: message)
    // Messages fade after a while (longer ones stay longer, so there's time to read them).
    // LaunchedEffect restarts whenever the message changes, so each one gets its full time.
    LaunchedEffect(notice ?: message) {
        val shown = notice ?: message ?: return@LaunchedEffect
        delay(3_000L + 50L * shown.length)
        message = null
        onDismissNotice()
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        WithAccent(accentFor(settings.accent, screenGame)) {
          CompositionLocalProvider(LocalHints provides hints) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insets)
                    // Start opens Settings from anywhere. onKeyEvent here, on the outermost box,
                    // only sees presses that nothing inside used.
                    .onKeyEvent { event ->
                        if (event.key == Key.ButtonStart || event.key == Key.Menu) {
                            if (event.type == KeyEventType.KeyUp) {
                                sounds?.select()
                                openSettings()
                            }
                            true
                        } else false
                    },
            ) {
              Column(Modifier.weight(1f).padding(start = 24.dp, end = 24.dp, top = 12.dp)) {
                // The header: the screen's name in the Doom-style font, and on the home page the
                // Settings gear (for touch; Start does the same). A game's page draws its own
                // header, a banner with the game's picture, so it has none here.
                if (screen !is Screen.Game) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (screen == Screen.Home) {
                            // The home page shows the logo; every other screen its name.
                            BoomLogo(height = 52.dp, modifier = Modifier.weight(1f))
                            SmallButton("⚙", actionLabel = "Settings", onSelect = openSettings)
                        } else {
                            BoomTitle(text = title(screen, profiles), size = 32.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // AnimatedContent: when the screen changes, the old one fades out as the new one
                // fades in, instead of an instant jump.
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "screen",
                ) { shown ->
                    // Each screen remembers when it opened (see LocalScreenOpenedAt).
                    val openedAt = remember { SystemClock.uptimeMillis() }
                    CompositionLocalProvider(LocalScreenOpenedAt provides openedAt) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (shown) {
                                Screen.Home -> HomeScreen(
                                    entries = library,
                                    profiles = profiles,
                                    pinned = pinned,
                                    view = settings.view,
                                    accent = settings.accent,
                                    modCount = mods(files).size,
                                    modSummary = ::modSummary,
                                    onOpen = { openEntry(it) },
                                    onPlayPinned = { profile ->
                                        library.firstOrNull { it.game == profile.game }?.let { entry ->
                                            if (entry.state is EntryState.Locked) {
                                                message = "Import ${entry.game.defaultFileName} to play ${profile.name}."
                                            } else play(entry, profile)
                                        }
                                    },
                                    onEditPinned = { profile -> open(Screen.EditProfile(profile.id)) },
                                    onUnpin = ::togglePin,
                                    onAddGames = { open(Screen.AddGames) },
                                )

                                Screen.AddGames -> AddGamesScreen(
                                    missing = library.filter { it.state is EntryState.Locked },
                                    accent = settings.accent,
                                    onImport = actions.import,
                                    onPick = { openEntry(it) },
                                )

                                Screen.Settings -> SettingsScreen(
                                    settings = settings,
                                    dataFolder = dataFolder,
                                    steamGridKey = steamGridKey,
                                    onChange = actions.updateSettings,
                                    onChangeFolder = actions.changeFolder,
                                    onSaveKey = { key ->
                                        actions.saveSteamGridKey(key)
                                        message = if (key.isBlank()) "Removed the SteamGridDB key." else "Saved your SteamGridDB key."
                                    },
                                )

                                is Screen.ChooseArt -> {
                                    // A profile's own picture, or the game's.
                                    val profile = shown.profileId?.let(::profileFor)
                                    val artName = profile?.name ?: ArtLoader.gameArtName(shown.game)
                                    val displayName = profile?.name ?: shown.game.title
                                    ChooseArtScreen(
                                        searchFor = profile?.name ?: searchName(shown.game),
                                        displayName = displayName,
                                        steamGridKey = steamGridKey,
                                        hasCustom = actions.hasCustomArt(artName),
                                        onSave = { bytes, extension -> actions.saveArt(artName, bytes, extension) },
                                        onUseTitleScreen = {
                                            actions.removeArt(artName)
                                            back()
                                            message = "$displayName shows its title screen again."
                                        },
                                        onOpenSettings = { open(Screen.Settings) },
                                        onDone = { done ->
                                            back()
                                            message = done
                                        },
                                    )
                                }

                                is Screen.Game -> {
                                    val entry = entryFor(shown.game)
                                    GameScreen(
                                        entry = entry,
                                        profiles = profiles.filter { it.game == shown.game },
                                        modName = { id -> files.firstOrNull { it.id == id }?.displayName },
                                        engineOf = { profile -> CommandLine.engineFor(shown.game, profile?.let(::modKinds).orEmpty(), profile?.engine) },
                                        onPlay = { profile -> play(entry, profile) },
                                        onEdit = { profile -> open(Screen.EditProfile(profile.id)) },
                                        isPinned = { settings.isPinned(it.id) },
                                        onTogglePin = ::togglePin,
                                        onArtwork = { open(Screen.ChooseArt(shown.game)) },
                                        onNewProfile = {
                                            scope.launch { open(Screen.EditProfile(actions.createProfile(shown.game))) }
                                        },
                                    )
                                }

                                is Screen.EditProfile -> {
                                    val profile = profileFor(shown.profileId)
                                    if (profile == null) {
                                        // The database list may not include a brand-new profile for a
                                        // split second; it appears on the next update.
                                        Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        val entry = entryFor(profile.game)
                                        ProfileScreen(
                                            profile = profile,
                                            engine = CommandLine.engineFor(profile.game, modKinds(profile), profile.engine),
                                        // The engines this profile could use, for the engine choice.
                                        engines = CommandLine.compatibleEngines(profile.game, modKinds(profile)),
                                            // The profile's mods, in load order, skipping any whose file is gone.
                                            mods = profile.modIds.mapNotNull { id -> files.firstOrNull { it.id == id } },
                                            onPlay = { play(entry, profile) },
                                            onChange = { changed -> scope.launch { actions.saveProfile(changed) } },
                                            onAddMod = { open(Screen.AddMod(profile.id)) },
                                            onArtwork = { open(Screen.ChooseArt(profile.game, profile.id)) },
                                            onDuplicate = {
                                                scope.launch {
                                                    val copyId = actions.duplicateProfile(profile)
                                                    // Replace the editor with the copy's editor.
                                                    stack[stack.lastIndex] = Screen.EditProfile(copyId)
                                                    message = "Made a copy. You're now editing the copy."
                                                }
                                            },
                                            onDelete = {
                                                scope.launch {
                                                    actions.deleteProfile(profile)
                                                    back()
                                                    message = "Deleted ${profile.name}."
                                                }
                                            },
                                        )
                                    }
                                }

                                is Screen.AddMod -> {
                                    val profile = profileFor(shown.profileId)
                                    if (profile != null) {
                                        // Mods not in the profile yet that suit its game (no Doom WADs for Duke).
                                        val candidates = mods(files).filter {
                                            it.id !in profile.modIds && CommandLine.canLoad(profile.game, it.kind)
                                        }
                                        AddModScreen(
                                            available = candidates,
                                            // Adding a PK3 to a Doom profile moves it to UZDoom; say so.
                                            switchesEngine = { file ->
                                                file.kind == FileKind.PK3 &&
                                                    CommandLine.engineFor(profile.game, modKinds(profile), profile.engine) == Engine.CHOCOLATE_DOOM
                                            },
                                            onPick = { file ->
                                                scope.launch {
                                                    val before = CommandLine.engineFor(profile.game, modKinds(profile), profile.engine)
                                                    val changed = profile.withMod(file.id)
                                                    actions.saveProfile(changed)
                                                    back()
                                                    message = if (CommandLine.engineFor(changed.game, modKinds(changed), changed.engine) != before)
                                                        "Added ${file.displayName}. PK3 mods need UZDoom, so this profile now plays in UZDoom."
                                                    else "Added ${file.displayName}. It loads last."
                                                }
                                            },
                                            onImport = actions.import,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

              }
              ButtonBar(message = barMessage, hints = hints)
            }
          }
        }
    }
}

/** The big orange heading: "BoomDroid", the game's name, or the profile's name. */
private fun title(screen: Screen, profiles: List<Profile>): String = when (screen) {
    Screen.Home -> "BoomDroid"
    Screen.Settings -> "Settings"
    Screen.AddGames -> "Add games"
    is Screen.Game -> screen.game.title
    is Screen.EditProfile -> profiles.firstOrNull { it.id == screen.profileId }?.name ?: "Profile"
    is Screen.AddMod -> "Add a mod"
    is Screen.ChooseArt -> "Artwork"
}

/** What the launcher is doing right now, shown in the status line. */
private sealed interface LaunchStatus {
    data object Idle : LaunchStatus
    data object Preparing : LaunchStatus
    data class Failed(val reason: String) : LaunchStatus
}

/**
 * The message in the button bar. The most urgent thing wins: a launch in progress or failing,
 * then a message (like an import result). Usually there's none: the bar's buttons say what
 * you can do, so the old tip for each screen ("Changes save by themselves.") is gone.
 */
private fun statusLine(status: LaunchStatus, message: String?): String? = when {
    status == LaunchStatus.Preparing -> "Starting..."
    status is LaunchStatus.Failed -> "Couldn't start: ${status.reason}"
    else -> message
}

/** Shows the launcher in Android Studio's design view without running the app. */
@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun BoomDroidAppPreview() {
    BoomDroidTheme {
        BoomDroidApp(
            files = emptyList(), profiles = emptyList(), settings = UiSettings(), steamGridKey = "", dataFolder = "/storage/emulated/0/BoomDroid",
            notice = null, onDismissNotice = {}, actions = AppActions(),
        )
    }
}
