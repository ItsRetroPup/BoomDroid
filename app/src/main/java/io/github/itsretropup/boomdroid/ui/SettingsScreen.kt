package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.CustomFolders
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.ProfileStore
import io.github.itsretropup.boomdroid.library.Shortcuts
import io.github.itsretropup.boomdroid.library.SecondScreenSetting
import io.github.itsretropup.boomdroid.library.FolderMover
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.ui.components.FocusRoom
import io.github.itsretropup.boomdroid.ui.components.BoomLogo
import io.github.itsretropup.boomdroid.ui.components.LogoSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.io.File
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings, opened with Start. For now it has one setting, the BoomDroid folder; milestone 7
 * fills in the rest (touch controls, sounds...).
 *
 * Changing the folder has three stages, kept in one [Stage] value:
 *   List     the settings themselves
 *   Browse   the [FolderBrowser], to pick the new folder
 *   Confirm  "Move your files there?" Move my files / Just switch / Cancel
 *   Moving   a progress line while the files move (then back to List)
 *
 * The saves and shortcuts folders (see [CustomFolders]) use the same browser, with
 * [Stage.Browse.kind] saying which one you're picking. Saves then ask "Move your saves there?"
 * ([Stage.ConfirmSaves]); shortcuts don't need asking, BoomDroid just writes them again in the
 * new folder. Either way [Stage.Switching] does the work.
 *
 * @param onFolderChanged told about the new folder, so the launcher scans it.
 * @param onClose called when you leave Settings. The launcher scans again then, so new box art shows.
 */
