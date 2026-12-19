package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.engine.Engine
import io.github.itsretropup.boomdroid.engine.UzDoom
import io.github.itsretropup.boomdroid.engine.ButtonMap
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.GameFamily
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.ModRef
import io.github.itsretropup.boomdroid.library.Mods
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.library.QuakeGames
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.ui.components.FocusRoom
import io.github.itsretropup.boomdroid.ui.components.BoxArt
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.CrumbBar
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import io.github.itsretropup.boomdroid.ui.theme.BoomFonts
import java.io.File

/** The wizard's seven steps. LB and RB move between them; the pills along the top show where you are. */
private enum class EditStep(val label: String) { Game("Game"), Engine("Engine"), Mods("Mods"), Options("Options"), Buttons("Buttons"), Art("Box art"), Name("Name") }

/**
 * The steps of the wizard for [game]. A Build or Wolfenstein game has only one engine (Raze or
 * ECWolf), so choosing it would be a button press with one answer: that step is skipped. (The
 * pills still show "Engine: Raze" or "Engine: ECWolf", so you can see what will run.)
 */
private fun stepsFor(game: KnownGame): List<EditStep> =
    EditStep.entries.filter { it != EditStep.Engine || game.family == GameFamily.DOOM }

private fun nextStep(step: EditStep, game: KnownGame): EditStep =
    stepsFor(game).let { steps -> steps.getOrElse(steps.indexOf(step) + 1) { step } }

private fun previousStep(step: EditStep, game: KnownGame): EditStep =
    stepsFor(game).let { steps -> steps.getOrElse(steps.indexOf(step) - 1) { step } }

/** Doom's five skill levels, for "Start on skill". Index 0 means "show the title screen as usual". */
private val SKILLS = listOf("Title screen as usual", "I'm too young to die", "Hey, not too rough", "Hurt me plenty", "Ultra-Violence", "Nightmare!")

/** Wolfenstein 3D's (and Spear of Destiny's) four skill levels, the same way round. */
private val QUAKE_SKILLS = listOf("As the game asks", "Easy", "Normal", "Hard", "Nightmare")
private val WOLF_SKILLS = listOf("Title screen as usual", "Can I play, Daddy?", "Don't hurt me.", "Bring 'em on!", "I am Death incarnate!")

/**
 * Create or edit a profile: the home page's "+ New profile" card, and X on a profile card.
 * A wizard in seven steps: Game, Engine, Mods (and their order), Options, Buttons, Box art, Name. Start
 * saves from any step.
 *
 * (The name comes last so BoomDroid can suggest one from the mods you picked: add
 * brutalv21.pk3 and the name starts as "Brutal".)
 *
 * Everything you change goes into [draft], a copy of the profile kept on this screen.
 * Nothing is saved until you press Start (or "Save profile"), so B back out of the wizard
 * leaves the real profile as it was. The one exception is the box art picture, which is
 * written to its file as soon as you pick it; backing out of a NEW profile deletes it again.
 *
 * @param original the profile being edited, or null for a new one.
 * @param startGame for a new profile made from the Games screen: the game it starts with. The
 *   wizard then opens on the step after Game, since the game is already chosen (B goes back to it).
 * @param onImport copy a mod file in from this device, into the given game's mods folder.
 * @param onOpenGames open the Games screen to add or download a game ("Add or download games").
 *   B there comes back to this wizard.
 * @param gamesBefore when back from the Games screen: the games you had before going there, so
 *   the cursor can land on one you just added (or on the "Add or download games" row again).
 * @param refocus changes when something covered the wizard (the copy panel): the step is built again, so the cursor comes back.
 * @param onMoveMod move a mod that sits loose in mods/ into the given game's folder.
 * @param onArtChanged a cover picture changed on disk, so the app should read the art again.
 */
