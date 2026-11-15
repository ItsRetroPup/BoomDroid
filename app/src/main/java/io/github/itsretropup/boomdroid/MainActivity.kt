package io.github.itsretropup.boomdroid

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.itsretropup.boomdroid.engine.ChocolateDoom
import io.github.itsretropup.boomdroid.engine.CommandLine
import io.github.itsretropup.boomdroid.engine.EngineActivity
import io.github.itsretropup.boomdroid.engine.ModFile
import io.github.itsretropup.boomdroid.engine.Raze
import io.github.itsretropup.boomdroid.engine.TouchLabels
import io.github.itsretropup.boomdroid.engine.UzDoom
import io.github.itsretropup.boomdroid.library.ArtLoader
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.FolderMover
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.GameFilePicker
import io.github.itsretropup.boomdroid.library.ImportResult
import io.github.itsretropup.boomdroid.library.Importer
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.SteamGridKey
import io.github.itsretropup.boomdroid.library.Storage
import io.github.itsretropup.boomdroid.library.db.LibraryDatabase
import io.github.itsretropup.boomdroid.library.db.Profile
import io.github.itsretropup.boomdroid.settings.SettingsStore
import io.github.itsretropup.boomdroid.settings.UiSettings
import io.github.itsretropup.boomdroid.ui.AppActions
import io.github.itsretropup.boomdroid.ui.LocalArtLoader
import io.github.itsretropup.boomdroid.ui.LocalArtVersion
import io.github.itsretropup.boomdroid.ui.LocalMenuSounds
import io.github.itsretropup.boomdroid.ui.MenuSounds
import io.github.itsretropup.boomdroid.ui.PlayerInput
import io.github.itsretropup.boomdroid.ui.BoomDroidApp
import io.github.itsretropup.boomdroid.ui.OnboardingScreen
import io.github.itsretropup.boomdroid.ui.SetupStep
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import io.github.itsretropup.boomdroid.ui.theme.baseAccent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The app's entry point. Android creates this Activity when the player taps the icon.
 *
 * An Activity is "one screen" in Android. With Compose, the Activity does very little:
 * it just hands Android a Compose UI to draw. All the real UI lives in [BoomDroidApp].
 */
class MainActivity : ComponentActivity() {

    // `by lazy`: created the first time it's used, then reused.
    private val database by lazy { LibraryDatabase.get(this) }
    private val importer by lazy { Importer(this, database.gameFiles()) }

    /** The message shown after an import. Compose redraws the status line when it changes. */
    private var notice by mutableStateOf<String?>(null)

    /** Colours, view, sounds and pins (see SettingsStore). Loaded in onCreate. */
    private var ui by mutableStateOf(UiSettings())

    /** The menu sound effects. Created in onCreate, freed in onDestroy. */
    private lateinit var sounds: MenuSounds

    /** Your SteamGridDB API key, or "" (see SteamGridKey). Loaded in onCreate. */
    private var steamGridKey by mutableStateOf("")

    /** Finds the pictures for game and profile tiles (see ArtLoader). */
    private val art by lazy { ArtLoader(this) }
    /** Bumped in onResume when art/ changed, so tiles pick up your new pictures (see LocalArtVersion). */
    private var artVersion by mutableIntStateOf(0)

    /**
     * Android's file picker. We can't just open it and wait: Android may even close our app
     * while the picker is open, to save memory. So we register *in advance* what to do with
     * the result, and Android calls it when the player has picked files.
     * OpenMultipleDocuments lets them pick several files at once.
     */
    private val pickFiles = registerForActivityResult(GameFilePicker()) { uris ->
        if (uris.isNotEmpty()) importFiles(uris)
    }

    // --- Onboarding wizard (see ui/OnboardingScreen.kt) ----------------------------------------

    /** The wizard's current step, or null when the game list is showing. */
    private var setup by mutableStateOf<SetupStep?>(null)
    /** True the very first time, before any folder was chosen (B can't back out then). */
    private var firstRun by mutableStateOf(false)