@Composable
fun SettingsScreen(onFolderChanged: (File) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf<Stage>(Stage.List) }
    var folder by remember { mutableStateOf(DataFolder.get(context)) }
    // Your own saves and shortcuts folders, or null for "the default inside the BoomDroid folder".
    // Kept as Compose state so the rows redraw the moment one changes.
    var customSaves by remember { mutableStateOf(CustomFolders.custom(CustomFolders.Kind.SAVES)) }
    var customShortcuts by remember { mutableStateOf(CustomFolders.custom(CustomFolders.Kind.SHORTCUTS)) }
    var message by remember { mutableStateOf<String?>(null) }
    // True while the keyboard is typing into the key box: then B belongs to the box (see TextOption).
    var typing by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(SteamGridDb.savedKey(context)) }
    var sounds by remember { mutableStateOf(UiSounds.enabled) }
    // Read fresh each time Settings opens: a game may have changed it (see SecondScreenSetting).
    // null on devices without a second screen, where the row isn't shown.
    var secondScreen by remember {
        mutableStateOf(if (SecondScreenSetting.deviceHasOne(context)) SecondScreenSetting.isOn(context) else null)
    }
    var gameStyle by remember { mutableStateOf(SecondScreenSetting.gameStyle(context)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(BoomColors.Background)
            .onPreviewKeyEvent { event ->
                // B closes Settings from the list, and cancels from the Confirm question.
                // In the browser, the browser handles B itself (up a level), so we leave it be.
                // While files are moving, B does nothing: stopping halfway would be messy.
                if (event.key != Key.ButtonB || stage is Stage.Browse || typing) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) when (stage) {
                    Stage.List -> onClose()
                    Stage.Licences -> stage = Stage.List
                    is Stage.Confirm, is Stage.ConfirmSaves -> stage = Stage.List
                    else -> Unit
                }
                true
            },
    ) {
        Column(Modifier.fillMaxSize().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoomLogo(height = LogoSize.Settings)
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 28.dp), contentAlignment = Alignment.TopCenter) {
                when (val now = stage) {
                    Stage.List -> SettingsList(
                        folder, customSaves, customShortcuts, message, apiKey, sounds,
                        secondScreen = secondScreen,
                        onSecondScreen = {
                            val on = secondScreen != true
                            secondScreen = on
                            SecondScreenSetting.setOn(context, on)
                        },
                        gameStyle = gameStyle,
                        onGameStyle = {
                            gameStyle = !gameStyle
                            SecondScreenSetting.setGameStyle(context, gameStyle)
                        },
                        onChangeFolder = { message = null; stage = Stage.Browse() },
                        onChangeCustom = { kind -> message = null; stage = Stage.Browse(kind) },
                        onKey = { apiKey = it.trim(); SteamGridDb.saveKey(context, apiKey) },
                        onTyping = { typing = it },
                        onSounds = { sounds = !sounds; UiSounds.setEnabled(sounds) },
                        onLicences = { stage = Stage.Licences },
                    )
                    Stage.Licences -> LicencesPage()
                    is Stage.Browse -> if (now.kind != null && folder != null) {
                        val kind = now.kind
                        val root = folder!!
                        FolderBrowser(
                            if (kind == CustomFolders.Kind.SAVES) "Choose a saves folder" else "Choose a shortcuts folder",
                            newFolderName = if (kind == CustomFolders.Kind.SAVES) "BoomDroid Saves" else "BoomDroid",
                            defaultFolder = CustomFolders.defaultFor(kind, root),
                            onPick = { picked ->
                                val problem = CustomFolders.problem(kind, CustomFolders.resolve(kind, root), picked, root)
                                if (problem == null) {
                                    stage = if (kind == CustomFolders.Kind.SAVES) Stage.ConfirmSaves(picked)
                                    else Stage.Switching(kind, picked, move = false)
                                }
                                problem
                            },
                            onCancel = { stage = Stage.List },
                        )
                    } else FolderBrowser(
                        "Choose a new BoomDroid folder",
                        onPick = { picked ->
                            val old = folder
                            val problem = old?.let { FolderMover.problem(it, picked) }
                            if (problem == null) stage = Stage.Confirm(picked)
                            problem
                        },
                        onCancel = { stage = Stage.List },
                    )
                    is Stage.Confirm -> ConfirmMove(
                        now.target,
                        onMove = { stage = Stage.Moving(now.target, move = true) },
                        onSwitch = { stage = Stage.Moving(now.target, move = false) },
                        onCancel = { stage = Stage.List },
                    )
                    is Stage.ConfirmSaves -> ConfirmMove(
                        now.target,
                        onMove = { stage = Stage.Switching(CustomFolders.Kind.SAVES, now.target, move = true) },
                        onSwitch = { stage = Stage.Switching(CustomFolders.Kind.SAVES, now.target, move = false) },
                        onCancel = { stage = Stage.List },
                        title = "Move your saves there?",
                        body = "Moving takes the saved games and engine settings in your saves folder with you. Anything already in the new folder is kept, never overwritten.",
                        moveLabel = "Move my saves",
                        switchDetail = "Leave the old saves where they are and start fresh",
                    )
                    is Stage.Switching -> SwitchingFolder(now, root = folder) { done, result ->
                        if (done) when (now.kind) {
                            CustomFolders.Kind.SAVES -> customSaves = CustomFolders.custom(now.kind)
                            CustomFolders.Kind.SHORTCUTS -> customShortcuts = CustomFolders.custom(now.kind)
                        }
                        message = result
                        stage = Stage.List
                    }
                    is Stage.Moving -> MovingFiles(now, from = folder) { newFolder, result ->
                        if (newFolder != null) {
                            folder = newFolder
                            onFolderChanged(newFolder)
                        }
                        message = result
                        stage = Stage.List
                    }
                }
            }
            HintBar(
                when (stage) {
                    Stage.List -> if (typing) listOf(Hint("Done", "Finish typing")) else listOf(Hint("A", "Change"), Hint("B", "Close"))
                    Stage.Licences -> listOf(Hint("▲ ▼", "Scroll"), Hint("B", "Back"))
                    is Stage.Browse -> listOf(Hint("A", "Select"), Hint("B", "Up a level"))
                    is Stage.Confirm, is Stage.ConfirmSaves -> listOf(Hint("A", "Select"), Hint("B", "Cancel"))
                    is Stage.Moving, is Stage.Switching -> emptyList()
                },
            )
        }
    }
}

/**
 * Where Settings is up to. A "sealed" class is a closed list of kinds, like an enum, except
 * each kind can carry its own information (Confirm knows which folder you picked).
 */
private sealed class Stage {
    data object List : Stage()
    /** [kind] null = the BoomDroid folder itself; otherwise the saves or shortcuts folder. */
    data class Browse(val kind: CustomFolders.Kind? = null) : Stage()
    data object Licences : Stage()
    data class Confirm(val target: File) : Stage()
    data class Moving(val target: File, val move: Boolean) : Stage()
    data class ConfirmSaves(val target: File) : Stage()
    data class Switching(val kind: CustomFolders.Kind, val target: File, val move: Boolean) : Stage()
}