@Composable
fun ProfileEditor(
    original: Profile?,
    startGame: KnownGame? = null,
    data: AppData,
    toast: ToastState,
    onSave: (Profile) -> Unit,
    onDuplicate: (Profile) -> Unit,
    onDelete: (Profile) -> Unit,
    onImport: (KnownGame) -> Unit,
    onOpenGames: () -> Unit,
    gamesBefore: Set<KnownGame>? = null,
    refocus: Int,
    onMoveMod: (ModFile, KnownGame) -> Unit,
    onArtChanged: () -> Unit,
    onBack: () -> Unit,
) {
    var draft by remember {
        mutableStateOf(
            original ?: (startGame ?: data.games.firstOrNull()?.game ?: KnownGame.DOOM2).let { game ->
                // UZDoom for the Doom family (the modern choice), Raze for a Build game, ECWolf for Wolfenstein.
                Profile(game = game, name = "", engine = if (Engine.UZDOOM in game.engines) Engine.UZDOOM else game.engines.first())
            },
        )
    }
    var step by remember { mutableStateOf(if (original == null && startGame != null) nextStep(EditStep.Game, startGame) else EditStep.Game) }
    // True while the on-screen keyboard is typing into a box: then every button goes to the box.
    var typing by remember { mutableStateOf(false) }
    // The position in the load order of the mod being moved, or null when none is.
    var moving by remember { mutableStateOf<Int?>(null) }
    // Names are unique across the home page, so two cards are never both called "Brutal".
    val taken = data.book.profiles.filter { it.id != draft.id }.map { it.name }
    // The name BoomDroid filled in for you on the Name step, or null if it hasn't (or you typed
    // your own). While the name is still that suggestion, it follows the game and mods: open the
    // Name step with Doom II picked, go back and pick Doom, and the name becomes "Doom" too.
    // Before, it stayed "Doom II" (found on the Thor).
    var autoName by remember { mutableStateOf<String?>(null) }
    val suggestion = suggestedName(draft, data, taken)
    LaunchedEffect(suggestion) {
        if (autoName != null && draft.name == autoName) {
            draft = draft.copy(name = suggestion)
            autoName = suggestion
        }
    }

    /** Leaves without saving. A NEW profile's cover picture is deleted, so nothing is left behind. */
    fun leave() {
        if (original == null) Art.profileFile(data.folder, draft.id).delete()
        onBack()
    }

    fun save() {
        val name = draft.name.trim().ifEmpty { suggestedName(draft, data, taken) }
        onSave(draft.copy(name = name))
    }

    /** Moves the mod at [from] one place up (-1) or down (+1) in the load order. */
    fun shift(from: Int, by: Int) {
        val to = from + by
        if (to !in draft.mods.indices) return
        val list = draft.mods.toMutableList()
        list.add(to, list.removeAt(from))
        draft = draft.copy(mods = list)
        moving = to
    }

    val (artTop, _) = LibraryCards.colours(draft.game)
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(BoomColors.Background)
                drawRect(
                    Brush.radialGradient(
                        0f to lerp(artTop, BoomColors.Background, 0.1f),
                        0.45f to lerp(artTop, BoomColors.Background, 0.7f),
                        1f to BoomColors.Background,
                        center = Offset(size.width * 0.78f, size.height * 0.1f),
                        radius = size.width * 0.75f,
                    ),
                )
            }
            // The form's buttons, seen before whatever has the cursor (see BoomDroidApp).
            .onPreviewKeyEvent { event ->
                if (typing) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                val up = event.type == KeyEventType.KeyUp
                val held = moving
                if (held != null) {
                    // Moving a mod: up and down move it, A or B put it down. Every other button
                    // is swallowed, so the cursor can't wander off while you hold a mod.
                    when (event.key) {
                        Key.DirectionUp -> if (down) shift(held, -1)
                        Key.DirectionDown -> if (down) shift(held, +1)
                        Key.ButtonA, Key.ButtonB -> if (up) moving = null
                    }
                    return@onPreviewKeyEvent true
                }
                when (event.key) {
                    Key.ButtonL1 -> { if (down) step = previousStep(step, draft.game); true }
                    Key.ButtonR1 -> { if (down) step = nextStep(step, draft.game); true }
                    Key.ButtonStart -> { if (up) save(); true }
                    Key.ButtonB -> {
                        if (up) { if (step == EditStep.Game) leave() else step = previousStep(step, draft.game) }
                        true
                    }
                    else -> false
                }
            },
    ) {
        // The hints for the bar at the bottom. The Mods step sets its own as the cursor moves.
        var hints by remember { mutableStateOf(emptyList<Hint>()) }
        LaunchedEffect(step) {
            hints = when (step) {
                EditStep.Game, EditStep.Engine -> listOf(Hint("A", "Choose"))
                EditStep.Mods, EditStep.Art -> emptyList()
                EditStep.Options, EditStep.Name -> listOf(Hint("A", "Select"))
                EditStep.Buttons -> listOf(Hint("A", "Change"), Hint("X", "No button"))
            }
        }
        Column(Modifier.fillMaxSize()) {
            CrumbBar(listOf(original?.name ?: "New profile"))
            Column(Modifier.weight(1f).padding(start = 56.dp, end = 56.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                StepPills(step, draft)
                // key(step): each step is built fresh, so its cursor starts on its first item.
                key(step, refocus) {
                    when (step) {
                        EditStep.Game -> GameStep(draft, data, onOpenGames = onOpenGames, gamesBefore = gamesBefore) { chosen ->
                            // Mods live in one folder per game, so another game starts with no mods.
                            // And if the new game can't run on the chosen engine, the first engine that can.
                            draft = if (chosen == draft.game) draft else draft.copy(
                                game = chosen,
                                mods = emptyList(),
                                engine = if (draft.engine in chosen.engines) draft.engine else chosen.engines.first(),
                            )
                            step = nextStep(EditStep.Game, chosen)
                        }
                        EditStep.Engine -> EngineStep(draft, data) { engine ->
                            draft = draft.copy(engine = engine)
                            step = EditStep.Mods
                        }
                        EditStep.Mods -> if (draft.game.family == GameFamily.QUAKE) QuakeModsStep(
                            draft, data,
                            onChange = { draft = it },
                            setHints = { hints = it },
                            onNext = { step = EditStep.Options },
                        ) else ModsStep(
                            draft, data, moving, toast, { onImport(draft.game) }, onMoveMod,
                            onChange = { draft = it },
                            onPickUp = { moving = it },
                            setHints = { hints = it },
                            onNext = { step = EditStep.Options },
                        )
                        EditStep.Options -> OptionsStep(
                            draft, editing = original != null,
                            onChange = { draft = it },
                            onTyping = { typing = it },
                            onDuplicate = { onDuplicate(draft) },
                            onDelete = { onDelete(draft) },
                            onResetDisplay = {
                                // Only this profile's UZDoom settings file (F1).
                                if (UzDoom.resetDisplay(data.folder, draft.id)) toast.show("Console text and menu size reset for this profile")
                                else toast.show("Nothing to reset yet: this profile starts with BoomDroid's settings")
                            },
                            onNext = { step = EditStep.Buttons },
                        )
                        EditStep.Buttons -> ButtonsStep(
                            draft, toast,
                            onChange = { draft = it },
                            onNext = { step = EditStep.Art },
                        )
                        EditStep.Art -> ArtStep(
                            draft, data,
                            onTyping = { typing = it },
                            onChanged = onArtChanged,
                            setHints = { hints = it },
                            onNext = { step = EditStep.Name },
                        )
                        EditStep.Name -> NameStep(
                            draft, suggestion = suggestion,
                            onChange = { draft = it },
                            onSuggestionUsed = { autoName = it },
                            onTyping = { typing = it },
                            onSave = ::save,
                        )
                    }
                }
            }
            HintBar(
                when {
                    typing -> listOf(Hint("Done", "Finish typing"), Hint("B", "Finish typing"))
                    moving != null -> listOf(Hint("D-pad", "Move up or down"), Hint("A", "Drop"))
                    else -> hints + listOf(Hint("Start", "Save profile"), Hint("LB / RB", "Steps"), Hint("B", "Back"))
                },
            )
        }
    }
}

