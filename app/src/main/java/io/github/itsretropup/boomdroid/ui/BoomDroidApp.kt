package io.github.itsretropup.boomdroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.engine.CommandLine
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.EntryState
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.buildLibrary
import io.github.itsretropup.boomdroid.library.db.GameFile
import io.github.itsretropup.boomdroid.library.db.Profile
import io.github.itsretropup.boomdroid.library.mods
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import io.github.itsretropup.boomdroid.ui.theme.BoomOrange
import kotlinx.coroutines.launch

/**
 * Which screen is showing. A `sealed interface` is a closed list of choices: the compiler
 * knows every kind of Screen, so a `when` over them must handle each one.
 * Screens that show one thing carry what they need to find it (the game, or a profile's id).
 */
sealed interface Screen {
    data object Games : Screen
    data class Game(val game: KnownGame) : Screen
    data class EditProfile(val profileId: Long) : Screen
    data class AddMod(val profileId: Long) : Screen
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
)

/**
 * The whole launcher UI: a header, the current screen, and a status line at the bottom.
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
    notice: String?,
    onDismissNotice: () -> Unit,
    actions: AppActions,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Games) }
    val screen = stack.last()
    var status by remember { mutableStateOf<LaunchStatus>(LaunchStatus.Idle) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val library = buildLibrary(files)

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
    BackHandler(enabled = stack.size > 1) { back() }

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
            // A locked game: open the file picker so the player can import it.
            EntryState.Locked -> actions.import()
        }
    }

    // The profile a screen is about, looked up fresh from the database list each time.
    // If it's gone (just deleted), go back instead of showing nothing.
    fun profileFor(id: Long): Profile? = profiles.firstOrNull { it.id == id }

    // The kinds of file in a profile (to work out which engine it plays in).
    fun modKinds(profile: Profile): List<FileKind> =
        profile.modIds.mapNotNull { id -> files.firstOrNull { it.id == id }?.kind }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = title(screen, profiles),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = BoomOrange,
            )
            Text(
                text = if (stack.size > 1) "Up/Down to move, A to select, B to go back"
                else "Up/Down to move, A to select",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.Games -> GameListScreen(
                        entries = library,
                        profiles = profiles,
                        modCount = mods(files).size,
                        onOpen = { openEntry(it) },
                        onImport = actions.import,
                        onChangeFolder = actions.changeFolder,
                    )

                    is Screen.Game -> {
                        val entry = library.first { it.game == screen.game }
                        GameScreen(
                            entry = entry,
                            profiles = profiles.filter { it.game == screen.game },
                            modName = { id -> files.firstOrNull { it.id == id }?.displayName },
                            engineOf = { profile -> CommandLine.engineFor(screen.game, profile?.let(::modKinds).orEmpty()) },
                            onPlay = { profile -> play(entry, profile) },
                            onEdit = { profile -> open(Screen.EditProfile(profile.id)) },
                            onNewProfile = {
                                scope.launch { open(Screen.EditProfile(actions.createProfile(screen.game))) }
                            },
                        )
                    }

                    is Screen.EditProfile -> {
                        val profile = profileFor(screen.profileId)
                        if (profile == null) {
                            // The database list may not include a brand-new profile for a
                            // split second; it appears on the next update.
                            Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            val entry = library.first { it.game == profile.game }
                            ProfileScreen(
                                profile = profile,
                                engine = CommandLine.engineFor(profile.game, modKinds(profile)),
                                // The profile's mods, in load order, skipping any whose file is gone.
                                mods = profile.modIds.mapNotNull { id -> files.firstOrNull { it.id == id } },
                                onPlay = { play(entry, profile) },
                                onChange = { changed -> scope.launch { actions.saveProfile(changed) } },
                                onAddMod = { open(Screen.AddMod(profile.id)) },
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
                        val profile = profileFor(screen.profileId)
                        if (profile != null) {
                            val candidates = mods(files).filter { it.id !in profile.modIds }
                            AddModScreen(
                                available = candidates,
                                // Adding a PK3 to a Doom profile moves it to UZDoom; say so.
                                switchesEngine = { file ->
                                    file.kind == FileKind.PK3 &&
                                        CommandLine.engineFor(profile.game, modKinds(profile)) == Engine.CHOCOLATE_DOOM
                                },
                                onPick = { file ->
                                    scope.launch {
                                        val before = CommandLine.engineFor(profile.game, modKinds(profile))
                                        val changed = profile.withMod(file.id)
                                        actions.saveProfile(changed)
                                        back()
                                        message = if (CommandLine.engineFor(changed.game, modKinds(changed)) != before)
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

            Text(
                text = statusLine(status, notice ?: message, screen),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/** The big orange heading: "BoomDroid", the game's name, or the profile's name. */
private fun title(screen: Screen, profiles: List<Profile>): String = when (screen) {
    Screen.Games -> "BoomDroid"
    is Screen.Game -> screen.game.title
    is Screen.EditProfile -> profiles.firstOrNull { it.id == screen.profileId }?.name ?: "Profile"
    is Screen.AddMod -> "Add a mod"
}

/** What the launcher is doing right now, shown in the status line. */
private sealed interface LaunchStatus {
    data object Idle : LaunchStatus
    data object Preparing : LaunchStatus
    data class Failed(val reason: String) : LaunchStatus
}

/**
 * The line at the bottom. The most urgent thing wins: a launch in progress or failing, then
 * a message (like an import result), then a hint for the current screen.
 */
private fun statusLine(status: LaunchStatus, message: String?, screen: Screen): String = when {
    status == LaunchStatus.Preparing -> "Starting..."
    status is LaunchStatus.Failed -> "Couldn't start: ${status.reason}"
    message != null -> message
    else -> when (screen) {
        Screen.Games -> "Pick a game, or import your own."
        is Screen.Game -> "In game: Start opens the menu, B backs out of it."
        is Screen.EditProfile -> "Use ▲ and ▼ to change the order. Changes save by themselves."
        is Screen.AddMod -> "The mod you pick loads after the ones already in the profile."
    }
}

/** Shows the launcher in Android Studio's design view without running the app. */
@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun BoomDroidAppPreview() {
    BoomDroidTheme {
        BoomDroidApp(files = emptyList(), profiles = emptyList(), notice = null, onDismissNotice = {}, actions = AppActions())
    }
}