@Composable
private fun SettingsList(
    folder: File?,
    customSaves: File?,
    customShortcuts: File?,
    message: String?,
    apiKey: String,
    sounds: Boolean,
    secondScreen: Boolean?,
    onSecondScreen: () -> Unit,
    gameStyle: Boolean,
    onGameStyle: () -> Unit,
    onChangeFolder: () -> Unit,
    onChangeCustom: (CustomFolders.Kind) -> Unit,
    onKey: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onSounds: () -> Unit,
    onLicences: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val onFocus = { it: Boolean -> if (it) focused = true }
    // Scrolls, because the list is taller than the screen now. The cursor scrolls it into view.
    Column(Modifier.width(820.dp).verticalScroll(rememberScrollState()).padding(vertical = FocusRoom), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoomText("Settings", size = 38.sp, weight = FontWeight.ExtraBold)
        Heading("Storage")
        SettingRow(
            label = "BoomDroid folder",
            value = folder?.path ?: "Not chosen",
            detail = "Games, mods, saves and box art live here",
            requester = first,
            onFocus = onFocus,
            onSelect = onChangeFolder,
        )
        if (folder != null) {
            // "(default)" when it's still the folder inside the BoomDroid folder, so it's clear
            // nothing has been changed.
            SettingRow(
                label = "Saves folder",
                value = customSaves?.path ?: "${CustomFolders.defaultFor(CustomFolders.Kind.SAVES, folder).path} (default)",
                detail = "Saved games and engine settings. Pick your own folder to sync them with other devices",
                requester = null,
                onFocus = onFocus,
                onSelect = { onChangeCustom(CustomFolders.Kind.SAVES) },
            )
            SettingRow(
                label = "Shortcuts folder",
                value = customShortcuts?.path ?: "${CustomFolders.defaultFor(CustomFolders.Kind.SHORTCUTS, folder).path} (default)",
                detail = "One .boomdroid file per profile, for frontends like ES-DE. Point it at your frontend's game folder",
                requester = null,
                onFocus = onFocus,
                onSelect = { onChangeCustom(CustomFolders.Kind.SHORTCUTS) },
            )
        }
        if (secondScreen != null) {
            Heading("Second screen")
            SettingRow(
                label = "Second screen",
                value = if (secondScreen) "On" else "Off",
                detail = "Buttons and the keyboard on the bottom screen while you play. A to switch",
                requester = null,
                onFocus = onFocus,
                onSelect = onSecondScreen,
            )
            // Alex's choice (2026-12-19): the game's own skin by default, with this switch back.
            SettingRow(
                label = "Style",
                value = if (gameStyle) "Game" else "BoomDroid",
                detail = if (gameStyle) "Each game's own colours and artwork, from your game files. A to switch"
                else "BoomDroid's own dark look in every game. A to switch",
                requester = null,
                onFocus = onFocus,
                onSelect = onGameStyle,
            )
        }
        Heading("Box art")
        TextOption(
            "SteamGridDB key (optional: fetches covers for games you add)", apiKey, secret = true,
            placeholder = "None. Free at steamgriddb.com, under Preferences, API",
            onChange = onKey, onTyping = onTyping, onFocused = { focused = true },
        )
        Heading("Sound")
        SettingRow(
            label = "Menu sounds",
            value = if (sounds) "On" else "Off",
            detail = "A soft tick as the cursor moves. A to switch",
            requester = null,
            onFocus = onFocus,
            onSelect = onSounds,
        )
        Heading("About")
        SettingRow(
            label = "Licences",
            value = "",
            detail = "Raze and the Build licence, the other engines and fonts",
            requester = null,
            onFocus = onFocus,
            onSelect = onLicences,
        )
        message?.let { BoomText(it, Modifier.padding(top = 6.dp), size = 16.sp, color = BoomColors.TextDim, maxLines = 3) }
        Spacer(Modifier.height(16.dp))   // room under the last row for its focus outline
    }
    FocusOnStart(first, key = Unit) { focused }
}

/**
 * The licence notices (assets/licenses/NOTICES.txt) followed by the Build licence in full.
 * It takes the cursor itself so the D-pad up and down scroll it: plain text has nothing to focus.
 */