/**
 * The name BoomDroid offers when you leave it blank: from the first mod ("brutalv21.pk3" ->
 * "Brutal"), or the game's own name for a profile without mods. " 2", " 3"... are added if the
 * profile already has that name.
 */
private fun suggestedName(draft: Profile, data: AppData, taken: List<String>): String {
    val firstMod = draft.mods.firstOrNull { it.enabled }?.let { File(it.path).name }
    val base = firstMod?.let(Mods::suggestName)
        ?: draft.game.title
    if (base !in taken) return base
    var n = 2
    while ("$base $n" in taken) n++
    return "$base $n"
}

/** "✓ Engine: UZDoom  2 · Mods  3 · Options  4 · Name": the steps, and what you chose in each. */
@Composable
private fun StepPills(current: EditStep, draft: Profile) {
    // Seven steps plus summaries ("Buttons: 3 changed") only just fit across the screen, so
    // the pills are a little more compact than the rest of the wizard (F1).
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (step in EditStep.entries) {
            val now = step == current
            val done = step.ordinal < current.ordinal
            val summary = when (step) {
                EditStep.Engine -> ": ${draft.engine.displayName}"
                EditStep.Mods -> if (draft.mods.isEmpty()) "" else ": ${draft.mods.size}"
                EditStep.Buttons -> ButtonMap.changedCount(draft.engine, draft.alwaysRun, draft.buttons).let { if (it == 0) "" else ": $it changed" }
                else -> ""
            }
            BoomText(
                (if (done) "✓ " else "") + "${step.ordinal + 1} · ${step.label}" + summary,
                Modifier
                    .background(
                        when { now -> BoomColors.Text; done -> BoomColors.Text.copy(alpha = 0.1f); else -> Color.Transparent },
                        RoundedCornerShape(18.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                size = 15.sp,
                weight = FontWeight.SemiBold,
                color = when { now -> BoomColors.OnWhite; done -> BoomColors.TextDim; else -> BoomColors.TextQuiet },
            )
        }
    }
}

// --- Step 1: game -------------------------------------------------------------------

/**
 * Which game this profile plays: one of the games BoomDroid found in iwads/, under a heading for
 * each family ("Doom", "Build"). The cursor starts on the profile's current game. Adding games
 * happens on the Games screen now (milestone G3), so the last row just opens it.
 */
@Composable
private fun GameStep(draft: Profile, data: AppData, onOpenGames: () -> Unit, gamesBefore: Set<KnownGame>?, onChoose: (KnownGame) -> Unit) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // The games under their family's heading, in the order of the families. A family nobody has a game of is left out.
    val groups = GameFamily.entries
        .map { family -> family to data.games.filter { it.game.family == family } }
        .filter { it.second.isNotEmpty() }
    Column(Modifier.width(860.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BoomText("Choose a game", size = 48.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        if (data.games.isEmpty()) {
            BoomText("You don't have any games yet. Add your own, or download a free one, on the Games screen.", size = 17.sp, color = BoomColors.TextDim, maxLines = 2)
        }
        // If the profile's game isn't here any more (its file was removed), the cursor starts on
        // the first row instead, so it never ends up on nothing (a post-beta bug).
        // Back from the Games screen: a game you just added if there is one, else the Add row
        // (target null). Otherwise the profile's game, or the first game if that one has gone.
        val target: KnownGame? = when {
            gamesBefore != null -> data.games.firstOrNull { it.game !in gamesBefore }?.game
            data.games.any { it.game == draft.game } -> draft.game
            else -> groups.firstOrNull()?.second?.first()?.game
        }
        // The list only builds the rows on screen, and the cursor can only land on a row that exists.
        // When the profile's game is far down (Wanton Destruction), scroll to it first.
        val listState = rememberLazyListState()
        LaunchedEffect(Unit) {
            var index = 0
            for ((_, games) in groups) {
                index++   // the heading
                val at = games.indexOfFirst { it.game == target }
                // One row above the game, so the first game of a family keeps its heading on screen.
                if (at >= 0) { listState.scrollToItem(index + at - 1); return@LaunchedEffect }
                index += games.size
            }
            // No game to land on: the Add row, the last item.
            if (target == null) listState.scrollToItem(index)
        }
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = FocusRoom, vertical = 16.dp)) {
            for ((family, games) in groups) {
                item(key = "heading-${family.name}") {
                    BoomText(
                        family.heading.uppercase(), Modifier.padding(top = 6.dp),
                        size = 14.sp, weight = FontWeight.Bold, color = BoomColors.TextQuiet, letterSpacing = 0.14.em,
                    )
                }
                itemsIndexed(games, key = { _, it -> it.game.name }) { _, found ->
                    ListRow(
                        title = found.game.title,
                        detail = "${found.game.kicker} · ${found.file.name}",
                        requester = if (found.game == target) first else null,
                        onFocused = { anyFocused = true },
                        onSelect = { onChoose(found.game) },
                    )
                }
            }
            item(key = "games") {
                ListRow(
                    title = "+ Add or download games",
                    detail = "Import games you own, or download free ones",
                    requester = if (target == null) first else null,
                    dashed = true,
                    onFocused = { anyFocused = true },
                    onSelect = onOpenGames,
                )
            }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

// --- Step 2: engine ------------------------------------------------------------------

@Composable
private fun EngineStep(draft: Profile, data: AppData, onChoose: (Engine) -> Unit) {
    val requesters = remember { Engine.entries.associateWith { FocusRequester() } }
    var anyFocused by remember { mutableStateOf(false) }
    // If a chosen mod needs UZDoom, say so on its card, like the mock-up's "Needed for Brutal Doom".
    val needsUzdoom = draft.mods.mapNotNull { data.modsByPath[it.path] }.firstOrNull { it.uzdoomOnly != null }

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        BoomText("Choose an engine", size = 48.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            // Only the engines that can run this game: Heretic, Hexen, Strife and Chex Quest need UZDoom.
            for (engine in Engine.entries.filter { it in draft.game.engines }) {
                var focused by remember { mutableStateOf(false) }
                val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
                Column(
                    Modifier
                        .weight(1f)
                        .focusOutline(outline, corner = 16.dp)
                        .selectable(
                            onFocusChange = { focused = it; if (it) anyFocused = true },
                            onSelect = { onChoose(engine) },
                            focusRequester = requesters.getValue(engine),
                        )
                        .background(
                            if (focused) Brush.linearGradient(listOf(Color(0xE6A3360C), Color(0xE64A1406)))
                            else Brush.linearGradient(listOf(BoomColors.Surface, BoomColors.Surface)),
                            RoundedCornerShape(16.dp),
                        )
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        BoomText(engine.displayName, size = 30.sp, weight = FontWeight.ExtraBold)
                        if (engine == Engine.UZDOOM && needsUzdoom != null) {
                            BoomText(
                                "Needed for ${needsUzdoom.name}",
                                Modifier.background(BoomColors.Text, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                                size = 14.sp, weight = FontWeight.Bold, color = BoomColors.OnWhite,
                            )
                        }
                    }
                    BoomText(engine.pitch, size = 19.sp, color = BoomColors.Text.copy(alpha = 0.9f), maxLines = 2)
                    BoomText(engine.loads, size = 16.sp, color = BoomColors.TextDim)
                    BoomText(engine.bestFor, size = 16.sp, color = BoomColors.TextDim, maxLines = 2)
                }
            }
        }
        BoomText("You can change the engine later. Mods the engine can't load are greyed out in the next step.", size = 16.sp, color = BoomColors.TextDim)
    }
    // The cursor starts on the engine the profile already has.
    FocusOnStart(requesters.getValue(draft.engine), key = Unit) { anyFocused }
}

// --- Step 3: mods --------------------------------------------------------------------

/**
 * Two columns, like the mock-up. Left: the mods in this profile, in load order. Right: the
 * other mods that suit this game, and "Import a file". The D-pad moves between the columns.
 */
@Composable
private fun ModsStep(
    draft: Profile,
    data: AppData,
    moving: Int?,
    toast: ToastState,
    onImport: () -> Unit,
    onMoveMod: (ModFile, KnownGame) -> Unit,
    onChange: (Profile) -> Unit,
    onPickUp: (Int) -> Unit,
    setHints: (List<Hint>) -> Unit,
    onNext: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val chosen = draft.mods.map { it.path }.toSet()
    val available = data.modsFor(draft.game).filter { it.path !in chosen && !it.isMap }
    // Build user levels (.map) aren't mods: you pick one to start on. Loose files only show for the games that can use them.
    val maps = data.modsFor(draft.game).filter { it.isMap }
    val looseHere = data.looseMods.filter { it.file.isDirectory || it.file.extension.lowercase() in Mods.extensionsFor(draft.game.family) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BoomText("Pick mods and their order", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            NextButton(onNext) { setHints(listOf(Hint("A", "Next step"))) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            // Left column: this profile's load order.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColumnTitle("In this profile", "loads top to bottom, lower wins")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(FocusRoom)) {
                    if (draft.mods.isEmpty()) {
                        item { BoomText("No mods: the game as it shipped. Add some from the right.", size = 16.sp, color = BoomColors.TextDim, maxLines = 2) }
                    }
                    itemsIndexed(draft.mods, key = { _, it -> it.path }) { index, ref ->
                        val mod = data.modsByPath[ref.path]
                        val problem = when {
                            mod == null -> "Missing from the mods folder"
                            else -> mod.problemWith(draft.engine)?.let { "Won't load in ${draft.engine.displayName}: $it" }
                        }
                        ModRow(
                            number = index + 1,
                            title = File(ref.path).name,
                            detail = when {
                                index == moving -> "Moving · D-pad up or down, A to drop"
                                problem != null -> problem
                                !ref.enabled -> "Off · Y to turn on"
                                else -> mod?.let { "${it.type} · ${formatSize(it.sizeBytes)}" } ?: ""
                            },
                            dim = problem != null || !ref.enabled,
                            lifted = index == moving,
                            requester = if (index == 0) first else null,
                            onFocused = {
                                anyFocused = true
                                setHints(listOf(Hint("A", "Move"), Hint("Y", if (ref.enabled) "Turn off" else "Turn on"), Hint("X", "Remove")))
                            },
                            onSelect = { onPickUp(index) },
                            onX = { onChange(draft.copy(mods = draft.mods - ref)) },
                            onY = { onChange(draft.copy(mods = draft.mods.map { if (it == ref) it.copy(enabled = !it.enabled) else it })) },
                        )
                    }
                }
            }
            // Right column: everything else for this game.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColumnTitle("Available for ${draft.game.title}", "A to add")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(FocusRoom)) {
                    itemsIndexed(available, key = { _, it -> it.path }) { index, mod ->
                        val problem = mod.problemWith(draft.engine)
                        ModRow(
                            number = null,
                            title = mod.name,
                            detail = problem ?: "${mod.type} · ${formatSize(mod.sizeBytes)}",
                            dim = problem != null,
                            lifted = false,
                            requester = if (draft.mods.isEmpty() && index == 0) first else null,
                            onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Add"))) },
                            onSelect = {
                                if (problem != null && mod.wrapped.isNotEmpty()) toast.show("$problem.")
                                else if (problem != null) toast.show("$problem. Choose UZDoom in the Engine step to use it.")
                                else onChange(draft.copy(mods = draft.mods + ModRef(mod.path)))
                            },
                        )
                    }
                    // Mods sitting straight in mods/ belong to no game yet: A files one under this game.
                    itemsIndexed(looseHere, key = { _, it -> "loose-" + it.path }) { index, mod ->
                        ModRow(
                            number = null,
                            title = mod.name,
                            detail = "In BoomDroid/mods, no game yet · A moves it into ${draft.game.title}'s folder",
                            dim = false,
                            lifted = false,
                            requester = if (draft.mods.isEmpty() && available.isEmpty() && index == 0) first else null,
                            onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Move into ${draft.game.title}"))) },
                            onSelect = { onMoveMod(mod, draft.game) },
                        )
                    }
                    if (maps.isNotEmpty() || draft.startMap.isNotEmpty()) {
                        item(key = "start-map") {
                            // A cycles: none, then each map in turn. Raze starts straight on it.
                            val order = listOf("") + maps.map { it.path }
                            ModRow(
                                number = null,
                                title = "Start on this map",
                                detail = if (draft.startMap.isEmpty()) "None: start at the title screen · A to change" else "${File(draft.startMap).name} · A to change",
                                dim = false,
                                lifted = false,
                                requester = null,
                                onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Next map"))) },
                                onSelect = { onChange(draft.copy(startMap = order[(order.indexOf(draft.startMap) + 1) % order.size])) },
                            )
                        }
                    }
                    item {
                        ModRow(
                            number = null,
                            title = "+ Import a file from this device",
                            detail = "Copies it into your BoomDroid folder",
                            dim = false,
                            lifted = false,
                            dashed = true,
                            requester = if (draft.mods.isEmpty() && available.isEmpty() && looseHere.isEmpty() && maps.isEmpty()) first else null,
                            onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Import"))) },
                            onSelect = onImport,
                        )
                    }
                }
            }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/**
 * Quake's Mods step. Quake plays one mod at a time (a folder beside id1/, like ad/ for Arcane
 * Dimensions), so this is a pick-one list instead of a load order. Right: the map to start on.
 */
@Composable
private fun QuakeModsStep(
    draft: Profile,
    data: AppData,
    onChange: (Profile) -> Unit,
    setHints: (List<Hint>) -> Unit,
    onNext: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val gameFile = data.games.firstOrNull { it.game == draft.game }?.file
    val quakeFolder = gameFile?.let(QuakeGames::quakeFolder)
    // Reading folders is quick, but only redo it when the game changes.
    val mods = remember(quakeFolder) { quakeFolder?.let(QuakeGames::modFolders).orEmpty() }
    // The maps of the chosen mod, or of the game itself (id1/, or the add-on's folder).
    val mapsFolder = when {
        quakeFolder == null -> null
        draft.quakeMod.isNotEmpty() -> File(quakeFolder, draft.quakeMod)
        else -> gameFile.parentFile
    }
    val maps = remember(mapsFolder) { mapsFolder?.let(QuakeGames::maps).orEmpty() }
    // The shareware refuses every mod ("You must have the registered version"), so they're shown but can't be picked.
    val shareware = draft.game == KnownGame.QUAKE_SHAREWARE
    val rows = listOf("") + mods
    // The cursor starts on the mod already chosen.
    val startRow = rows.indexOfFirst { it.equals(draft.quakeMod, ignoreCase = true) }.coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BoomText("Pick a mod", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            NextButton(onNext) { setHints(listOf(Hint("A", "Next step"))) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColumnTitle("Mod", "Quake plays one at a time")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(FocusRoom)) {
                    // "" is no mod: the game as it shipped.
                    itemsIndexed(rows, key = { _, it -> "mod-$it" }) { index, mod ->
                        val picked = draft.quakeMod.equals(mod, ignoreCase = true)
                        val blocked = shareware && mod.isNotEmpty()
                        ModRow(
                            number = null,
                            title = (if (picked) "✓ " else "") + mod.ifEmpty { "None" },
                            detail = when {
                                mod.isEmpty() -> "${draft.game.title} as it shipped"
                                blocked -> "Needs the full Quake: the shareware can't play mods"
                                else -> "Folder $mod/ beside id1/"
                            },
                            dim = blocked,
                            lifted = false,
                            requester = if (index == startRow) first else null,
                            onFocused = { anyFocused = true; setHints(if (blocked) emptyList() else listOf(Hint("A", "Choose"))) },
                            // A new mod has other maps, so the start map goes back to none.
                            onSelect = { if (!picked && !blocked) onChange(draft.copy(quakeMod = mod, startMap = "")) },
                        )
                    }
                    if (mods.isEmpty()) {
                        item {
                            BoomText(
                                "No mods found. Copy a mod's folder (like ad for Arcane Dimensions) next to id1 in your Quake folder.",
                                size = 16.sp, color = BoomColors.TextDim, maxLines = 3,
                            )
                        }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColumnTitle("Start on a map", "optional")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(FocusRoom)) {
                    item(key = "start-map") {
                        // A cycles: none, then each map in turn.
                        val order = listOf("") + maps
                        ModRow(
                            number = null,
                            title = "Start on this map",
                            detail = when {
                                draft.startMap.isNotEmpty() -> "${draft.startMap} · A to change"
                                maps.isEmpty() -> "None: no loose maps here"
                                else -> "None: start at the title screen · A to change"
                            },
                            dim = maps.isEmpty() && draft.startMap.isEmpty(),
                            lifted = false,
                            requester = null,
                            onFocused = { anyFocused = true; setHints(listOf(Hint("A", "Next map"))) },
                            onSelect = { onChange(draft.copy(startMap = order[(order.indexOf(draft.startMap) + 1).mod(order.size)])) },
                        )
                    }
                }
            }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

@Composable
private fun ColumnTitle(title: String, note: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BoomText(title, size = 17.sp, weight = FontWeight.Bold)
        BoomText("· $note", size = 17.sp, weight = FontWeight.Medium, color = BoomColors.TextDim)
    }
}

/**
 * One mod in either column. [lifted] is the mod being moved: it gets the orange fill and
 * slides right a little, like it's been picked up off the list.
 */
@Composable
private fun ModRow(
    number: Int?,
    title: String,
    detail: String,
    dim: Boolean,
    lifted: Boolean,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    onX: (() -> Unit)? = null,
    onY: (() -> Unit)? = null,
    dashed: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    val slide by animateFloatAsState(if (lifted) 10f else 0f, tween(160), label = "slide")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = slide.dp)
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester, onX = onX, onY = onY)
            .then(
                when {
                    dashed -> Modifier.border(2.dp, BoomColors.Text.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    lifted -> Modifier.background(Brush.linearGradient(listOf(Color(0xE6A3360C), Color(0xE64A1406))), RoundedCornerShape(14.dp))
                    else -> Modifier.background(BoomColors.Surface, RoundedCornerShape(14.dp))
                },
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) BoomText("$number", Modifier.width(24.dp), size = 22.sp, weight = FontWeight.ExtraBold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BoomText(title, size = 19.sp, weight = FontWeight.Bold, color = if (dim) BoomColors.TextQuiet else BoomColors.Text)
            BoomText(detail, size = 15.sp, color = if (dim) BoomColors.TextQuiet else BoomColors.TextDim)
        }
        if (lifted) BoomText("⇅", size = 22.sp)
    }
}

// --- Step 4: options -----------------------------------------------------------------

@Composable
private fun OptionsStep(
    draft: Profile,
    editing: Boolean,
    onChange: (Profile) -> Unit,
    onTyping: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onResetDisplay: () -> Unit,
    onNext: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // Delete asks twice: the first A turns the button into "Press A again to delete".
    var confirmDelete by remember { mutableStateOf(false) }
    // So does "Reset display settings".
    var confirmReset by remember { mutableStateOf(false) }

    // Scrolls, so the rows below the screen (Duplicate, Delete) come into view when the cursor reaches them.
    Column(Modifier.width(860.dp).verticalScroll(rememberScrollState()).padding(vertical = FocusRoom), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BoomText("Options", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            NextButton(onNext) { confirmDelete = false }
        }
        // Doom's five skill names. Build games get Look and Always run below instead.
        if (draft.game.family == GameFamily.DOOM) {
            OptionRow(
                "Start on skill", SKILLS[draft.skill.coerceIn(0, 5)],
                "A to change. A skill skips the title screen and starts a new game straight away.",
                requester = first, onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(skill = (draft.skill + 1) % SKILLS.size)) }
        }
        // Wolfenstein: four skills, and Always run (written into ECWolf's settings at each start).
        if (draft.game.family == GameFamily.WOLF) {
            OptionRow(
                "Start on skill", WOLF_SKILLS[draft.skill.coerceIn(0, 4)],
                "A to change. A skill skips the title screen and starts the first level straight away.",
                requester = first, onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(skill = (draft.skill.coerceIn(0, 4) + 1) % WOLF_SKILLS.size)) }
            // Stored in look, like the Build games' Look (one number per profile, its meaning per family).
            OptionRow(
                "Screen", if (draft.look == 1) "Full screen" else "Classic status bar",
                "A to change. Classic: the original face-and-ammo bar. Full screen: a bigger view with a small HUD.",
                onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(look = 1 - draft.look)) }
            OptionRow(
                "Always run", if (draft.alwaysRun) "On" else "Off",
                "A to change. On: you always run, and holding Run walks.",
                onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(alwaysRun = !draft.alwaysRun)) }
        }
        // Quake: skill, look and always run, written into boomdroid.cfg / the command line at each start.
        if (draft.game.family == GameFamily.QUAKE) {
            OptionRow(
                "Skill", QUAKE_SKILLS[draft.skill.coerceIn(0, 4)],
                "A to change. Sets the skill for new games, so the start map's skill halls don't have to.",
                requester = first, onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(skill = (draft.skill.coerceIn(0, 4) + 1) % QUAKE_SKILLS.size)) }
            OptionRow(
                "Look", if (draft.look == 1) "Smooth" else "Classic",
                "A to change. Classic: sharp pixels, as in 1996. Smooth: filtered textures.",
                onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(look = 1 - draft.look)) }
            OptionRow(
                "Always run", if (draft.alwaysRun) "On" else "Off",
                "A to change. On: you always run, and holding Run walks.",
                onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(alwaysRun = !draft.alwaysRun)) }
        }
        // Raze can't take a skill from outside (it only asks in its own New Game menu), so Build games have none here.
        if (draft.game.family == GameFamily.BUILD) {
            OptionRow(
                "Look", if (draft.look == 1) "Smooth" else "Classic",
                "A to change. Classic: sharp pixels and the original palette. Smooth: filtered textures.",
                requester = first, onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(look = 1 - draft.look)) }
            OptionRow(
                "Always run", if (draft.alwaysRun) "On" else "Off",
                "A to change. Off: click the left stick to run while you hold it.",
                onFocused = { anyFocused = true; confirmDelete = false },
            ) { onChange(draft.copy(alwaysRun = !draft.alwaysRun)) }
        }
        TextOption(
            "Extra arguments", draft.extraArgs, placeholder = when (draft.game.family) {
                GameFamily.DOOM -> "None (for experts: e.g. -warp 7)"
                GameFamily.WOLF -> "None (for experts: e.g. --hard)"
                GameFamily.QUAKE -> "None (for experts: e.g. +skill 2)"
                else -> "None (for experts: e.g. -nomonsters)"
            },
            onChange = { onChange(draft.copy(extraArgs = it)) }, onTyping = onTyping,
            onFocused = { anyFocused = true; confirmDelete = false },
        )
        // UZDoom keeps one settings file per profile (F1), so this resets only this profile.
        if (editing && draft.engine == Engine.UZDOOM) {
            OptionRow(
                if (confirmReset) "Press A again to reset" else "Reset display settings", "",
                "Puts back BoomDroid's console text size and main menu size, if you changed them in UZDoom's options",
                onFocused = { confirmDelete = false },
            ) { if (confirmReset) { onResetDisplay(); confirmReset = false } else confirmReset = true }
        }
        if (editing) {
            OptionRow("Duplicate profile", "", "Makes a copy you can change without touching this one", onFocused = { confirmDelete = false; confirmReset = false }, onSelect = onDuplicate)
            OptionRow(
                if (confirmDelete) "Press A again to delete" else "Delete profile", "",
                "Its saves stay in the saves folder", danger = true, onFocused = {},
            ) { if (confirmDelete) onDelete() else confirmDelete = true }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

@Composable
private fun OptionRow(
    label: String,
    value: String,
    detail: String,
    requester: FocusRequester? = null,
    danger: Boolean = false,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Row(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            .background(BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BoomText(label, size = 20.sp, weight = FontWeight.SemiBold, color = if (danger) Color(0xFFFFB4A0) else BoomColors.Text)
            BoomText(detail, Modifier.padding(top = 3.dp), size = 15.sp, color = BoomColors.TextDim, maxLines = 2)
        }
        if (value.isNotEmpty()) BoomText(value, Modifier.padding(start = 20.dp), size = 18.sp, weight = FontWeight.SemiBold)
    }
}

/**
 * A setting you type into. With a controller, a text box that grabs the cursor would trap it
 * (the D-pad would move inside the text instead of between settings). So it starts as a plain
 * row; A swaps in the real text box and opens Android's keyboard, and the keyboard's Done (or
 * leaving the box) swaps the row back.
 *
 * [onTyping] tells the form while the box is open, so the form's own buttons (B = back a step)
 * leave the keyboard alone.
 */
@Composable
internal fun TextOption(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onFocused: () -> Unit,
    requester: FocusRequester? = null,
    big: Boolean = false,
    secret: Boolean = false,
    clearOnEdit: Boolean = false,
) {
    var editing by remember { mutableStateOf(false) }
    // onFocusChanged also reports "not focused" before the box first gets the cursor; this
    // tells the two apart.
    var boxHadFocus by remember { mutableStateOf(false) }
    // Was this row being typed into? Then the cursor goes back to it afterwards.
    var returnFocus by remember { mutableStateOf(false) }
    val row = requester ?: remember { FocusRequester() }
    val box = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused || editing) 1f else 0f, tween(160), label = "outline")

    fun finish() {
        boxHadFocus = false
        editing = false
        onTyping(false)
        keyboard?.hide()
        returnFocus = true
    }

    Column(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 14.dp)
            .then(if (editing) Modifier else Modifier.selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = { boxHadFocus = false; editing = true; onTyping(true); if (clearOnEdit && value.isNotEmpty()) onChange("") }, focusRequester = row))
            .background(BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        BoomText(label, size = 15.sp, weight = FontWeight.SemiBold, color = BoomColors.TextDim)
        val style = TextStyle(fontFamily = BoomFonts.Inter, fontSize = if (big) 30.sp else 20.sp, fontWeight = FontWeight.SemiBold, color = BoomColors.Text)
        if (editing) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(BoomColors.Text),
                // The keyboard's corner key says "Done"; pressing it calls onDone.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { finish() }),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .focusRequester(box)
                    // B (or Android's back, once the keyboard has closed) also finishes typing.
                    .onPreviewKeyEvent { event ->
                        if (event.key != Key.ButtonB && event.key != Key.Back) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyUp) finish()
                        true
                    }
                    // If the cursor leaves the box some other way (a tap elsewhere), stop typing too.
                    .onFocusChanged {
                        if (it.isFocused) boxHadFocus = true
                        else if (boxHadFocus && editing) { editing = false; onTyping(false) }
                    },
            )
            LaunchedEffect(Unit) {
                box.requestFocus()
                keyboard?.show()
            }
        } else {
            BoomText(
                if (secret && value.length > 4) "•••• " + value.takeLast(4) else value.ifEmpty { placeholder },
                Modifier.padding(top = 4.dp),
                size = if (big) 30.sp else 20.sp,
                weight = FontWeight.SemiBold,
                color = if (value.isEmpty()) BoomColors.TextQuiet else BoomColors.Text,
            )
        }
    }
    LaunchedEffect(returnFocus) {
        if (returnFocus) {
            runCatching { row.requestFocus() }
            returnFocus = false
        }
    }
}