    /** Android's folder picker, for "Choose another folder". */
    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult  // backed out of the picker
        val folder = DataFolder.folderFromPicker(this, uri)
        if (folder == null) {
            setup = SetupStep.Choose("That folder can't be used: pick one on this device or its SD card.")
        } else {
            chooseFolder(folder)
        }
    }

    /** Android 10 and older: the storage permission pop-up. Android 11+ uses a Settings screen. */
    private val askStorage = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        continueAfterPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status and navigation bars; the Scaffold in BoomDroidApp
        // then adds padding so nothing important hides under them.
        enableEdgeToEdge()
        PlayerInput.start(this)
        PlayerInput.log("BoomDroid started")   // proves the focus log is working
        ui = SettingsStore.load(this)
        steamGridKey = SteamGridKey.load(this)
        sounds = MenuSounds(this).also { it.enabled = ui.sounds }
        // First launch (no folder chosen yet), or the chosen folder can't be used any more
        // (SD card removed, permission taken away): show the wizard instead of the game list.
        val chosen = DataFolder.chosen(this)
        if (chosen == null) {
            firstRun = true
            setup = SetupStep.Choose()
        } else if (!DataFolder.isUsable(this, chosen)) {
            firstRun = true
            setup = SetupStep.Choose("BoomDroid can't open ${chosen.absolutePath} any more. " +
                "Put the SD card back, or give permission again, or choose another folder.")
        }
        setContent {
            // Watch the database: every time a file is imported, `files` gets the new list
            // and the screen is redrawn with it. `initial` is what we have until the first
            // answer arrives (a fraction of a second): null, meaning "not loaded yet". We wait
            // for both before drawing the launcher, so it doesn't appear with no pins and then
            // jump (and move the cursor) when they arrive.
            val loadedFiles by database.gameFiles().observeAll().collectAsState(initial = null)
            val loadedProfiles by database.profiles().observeAll().collectAsState(initial = null)
            // Copies in plain vals, so Kotlin can tell they stay non-null after the check below.
            val files = loadedFiles
            val profiles = loadedProfiles
            // Hand the sounds and the art loader to every card and tile inside.
            CompositionLocalProvider(
                LocalMenuSounds provides sounds,
                LocalArtLoader provides art,
                LocalArtVersion provides artVersion,
            ) {
                BoomDroidTheme(accent = baseAccent(ui.accent)) {
                    // The wizard when it's running, otherwise the launcher.
                    val step = setup
                    if (step != null) {
                        OnboardingScreen(
                            step = step,
                            current = DataFolder.chosen(this),
                            suggestions = DataFolder.suggestions(this),
                            isFirstRun = firstRun,
                            onPick = ::chooseFolder,
                            onPickOther = { pickFolder.launch(null) },
                            onKeepInApp = { chooseFolder(DataFolder.appFolder(this)) },
                            onGrant = ::askForPermission,
                            onSetUpArtwork = if (steamGridKey.isBlank()) ({ setup = SetupStep.ArtworkKey }) else null,
                            onSaveKey = { key ->
                                saveSteamGridKey(key)
                                setup = null
                                firstRun = false
                            },
                            onFinish = { setup = null; firstRun = false },
                            onCancel = { setup = null },
                        )
                    } else if (files != null && profiles != null) BoomDroidApp(
                        files = files,
                        profiles = profiles,
                        settings = ui,
                        steamGridKey = steamGridKey,
                        dataFolder = (DataFolder.chosen(this) ?: DataFolder.appFolder(this)).absolutePath,
                        notice = notice,
                        onDismissNotice = { notice = null },
                        actions = AppActions(
                            launch = ::launchGame,
                            import = { pickFiles.launch(GameFilePicker.ALL_FILES) },
                            createProfile = ::createProfile,
                            duplicateProfile = ::duplicateProfile,
                            saveProfile = { database.profiles().update(it) },
                            deleteProfile = { profile ->
                                database.profiles().delete(profile)
                                if (ui.isPinned(profile.id)) updateSettings(ui.togglePin(profile.id))
                            },
                            changeFolder = { setup = SetupStep.Choose() },
                            updateSettings = ::updateSettings,
                            saveSteamGridKey = ::saveSteamGridKey,
                            hasCustomArt = { name -> art.hasCustom(name) },
                            saveArt = { name, bytes, extension ->
                                withContext(Dispatchers.IO) { art.save(name, bytes, extension) }
                                artVersion++   // every tile looks for its picture again
                            },
                            removeArt = { name ->
                                art.remove(name)
                                artVersion++
                            },
                        ),
                    )
                }
            }
        }
    }

    /** Saves a settings change and uses it straight away (the screen redraws with it). */
    private fun updateSettings(changed: UiSettings) {
        ui = changed
        sounds.enabled = changed.sounds
        SettingsStore.save(this, changed)
    }

    private fun saveSteamGridKey(key: String) {
        SteamGridKey.save(this, key)
        steamGridKey = key.trim()
    }

    override fun onDestroy() {
        super.onDestroy()
        sounds.release()
    }

    /** A new, empty profile for [game], named "Profile 1", "Profile 2"... Returns its id. */
    private suspend fun createProfile(game: KnownGame): Long {
        val dao = database.profiles()
        val existing = dao.observeAll().first().filter { it.game == game }
        return dao.insert(
            Profile(
                name = Profile.nextName(existing),
                game = game,
                modIds = emptyList(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    /** A copy of [profile] with the same mods and order, named "... (copy)". Returns its id. */
    private suspend fun duplicateProfile(profile: Profile): Long {
        val dao = database.profiles()
        val existing = dao.observeAll().first()
        // id = 0 tells Room "this is a new row, pick a new id".
        return dao.insert(
            profile.copy(
                id = 0,
                name = Profile.copyName(profile.name, existing),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * onResume runs every time this screen comes to the front: at start-up, and when you come
     * back from a game or another app. A good moment to check the folders for files copied in
     * over USB (see [Importer.syncFolders]).
     */
    override fun onResume() {
        super.onResume()
        // Coming back from Android's "All files access" screen?
        if (setup is SetupStep.NeedsPermission) continueAfterPermission()
        // Don't scan while the wizard is open: it may be moving files around, or the folder
        // may not be usable (and scanning it would wrongly think every file was deleted).
        if (setup != null) return
        // You may have copied pictures into art/ while we were away: if so, load them.
        if (art.refresh()) artVersion++
        lifecycleScope.launch {
            val added = importer.syncFolders()
            if (added > 0) notice = "Found $added new file${if (added == 1) "" else "s"} in BoomDroid's folders."
        }
    }

    /** The player picked [folder] in the wizard: check permission, then move and scan. */
    private fun chooseFolder(folder: File) {
        if (DataFolder.hasAccess(this, folder)) moveTo(folder)
        else setup = SetupStep.NeedsPermission(folder)
    }

    private fun askForPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startActivity(DataFolder.allFilesAccessIntent(this))   // onResume continues
        } else {
            askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun continueAfterPermission() {
        val step = setup as? SetupStep.NeedsPermission ?: return
        if (DataFolder.hasAccess(this, step.folder)) moveTo(step.folder)
        // Otherwise stay on the permission step, so the player can try again.
    }

    /**
     * Moves everything from the current data folder into [folder], makes it the data folder,
     * and scans it for games and mods. Runs in the background, updating the progress line.
     */
    private fun moveTo(folder: File) {
        lifecycleScope.launch {
            setup = SetupStep.Working("Getting ${folder.absolutePath} ready...", null)
            try {
                val (moved, found) = withContext(Dispatchers.IO) {
                    if (!folder.isDirectory && !folder.mkdirs()) error("couldn't create ${folder.absolutePath}")
                    if (!folder.canWrite()) error("BoomDroid can't write to ${folder.absolutePath}")
                    val old = Storage(this@MainActivity).root
                    val moved = FolderMover(database.gameFiles()).move(old, folder) { p ->
                        // Progress comes from the background thread; Compose state can be set
                        // from any thread, and the screen redraws on the main one.
                        if (p.total > 0) setup = SetupStep.Working(
                            "Moving your files... ${p.done} of ${p.total}  ${p.current}",
                            p.done.toFloat() / p.total,
                        )
                    }
                    DataFolder.save(this@MainActivity, folder)
                    Storage(this@MainActivity)   // creates iwads/, mods/, saves/, configs/
                    setup = SetupStep.Working("Looking for games and mods...", null)
                    moved to importer.syncFolders()
                }
                setup = SetupStep.Done(folder, moved, found)
            } catch (e: Exception) {
                setup = SetupStep.Choose("That didn't work: ${e.message ?: e}. Your files are where they were.")
            }
        }
    }

    /** Imports each picked file in turn, then sums up what happened in the status line. */
    private fun importFiles(uris: List<Uri>) {
        // lifecycleScope: coroutines tied to this Activity, cancelled if it is destroyed.
        lifecycleScope.launch {
            val results = mutableListOf<ImportResult>()
            for ((i, uri) in uris.withIndex()) {
                notice = "Importing file ${i + 1} of ${uris.size}..."
                results += importer.import(uri)
            }
            notice = results.joinToString("  ") { describe(it) }
        }
    }

    private fun describe(result: ImportResult): String = when (result) {
        is ImportResult.Imported -> {
            val game = result.file.game
            when {
                game != null -> "${result.name}: ${game.title} unlocked."
                result.file.kind == FileKind.IWAD -> "${result.name}: imported."
                else -> "${result.name}: mod saved. Add it to a profile to play it."
            }
        }
        is ImportResult.AlreadyImported -> "${result.name}: already imported."
        is ImportResult.UnknownIwad -> "${result.name}: a game file BoomDroid doesn't recognise."
        is ImportResult.NotAGameFile -> "${result.name}: not a WAD, PK3 or .deh file."
        is ImportResult.NeedsFolder ->
            "${result.name}: ${result.game.title} is a whole folder of files. Copy the folder into iwads/ instead."
        is ImportResult.Failed -> "${result.name}: import failed (${result.reason})."
    }

    /**
     * Runs for every button press before any screen content sees it.
     *
     * The bug this fixes: right after the app opened, the first A press did nothing.
     * Android starts every app in "touch mode", where nothing has *Android* focus. Compose
     * had already highlighted the first card (that's Compose's own focus), but Android only
     * delivers button presses to the view that has Android focus. So the first press was
     * spent by Android moving its focus onto our Compose view, and only the second one
     * reached the card.
     *
     * The fix: when a controller or keyboard button arrives and our Compose view doesn't
     * have Android focus yet, give it focus first (`requestFocusFromTouch` also leaves
     * touch mode, since the player is clearly using buttons), then deliver the press as
     * normal. Now the very first A press reaches the highlighted card.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fromButtons = event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            // Note every press for the cursor logic and the focus log (see PlayerInput).
            PlayerInput.pressed("${KeyEvent.keyCodeToString(event.keyCode)} from ${event.device?.name ?: "?"}")
        }
        if (fromButtons && event.action == KeyEvent.ACTION_DOWN) {
            // android.R.id.content is the box our setContent { } UI lives in.
            val composeView = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            if (composeView != null && !composeView.hasFocus()) composeView.requestFocusFromTouch()
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Gets [entry]'s files ready and starts its engine: Chocolate Doom, or UZDoom for Heretic,
     * Hexen and any profile with a PK3 mod, or the engine the profile chose (see
     * [CommandLine.engineFor]).
     *
     * `suspend` means this function can pause without freezing the screen. The slow part
     * (copying a 28 MB WAD) runs on [Dispatchers.IO], a pool of background threads meant
     * for file and network work; when it finishes, we come back to the main thread to
     * start the next screen. If we copied on the main thread, the UI would freeze and
     * Android could show "BoomDroid isn't responding".
     */
    private suspend fun launchGame(entry: LibraryEntry, profile: Profile?) {
        val intent = withContext(Dispatchers.IO) {
            val storage = Storage(this@MainActivity)
            val iwad = when (val state = entry.state) {
                // Freedoom: copy it out of the APK (only the first time).
                EntryState.Bundled ->
                    ChocolateDoom.installBundledIwad(this@MainActivity, storage, entry.game.defaultFileName)
                // An imported game: it's already a real file in our storage.
                is EntryState.Ready -> File(state.file.path)
                EntryState.Locked -> error("${entry.game.title} isn't imported yet")
            }
            if (!iwad.exists()) error("${iwad.name} is missing. Import it again.")

            // The profile's mods, in its load order. A mod whose file has gone is skipped
            // rather than stopping the game from starting.
            val files = database.gameFiles().all().associateBy { it.id }
            val mods = profile?.modIds.orEmpty().mapNotNull { id ->
                files[id]?.takeIf { File(it.path).exists() }?.let { ModFile(it.path, it.kind) }
            }
            when (val engine = CommandLine.engineFor(entry.game, mods.map { it.kind }, profile?.engine)) {
                Engine.CHOCOLATE_DOOM -> EngineActivity.intent(
                    this@MainActivity, engine,
                    ChocolateDoom.arguments(storage, iwad, entry.game, mods, profile?.id),
                    touchLabels = TouchLabels.labelsFor(engine, entry.game),
                )
                Engine.UZDOOM -> {
                    val launch = UzDoom.prepare(this@MainActivity, storage, iwad, entry.game, mods, profile?.id)
                    EngineActivity.intent(
                        this@MainActivity, engine, launch.args, launch.environment,
                        TouchLabels.labelsFor(engine, entry.game),
                    )
                }
                Engine.RAZE -> {
                    // Every Build game's folder, so an add-on can find its main game.
                    val gameFolders = files.values
                        .filter { it.kind == FileKind.IWAD && it.game?.engine == Engine.RAZE }
                        .mapNotNull { File(it.path).parentFile }
                    val launch = Raze.prepare(
                        this@MainActivity, storage, iwad, entry.game, gameFolders, mods, profile?.id,
                    )
                    EngineActivity.intent(
                        this@MainActivity, engine, launch.args, launch.environment,
                        TouchLabels.labelsFor(engine, entry.game),
                    )
                }
            }
        }
        startActivity(intent)
    }
}