@Composable
private fun LicencesPage() {
    val context = LocalContext.current
    val text = remember {
        listOf("NOTICES.txt", "BUILDLIC.TXT").joinToString("\n\n----------------------------------------\n\n") { name ->
            runCatching { context.assets.open("licenses/$name").bufferedReader().use { it.readText() } }.getOrDefault("(couldn't read $name)")
        }
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val me = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { me.requestFocus() } }
    Column(
        Modifier
            .width(820.dp)
            .focusRequester(me)
            .focusable()
            .onPreviewKeyEvent { event ->
                val step = when (event.key) { Key.DirectionDown -> 220f; Key.DirectionUp -> -220f; else -> return@onPreviewKeyEvent false }
                if (event.type == KeyEventType.KeyDown) scope.launch { scroll.animateScrollBy(step) }
                true
            }
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoomText("Licences", size = 38.sp, weight = FontWeight.ExtraBold)
        BoomText(text, size = 15.sp, color = BoomColors.TextDim, maxLines = Int.MAX_VALUE)
    }
}

@Composable
private fun Heading(text: String) {
    BoomText(text, Modifier.padding(top = 14.dp), size = 15.sp, weight = FontWeight.Bold, color = BoomColors.Kicker)
}

/** A setting: its name and explanation on the left, its current value on the right. */
@Composable
private fun SettingRow(
    label: String,
    value: String,
    detail: String,
    requester: FocusRequester?,
    onFocus: (Boolean) -> Unit,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Row(
        Modifier
            .fillMaxWidth()
            // A little space around the row so scrolling to it brings its outline fully into view.
            .padding(vertical = 5.dp)
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; onFocus(it) }, onSelect = onSelect, focusRequester = requester)
            .background(BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BoomText(label, size = 21.sp, weight = FontWeight.SemiBold)
            BoomText(detail, Modifier.padding(top = 3.dp), size = 15.sp, color = BoomColors.TextDim)
        }
        BoomText(value, Modifier.padding(start = 20.dp), size = 16.sp, color = BoomColors.TextDim)
    }
}

/**
 * "Move your files there?" with three buttons, Move first because it's what most people want.
 * The words have defaults for the BoomDroid folder; the saves folder passes its own.
 */