// --- Step 5: box art ----------------------------------------------------------------

/**
 * The profile's cover: a preview on the left (what its card will look like) and the picker
 * on the right. Until you choose something the profile uses its game's art.
 */
@Composable
private fun ArtStep(
    draft: Profile,
    data: AppData,
    onTyping: (Boolean) -> Unit,
    onChanged: () -> Unit,
    setHints: (List<Hint>) -> Unit,
    onNext: () -> Unit,
) {
    // Bumps when the cover file changes, so the preview below is read again.
    var version by remember { mutableIntStateOf(0) }
    val target = Art.profileFile(data.folder, draft.id)
    val art = remember(version, draft.game, data.art) { Art.forProfile(data.folder, draft.id, data.art[draft.game]) }
    val (top, bottom) = LibraryCards.colours(draft.game)
    Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BoomText("Box art", size = 34.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            BoxArt(
                draft.name.ifBlank { draft.game.title }, top, bottom, art,
                Modifier.width(170.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)),
            )
            NextButton(onNext) { setHints(listOf(Hint("A", "Next step"))) }
        }
        Column(Modifier.weight(1f)) {
            BoxArtSection(
                usual = SteamGridDb.searchTerm(draft.game),
                target = target,
                onChanged = { version++; onChanged() },
                onTyping = onTyping,
                setHints = setHints,
            )
        }
    }
}

