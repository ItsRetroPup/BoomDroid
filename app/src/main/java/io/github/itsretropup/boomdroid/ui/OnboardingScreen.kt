package io.github.itsretropup.boomdroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.ui.theme.Accent
import java.io.File

/**
 * Where the wizard is. MainActivity owns this and moves it along; the screen just shows it.
 * (The same "screens report, someone else decides" idea as AppActions.)
 */
sealed interface SetupStep {
    /** Pick a folder. [message] explains why we're back here, if something went wrong. */
    data class Choose(val message: String? = null) : SetupStep
    /** The folder needs a permission BoomDroid doesn't have yet. */
    data class NeedsPermission(val folder: File) : SetupStep
    /** Moving files and scanning. [fraction] is 0 to 1, or null while just scanning. */
    data class Working(val line: String, val fraction: Float?) : SetupStep
    data class Done(val folder: File, val moved: Int, val found: Int) : SetupStep
    /** Optional last step: enter a SteamGridDB API key for artwork. */
    data object ArtworkKey : SetupStep
}

/**
 * The onboarding wizard: choose BoomDroid's data folder.
 *
 *   Choose a data folder
 *     Internal storage   /storage/emulated/0/BoomDroid
 *     SD card            /storage/1A2B-3C4D/BoomDroid
 *     Choose another folder...
 *     Keep files inside the app
 *   (permission)  ->  Moving your files... [=====    ]  ->  All set: 3 games and 5 mods
 *
 * It runs on first launch, and again from "Data folder" at the bottom of the game list.
 * [isFirstRun] decides whether B can back out of it (not on first run: there's nowhere to go).
 */
@Composable
fun OnboardingScreen(
    step: SetupStep,
    current: File?,
    suggestions: List<DataFolder.Suggestion>,
    isFirstRun: Boolean,
    onPick: (File) -> Unit,
    onPickOther: () -> Unit,
    onKeepInApp: () -> Unit,
    onGrant: () -> Unit,
    /** Opens the optional SteamGridDB step; null hides it (a key is already set). */
    onSetUpArtwork: (() -> Unit)?,
    /** Saves the key from that step and finishes. */
    onSaveKey: (String) -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(enabled = !isFirstRun && step !is SetupStep.Working) { onCancel() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isFirstRun) {
                BoomLogo(height = 72.dp)
                BoomTitle("Welcome", size = 28.sp)
            } else {
                BoomTitle("Data folder")
            }
            when (step) {
                is SetupStep.Choose -> ChooseStep(step, current, suggestions, isFirstRun, onPick, onPickOther, onKeepInApp)
                is SetupStep.NeedsPermission -> PermissionStep(step, onGrant)
                is SetupStep.Working -> WorkingStep(step)
                is SetupStep.Done -> DoneStep(step, onSetUpArtwork, onFinish)
                SetupStep.ArtworkKey -> ArtworkKeyStep(onSaveKey, onFinish)
            }
        }
    }
}

@Composable
private fun ChooseStep(
    step: SetupStep.Choose,
    current: File?,
    suggestions: List<DataFolder.Suggestion>,
    isFirstRun: Boolean,
    onPick: (File) -> Unit,
    onPickOther: () -> Unit,
    onKeepInApp: () -> Unit,
) {
    Body(
        if (isFirstRun) {
            "Choose one folder for all your BoomDroid files: games, mods, saves and settings. " +
                "BoomDroid makes iwads, mods, saves and configs folders inside it, and adds any " +
                "games and mods already in there. You can put files in it yourself, over USB or " +
                "with a file manager."
        } else {
            "Everything moves to the folder you pick, including your saves." +
                (current?.let { "\nNow: ${it.absolutePath}" } ?: "")
        },
    )
    step.message?.let { Body(it, color = Accent) }
    suggestions.forEachIndexed { i, suggestion ->
        ListCard(
            title = suggestion.label,
            subtitle = suggestion.folder.absolutePath,
            badge = if (i == 0) "Recommended" else "Use",
            focusFirst = i == 0,
            onSelect = { onPick(suggestion.folder) },
        )
    }
    ListCard(
        title = "Choose another folder",
        subtitle = "Browse to any folder on this device or an SD card",
        badge = "Browse",
        onSelect = onPickOther,
    )
    ListCard(
        title = "Keep files inside the app",
        subtitle = "No permission needed, but Android deletes them if you uninstall BoomDroid",
        badge = "Use",
        onSelect = onKeepInApp,
    )
}

@Composable
private fun PermissionStep(step: SetupStep.NeedsPermission, onGrant: () -> Unit) {
    Body(
        "To keep files in ${step.folder.absolutePath}, BoomDroid needs permission to use your " +
            "storage. The game engines open their files directly, the way they do on a PC, " +
            "and Android only allows that outside an app's own folder with this permission.",
    )
    Body("On the next screen, turn on \"Allow access to manage all files\", then press Back.")
    ListCard(
        title = "Give permission",
        subtitle = "Opens Android's settings for BoomDroid",
        badge = "Open",
        focusFirst = true,
        onSelect = onGrant,
    )
}

@Composable
private fun WorkingStep(step: SetupStep.Working) {
    Body(step.line)
    val fraction = step.fraction
    if (fraction != null) {
        LinearProgressIndicator(progress = { fraction }, color = Accent)
    } else {
        LinearProgressIndicator(color = Accent)
    }
}

@Composable
private fun DoneStep(step: SetupStep.Done, onSetUpArtwork: (() -> Unit)?, onFinish: () -> Unit) {
    val moved = if (step.moved == 0) "" else "Moved ${plural(step.moved, "file")} there. "
    val found = if (step.found == 0) "No new games or mods found." else "Found ${plural(step.found, "new game or mod", "new games and mods")}."
    Body("All set. BoomDroid's files live in ${step.folder.absolutePath}.\n$moved$found")
    ListCard(title = "Start", badge = "Go", focusFirst = true, onSelect = onFinish)
    if (onSetUpArtwork != null) {
        ListCard(
            title = "Artwork from SteamGridDB (optional)",
            subtitle = "Enter your free SteamGridDB API key to pick box art for games and profiles",
            badge = "Set up",
            onSelect = onSetUpArtwork,
        )
    }
}

/**
 * The optional SteamGridDB step: type (or paste) the key, press Done. Skip leaves it for
 * later; it's in Settings too.
 */
@Composable
private fun ArtworkKeyStep(onSaveKey: (String) -> Unit, onFinish: () -> Unit) {
    Body(
        "SteamGridDB is a free community site of game artwork, with pictures for Doom, Heretic, " +
            "Hexen and many Doom mods. Make a free account and an API key at " +
            "${SteamGridDb.KEY_PAGE}, then enter the key here. It stays on this device. " +
            "Without one, tiles show each game's own title screen.",
    )
    TextEntry("SteamGridDB API key", "") { key -> onSaveKey(key) }
    ListCard(title = "Skip for now", subtitle = "You can add it later in Settings", onSelect = onFinish)
}

@Composable
private fun Body(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
}

private fun plural(n: Int, one: String, many: String = one + "s") = if (n == 1) "1 $one" else "$n $many"
