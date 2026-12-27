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
import androidx.compose.runtime.key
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
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.GameFolders
import io.github.itsretropup.boomdroid.library.Importer
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.library.ProfileBook
import io.github.itsretropup.boomdroid.library.ProfileStore
import io.github.itsretropup.boomdroid.library.Shortcuts
import io.github.itsretropup.boomdroid.library.StorageAccess
import io.github.itsretropup.boomdroid.library.SteamGridDb
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import io.github.itsretropup.boomdroid.ui.components.BoomLogo
import io.github.itsretropup.boomdroid.ui.components.LogoSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.Toast
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.TopBar
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Which screen is showing. A sealed class is a closed list of kinds, like an enum, except each
 * kind can carry its own information: the profile wizard knows which profile it edits.
 */
private sealed class Screen {
    data object Launcher : Screen()
    data object Settings : Screen()
    /**
     * Every game BoomDroid plays, with Download, Import and Remove (milestones G1, G2).
     * [returnTo]: when opened from the profile wizard's "Add or download games" row, B goes back
     * to that wizard instead of Home (milestone G3).
     */
    data class Games(val returnTo: Editor? = null) : Screen()
    /**
     * [profileId] null = a new profile. [startGame]: a new profile made from the Games screen
     * starts with that game already chosen.
     */
    data class Editor(
        val profileId: String?,
        val startGame: KnownGame? = null,
        /** Set when coming back from the Games screen: the games you had before going there. */
        val gamesBefore: Set<KnownGame>? = null,
    ) : Screen()
}

/**
 * The whole app: the setup wizard the first time, then the home page of profile cards, the
 * profile wizard and Settings.
 *
 * It owns the things every screen shares:
 *  - [AppData]: the games, mods and profiles, read again each time BoomDroid comes to the front,
 *  - which screen is showing,
 *  - changes to profiles, which it saves to profiles.json straight away,
 *  - the file picker for "Import a file", and the toast.
 */