@Composable
private fun ConfirmMove(
    target: File,
    onMove: () -> Unit,
    onSwitch: () -> Unit,
    onCancel: () -> Unit,
    title: String = "Move your files there?",
    body: String = "Moving takes your games, mods, saves, settings and box art with you. Anything already in the new folder is kept, never overwritten.",
    moveLabel: String = "Move my files",
    switchDetail: String = "Leave the old folder as it is and start the new one fresh",
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    Column(Modifier.width(820.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoomText(title, size = 34.sp, weight = FontWeight.ExtraBold)
        BoomText(
            "New folder: ${target.path}",
            size = 17.sp, color = BoomColors.TextDim, maxLines = 2,
        )
        BoomText(
            body,
            Modifier.padding(bottom = 10.dp),
            size = 17.sp, color = BoomColors.TextDim, maxLines = 3,
        )
        ChoiceButton(moveLabel, "Recommended", first, { anyFocused = true }, onMove)
        ChoiceButton("Just switch", switchDetail, null, { anyFocused = true }, onSwitch)
        ChoiceButton("Cancel", "Keep the folder you have", null, { anyFocused = true }, onCancel)
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

@Composable
private fun ChoiceButton(label: String, detail: String, requester: FocusRequester?, onFocused: () -> Unit, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            // Same look as the wizard's big button: white with dark text when the cursor is on it.
            .background(if (focused) BoomColors.Text else BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoomText(label, Modifier.weight(1f), size = 20.sp, weight = FontWeight.Bold, color = if (focused) BoomColors.OnWhite else BoomColors.Text)
        BoomText(detail, size = 15.sp, color = if (focused) BoomColors.OnWhite else BoomColors.TextDim)
    }
}

/**
 * Does the change: creates the new folder's subfolders, moves the files if asked, then
 * remembers the new folder. [onDone] gets the new folder (null if it failed) and a message.
 */
@Composable
private fun MovingFiles(stage: Stage.Moving, from: File?, onDone: (File?, String) -> Unit) {
    val context = LocalContext.current
    var progress by remember { mutableStateOf("Getting ready…") }
    LaunchedEffect(stage) {
        // Off the main thread (Dispatchers.IO), so the screen keeps drawing while files copy.
        val outcome = runCatching {
            withContext(Dispatchers.IO) {
                // The new folder is only remembered at the very end, once everything has moved.
                // If something goes wrong halfway, BoomDroid keeps using the old folder.
                if (!DataFolder.prepare(stage.target)) error("Couldn't create folders in ${stage.target.path}.")
                val result = if (stage.move && from != null) {
                    FolderMover.move(from, stage.target) { done, total -> progress = "Moving files… $done of $total" }
                } else {
                    null
                }
                if (!DataFolder.choose(context, stage.target)) error("Couldn't save the new folder.")
                result
            }
        }
        outcome
            .onSuccess { result ->
                val note = when {
                    result == null -> "Now using ${stage.target.path}. Your old folder was left as it was."
                    result.skipped == 0 -> "Moved ${result.moved} files to ${stage.target.path}."
                    else -> "Moved ${result.moved} files. ${result.skipped} were already in the new folder, so their old copies were left in ${from?.path}."
                }
                onDone(stage.target, note)
            }
            .onFailure {
                val partly = if (stage.move) " Some files may already be in the new folder; nothing was deleted without a finished copy." else ""
                onDone(null, "Couldn't change folder: ${it.message}. BoomDroid is still using ${from?.path}.$partly")
            }
    }
    Column(Modifier.width(820.dp)) {
        BoomText(if (stage.move) "Moving your files" else "Switching folder", size = 34.sp, weight = FontWeight.ExtraBold)
        BoomText(progress, Modifier.padding(top = 12.dp), size = 18.sp, color = BoomColors.TextDim)
        BoomText("Please keep BoomDroid open until this finishes.", Modifier.padding(top = 8.dp), size = 15.sp, color = BoomColors.TextQuiet)
    }
}

/**
 * Changes the saves or shortcuts folder: makes the new folder, moves the saves if asked (or
 * writes the shortcuts there), and only then remembers it. [onDone] gets whether it worked and
 * a message for the list.
 */
@Composable
private fun SwitchingFolder(stage: Stage.Switching, root: File?, onDone: (Boolean, String) -> Unit) {
    var progress by remember { mutableStateOf("Getting ready…") }
    LaunchedEffect(stage) {
        val outcome = runCatching {
            withContext(Dispatchers.IO) {
                val home = root ?: error("Choose a BoomDroid folder first.")
                val old = CustomFolders.resolve(stage.kind, home)
                val target = stage.target
                if (!target.isDirectory && !target.mkdirs()) error("Couldn't create ${target.path}.")
                if (!target.canWrite()) error("BoomDroid can't write to ${target.path}.")
                val result = when (stage.kind) {
                    CustomFolders.Kind.SAVES ->
                        if (stage.move) FolderMover.moveSaves(old, target) { done, total -> progress = "Moving saves… $done of $total" } else null
                    CustomFolders.Kind.SHORTCUTS -> {
                        // New ones first, then remove the old ones: if writing fails, the old
                        // shortcuts are still where your frontend expects them.
                        Shortcuts.sync(target, ProfileStore.load(home).profiles)
                        Shortcuts.clear(old)
                        null
                    }
                }
                // Picking the default folder (by "Use the default folder" or by browsing to it)
                // is remembered as "no custom folder", so it keeps following the BoomDroid folder.
                val isDefault = target.canonicalFile == CustomFolders.defaultFor(stage.kind, home).canonicalFile
                CustomFolders.set(stage.kind, if (isDefault) null else target)
                result
            }
        }
        val what = if (stage.kind == CustomFolders.Kind.SAVES) "Saves" else "Shortcuts"
        outcome
            .onSuccess { result ->
                onDone(true, when {
                    stage.kind == CustomFolders.Kind.SHORTCUTS -> "Shortcuts now go in ${stage.target.path}. The old ones were removed."
                    result == null -> "$what now go in ${stage.target.path}. Your old saves were left where they were."
                    result.skipped == 0 -> "Moved ${result.moved} files. Saves now go in ${stage.target.path}."
                    else -> "Moved ${result.moved} files. ${result.skipped} were already in the new folder, so their old copies were left behind."
                })
            }
            .onFailure {
                val partly = if (stage.move) " Some saves may already be in the new folder; nothing was deleted without a finished copy." else ""
                onDone(false, "Couldn't change the ${stage.kind.label}: ${it.message} BoomDroid is still using the old one.$partly")
            }
    }
    Column(Modifier.width(820.dp)) {
        BoomText(if (stage.move) "Moving your saves" else "Switching folder", size = 34.sp, weight = FontWeight.ExtraBold)
        BoomText(progress, Modifier.padding(top = 12.dp), size = 18.sp, color = BoomColors.TextDim)
        BoomText("Please keep BoomDroid open until this finishes.", Modifier.padding(top = 8.dp), size = 15.sp, color = BoomColors.TextQuiet)
    }
}