// --- Step 6: name --------------------------------------------------------------------

@Composable
private fun NameStep(
    draft: Profile,
    suggestion: String,
    onChange: (Profile) -> Unit,
    onSuggestionUsed: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onSave: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // A blank name starts as the suggestion, so most of the time you just press A on Save.
    LaunchedEffect(Unit) {
        if (draft.name.isBlank()) {
            onChange(draft.copy(name = suggestion))
            onSuggestionUsed(suggestion)
        }
    }

    Column(Modifier.width(860.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BoomText("Name your profile", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        BoomText("This is what its card on the home page says. A to type a different name.", size = 17.sp, color = BoomColors.TextDim)
        TextOption(
            "Name", draft.name, placeholder = suggestion, big = true, clearOnEdit = true,
            onChange = { onChange(draft.copy(name = it.take(40))) }, onTyping = onTyping,
            onFocused = { anyFocused = true }, requester = first,
        )
        SaveButton(onSave)
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/**
 * "Next ›": goes to the next step without the shoulder buttons. White when the cursor is on it,
 * like the other big buttons. [onFocused] lets the step set its hint bar.
 */
@Composable
internal fun NextButton(onNext: () -> Unit, onFocused: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    BoomText(
        "Next  ›",
        Modifier
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onNext)
            .background(if (focused) BoomColors.Text else BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 28.dp, vertical = 12.dp),
        size = 20.sp,
        weight = FontWeight.Bold,
        color = if (focused) BoomColors.OnWhite else BoomColors.Text,
    )
}

/** The big "Save profile" button: white when the cursor is on it, like the wizard's buttons. */
@Composable
private fun SaveButton(onSave: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    BoomText(
        "Save profile",
        Modifier
            .padding(top = 10.dp)
            .selectable(onFocusChange = { focused = it }, onSelect = onSave)
            .background(if (focused) BoomColors.Text else BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 34.dp, vertical = 14.dp),
        size = 21.sp,
        weight = FontWeight.Bold,
        color = if (focused) BoomColors.OnWhite else BoomColors.Text,
    )
}