@Composable
fun BoomDroidApp(launchRequest: String? = null, onLaunchHandled: () -> Unit = {}) {
    val context = LocalContext.current
    // Set up = a BoomDroid folder is chosen and we may read it. Otherwise: the setup wizard.
    // (If you take file access away later in Android's settings, the wizard comes back.)
    var setUp by remember { mutableStateOf(DataFolder.get(context) != null && StorageAccess.granted(context)) }
    // A fresh install opens the Games screen right after the setup wizard, so you can add or
    // download a game before making your first profile (milestone G2). Remembered here, above
    // the wizard's early return, so it's still known once the wizard has gone.
    var openGamesFirst by remember { mutableStateOf(false) }
    if (!setUp) {
        SetupWizard(onDone = { setUp = true; openGamesFirst = true })
        return
    }
    // The folder is kept as state, so changing it in Settings rebuilds everything for the new one.
    var folder by remember { mutableStateOf(DataFolder.get(context)) }
    val here = folder ?: return
    var screen by remember { mutableStateOf<Screen>(if (openGamesFirst) Screen.Games() else Screen.Launcher) }
    val toast = remember { ToastState() }
    val scope = rememberCoroutineScope()

    // The scan. It runs again every time BoomDroid comes back to the front ("resumed"), so
    // files you copied over USB, or the save you just made, are picked up straight away.
    var data by remember { mutableStateOf<AppData?>(null) }
    var scans by remember { mutableIntStateOf(0) }
    // True while duplicate mods are being merged (once, after the update that shares mods).
    var tidying by remember { mutableStateOf(false) }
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

    // Keyed on the folder as well: a new folder from Settings means a fresh scan.
    LaunchedEffect(scans, here) {
        if (scans == 0) return@LaunchedEffect
        // Why the CancellationException line? LaunchedEffect cancels this block when `scans`
        // changes again before it finishes (BoomDroid resumes, then you move a mod: two scans
        // back to back). Cancelling a coroutine works by throwing a CancellationException
        // inside it. runCatching catches every exception, so it caught that one too and showed
        // "Couldn't read your BoomDroid folder: StandaloneCoroutine was cancelled". A cancelled
        // scan isn't an error: the newer scan is already on its way, so we pass it on and stop.
        val result = runCatching { withContext(Dispatchers.IO) { AppData.load(here, onTidying = { tidying = true }) } }
            .onSuccess {
                data = it
                tidying = false
                it.tidied?.takeIf { done -> done.copies > 0 }?.let { done ->
                    toast.show("Merged duplicate mods: ${LibraryCards.plural(done.copies, "extra copy", "extra copies")} removed, ${formatSize(done.bytes)} freed")
                }
                // A game that's new since the last scan gets a base profile, so it's on the home page
                // straight away. Done here rather than in the scan, because profiles only ever
                // change on this thread: two threads saving profiles.json could undo each other.
                val before = it.book
                val book = before.withBaseProfiles(it.games.map { found -> found.game })
                if (book != before) change { book }
                val added = book.profiles.drop(before.profiles.size)
                if (added.isNotEmpty()) {
                    toast.show(if (added.size == 1) "${added[0].name} is on your home page, ready to play" else "${added.size} new games are on your home page, ready to play")
                }
            }
            .onFailure {
                if (it is CancellationException) throw it
                toast.show("Couldn't read your BoomDroid folder: ${it.message}")
            }
        // With nothing on screen yet, try again shortly instead of waiting forever.
        if (result.isFailure && data == null) {
            kotlinx.coroutines.delay(3_000)
            scans++
        }
    }

    // Box art from SteamGridDB, only if you added a key in Settings. It fetches covers for games
    // that have none (your own images and the bundled Freedoom and LibreQuake art count as "have one"), once per
    // game per run, so a game the site doesn't know isn't asked about again every time.
    var artTried by remember { mutableStateOf(setOf<KnownGame>()) }
    val artKey = SteamGridDb.savedKey(context)
    LaunchedEffect(data?.games, artKey) {
        val now = data ?: return@LaunchedEffect
        val todo = now.games.map { it.game }.filter { it !in artTried && Art.wantsDownload(here, it) }
        if (artKey.isBlank() || todo.isEmpty()) return@LaunchedEffect
        artTried = artTried + todo
        val report = withContext(Dispatchers.IO) { SteamGridDb.fetchMissing(artKey, here, todo) }
        if (report.saved > 0) scans++
        // Only problems that matter (a wrong key, no connection) are worth a toast. "The site has no cover
        // for this game" is normal for add-ons and would pop up on every start.
        else report.problem?.takeIf { "has no cover" !in it && "doesn't know" !in it }?.let { toast.show(it) }
    }

    // "Import a file from this device": Android's file picker. When you've picked, the files
    // are copied into the BoomDroid folder in the background, then everything is scanned again.
    // importFor: the game whose profile asked. Mods are shared, but its user maps go in its own folder.
    var importFor by remember { mutableStateOf<KnownGame?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        toast.show("Copying ${LibraryCards.plural(uris.size, "file")}…")
        scope.launch {
            val outcomes = withContext(Dispatchers.IO) { Importer.copyIn(context, uris, here, importFor) }
            val copied = outcomes.mapNotNull { it.copiedTo }
            toast.show(
                outcomes.firstNotNullOfOrNull { it.message }
                    ?: if (copied.size == 1) "Added ${copied[0].name} to ${copied[0].parentFile?.name}/" else "Added ${copied.size} files",
            )
            scans++
        }
    }
    // "Add a game folder": Android's folder picker, for Build games, which are whole folders. The
    // copy can take a minute, so a progress panel (CopyProgress) covers the screen meanwhile.
    // folderCopy is that panel's state (null = no copy running). refocus is bumped when a copy
    // ends, so the wizard's step is built again and the cursor comes back (the panel took it).
    var folderCopy by remember { mutableStateOf<FolderCopyProgress?>(null) }
    var copyJob by remember { mutableStateOf<Job?>(null) }
    var refocus by remember { mutableIntStateOf(0) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        folderCopy = FolderCopyProgress(0, 0, "")
        copyJob = scope.launch {
            try {
                var lastShown = 0L
                val result = withContext(Dispatchers.IO) {
                    GameFolders.copy(
                        context, tree, File(here, "iwads"),
                        // Told after every megabyte; showing every one would redraw the screen hundreds of times.
                        { done, total, file ->
                            val now = System.currentTimeMillis()
                            if (now - lastShown > 150 || done == total) {
                                lastShown = now
                                folderCopy = FolderCopyProgress(done, total, file)
                            }
                        },
                        { !isActive },
                    )
                }
                toast.show(
                    if (result.games.isEmpty()) "Didn't find a game BoomDroid knows in that folder"
                    else "Added " + result.games.joinToString(", ") { it.title },
                )
                scans++
            } catch (e: CancellationException) {
                toast.show("Cancelled: nothing was added")
                throw e
            } catch (e: Exception) {
                toast.show("Couldn't copy the folder: ${e.message}")
            } finally {
                folderCopy = null
                copyJob = null
                refocus++
            }
        }
    }
    // X on a profile card opens a small menu (ProfileMenu): Edit, Duplicate, Delete. menuFor is the
    // profile it is open for (null = closed). menuEpoch is bumped when it closes, so the home page
    // is built again and the cursor comes back to the card it was on (the menu took it).
    var menuFor by remember { mutableStateOf<String?>(null) }
    var menuEpoch by remember { mutableIntStateOf(0) }

    /** Makes a copy of [profile] with the same cover picture, right after it. */
    fun duplicateProfile(profile: Profile) {
        val copy = profile.duplicate()
        val cover = Art.profileFile(here, profile.id)
        if (cover.isFile) runCatching { cover.copyTo(Art.profileFile(here, copy.id), overwrite = true) }
        change { it.put(copy) }
        toast.show("Made ${copy.name}")
    }

    /**
     * Remove on the Games screen: deletes the game's WAD, or its whole folder in iwads/ (see
     * GameCatalog.removalTarget). Saves and profiles are left alone. Deleting a big folder takes
     * a moment, so it runs in the background, then everything is scanned again.
     */
    fun removeGame(row: io.github.itsretropup.boomdroid.library.CatalogRow) {
        val file = row.found?.file ?: return
        val target = io.github.itsretropup.boomdroid.library.GameCatalog.removalTarget(File(here, "iwads"), file) ?: return
        // One folder can hold several games (Duke and its add-ons), and they all go with it.
        val going = setOf(row.entry.game) + io.github.itsretropup.boomdroid.library.GameCatalog.alsoRemoved(target, row.entry.game, data?.games.orEmpty())
        scope.launch {
            val gone = withContext(Dispatchers.IO) { target.deleteRecursively() }
            if (gone) change { it.forgetGames(going) }
            toast.show(if (gone) "Removed ${row.entry.title}" else "Couldn't remove everything in iwads/${target.name}")
            scans++
        }
    }

    // Download on the Games screen (milestone G2). downloading is the progress panel's state
    // (null = none running). Cancel sets cancelDownload, which the download checks between blocks.
    var downloading by remember { mutableStateOf<Pair<String, FolderCopyProgress>?>(null) }
    val cancelDownload = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    fun startDownload(download: io.github.itsretropup.boomdroid.library.GameDownloads.GameDownload) {
        if (downloading != null) return
        cancelDownload.set(false)
        downloading = download.title to FolderCopyProgress(0, 0, download.title)
        scope.launch {
            try {
                var lastShown = 0L
                withContext(Dispatchers.IO) {
                    io.github.itsretropup.boomdroid.library.GameDownloads.downloadAndInstall(
                        download, here,
                        onProgress = { done, total ->
                            // Told after every block; redrawing that often would slow the download down.
                            val now = System.currentTimeMillis()
                            if (now - lastShown > 150 || done == total) {
                                lastShown = now
                                downloading = download.title to FolderCopyProgress(done, total, download.title)
                            }
                        },
                        cancelled = { cancelDownload.get() },
                    )
                }
                toast.show("Added ${download.title}")
            } catch (e: io.github.itsretropup.boomdroid.library.Downloader.Cancelled) {
                toast.show("Cancelled: nothing was added")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show("Couldn't download ${download.title}: ${e.message}")
            } finally {
                downloading = null
                refocus++
                scans++
            }
        }
    }

    fun deleteProfile(profile: Profile) {
        Art.profileFile(here, profile.id).delete()
        change { it.remove(profile.id) }
        toast.show("Deleted ${profile.name}")
    }

    // "*/*": any kind of file. Android doesn't know what a .pk3 is, so we can't ask for "mods only".
    val importFiles = { game: KnownGame? -> importFor = game; picker.launch(arrayOf("*/*")) }

    // Declared before the early returns below (Settings, Loading): state remembered after a return
    // is lost whenever that screen shows instead, which reset the cursor when Settings closed.
    // Which cover the cursor was on. It lives here, not in the launcher, because the launcher is
    // thrown away while a hub or Settings is open, and its own memory goes with it.
    var lastCover by remember { mutableIntStateOf(0) }

    val current = data
    if (screen == Screen.Settings) {
        SettingsScreen(
            onFolderChanged = { folder = it },
            // Back from Settings: scan again, so box art you just fetched shows on the covers.
            onClose = { screen = Screen.Launcher; scans++ },
        )
        return
    }
    // Until the first scan finishes (a moment), say so.
    if (current == null) {
        Loading(if (tidying) "Tidying your mods: merging duplicates…" else null)
        return
    }
    // Started from another app (see library/Shortcuts.kt)? Then once the game is on screen this
    // screen closes, so quitting the game goes back to that app rather than to BoomDroid's home.
    var launchedByApp by remember { mutableStateOf(false) }
    val play = rememberPlay(
        toast, current,
        onLaunched = { if (launchedByApp) (context as ComponentActivity).finish() },
    ) { started ->
        change { book -> book.update(started.id) { it.copy(lastPlayed = System.currentTimeMillis()) } }
    }

    // Another app asked for a profile: start it as soon as the profiles are loaded (we only get
    // here after the first scan). A name that matches nothing leaves you on the home screen.
    LaunchedEffect(launchRequest) {
        val request = launchRequest ?: return@LaunchedEffect
        val profile = Shortcuts.resolve(current.book.profiles, request)
        onLaunchHandled()
        if (profile == null) toast.show("No profile called \"$request\"")
        else { launchedByApp = true; screen = Screen.Launcher; play(profile) }
    }

    Box(Modifier.fillMaxSize()) {
        when (val now = screen) {
            Screen.Launcher, Screen.Settings -> key(menuEpoch) {
                Launcher(
                    current,
                    startAt = lastCover,
                    onCursor = { lastCover = it },
                    onPlay = play,
                    onEdit = { profile -> menuFor = profile.id },
                    onNewProfile = { screen = Screen.Editor(null) },
                    onOpenSettings = { screen = Screen.Settings },
                    onOpenGames = { screen = Screen.Games() },
                    onReorder = { ids -> change { it.reordered(ids) } },
                )
            }
            is Screen.Games -> key(refocus) { GamesScreen(
                current,
                onDownload = { download -> startDownload(download) },
                onImport = { game ->
                    // Doom-family games are one WAD file; the rest are whole folders.
                    if (io.github.itsretropup.boomdroid.library.GameCatalog.importsAsFolder(game)) folderPicker.launch(null)
                    else importFiles(null)
                },
                onMakeProfile = { game -> screen = Screen.Editor(null, startGame = game) },
                onRemove = { row -> removeGame(row) },
                onBack = { screen = now.returnTo ?: Screen.Launcher },
            ) }
            is Screen.Editor -> {
                val back = { screen = Screen.Launcher }
                ProfileEditor(
                    original = current.book.profiles.firstOrNull { it.id == now.profileId },
                    startGame = now.startGame,
                    data = current,
                    toast = toast,
                    onSave = { profile ->
                        change { it.put(profile) }
                        toast.show("Saved ${profile.name}")
                        back()
                    },
                    onDuplicate = { profile -> duplicateProfile(profile); back() },
                    onDelete = { profile -> deleteProfile(profile); back() },
                    onImport = { game -> importFiles(game) },
                    onOpenGames = {
                        screen = Screen.Games(returnTo = now.copy(startGame = null, gamesBefore = current.games.map { it.game }.toSet()))
                    },
                    gamesBefore = now.gamesBefore,
                    refocus = refocus,
                    onArtChanged = { scans++ },
                    onBack = back,
                )
            }
        }
        // The X menu, over the home page. (If its profile has gone, the menu closes.)
        menuFor?.let { id ->
            val profile = current.book.profiles.firstOrNull { it.id == id }
            if (profile == null) {
                menuFor = null
            } else {
                fun close() { menuFor = null; menuEpoch++ }
                ProfileMenu(
                    profile,
                    onEdit = { menuFor = null; screen = Screen.Editor(profile.id) },
                    onDuplicate = { duplicateProfile(profile); close() },
                    onDelete = { deleteProfile(profile); close() },
                    onClose = { close() },
                )
            }
        }
        folderCopy?.let { CopyProgress(it, onCancel = { copyJob?.cancel() }) }
        downloading?.let { (title, progress) ->
            CopyProgress(
                progress, onCancel = { cancelDownload.set(true) },
                title = "Downloading $title", waiting = "Connecting…",
                cancelDetail = "Stops the download. Nothing is added",
            )
        }
        Toast(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
}

/**
 * The home page: background, top bar, your profile cards and the hint bar.
 * Start opens Settings, Select opens Games.
 */
@Composable
private fun Launcher(
    data: AppData,
    startAt: Int,
    onCursor: (Int) -> Unit,
    onPlay: (Profile) -> Unit,
    onEdit: (Profile) -> Unit,
    onNewProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGames: () -> Unit,
    onReorder: (List<String>) -> Unit,
) {
    // The profile picked up with Y, while you're moving it along the row.
    var moving by remember { mutableStateOf<String?>(null) }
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
                when {
                    event.type == KeyEventType.KeyDown && event.key == Key.ButtonStart -> {
                        moving = null
                        onOpenSettings()
                        true
                    }
                    // Select opens the Games screen (Alex, 2026-12-19). Home had no use for it.
                    event.type == KeyEventType.KeyDown && event.key == Key.ButtonSelect -> {
                        moving = null
                        onOpenGames()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(onGames = { moving = null; onOpenGames() }, onSettings = { moving = null; onOpenSettings() })
            Box(Modifier.weight(1f)) {
                // remember(data): rebuild the covers only when the scan or the profiles change.
                HomeScreen(
                    remember(data) { LibraryCards.profiles(data.book.profiles, data.art, data.folder) },
                    startAt = startAt,
                    onCursor = onCursor,
                    onGlow = { glow = it },
                    onOpen = { card -> card.profile?.let(onPlay) ?: onNewProfile() },
                    onEdit = { card -> card.profile?.let(onEdit) },
                    moving = moving,
                    onMoving = { moving = it },
                    onReorder = onReorder,
                )
            }
            HintBar(if (moving != null) MoveHints else HomeHints)
        }
    }
}

/**
 * Shown while the first scan runs. It holds the cursor (focusable) so B doesn't fall through
 * to Android and close the app while you wait: a screen with nothing focused gets no buttons.
 */
@Composable
private fun Loading(message: String? = null) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(BoomColors.Background)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .focusable(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        BoomLogo(height = LogoSize.Loading)
        BoomText(message ?: "Getting your library ready…", Modifier.padding(top = 20.dp), color = BoomColors.TextDim)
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
