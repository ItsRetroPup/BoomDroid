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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.ModRef
import io.github.itsretropup.boomdroid.library.Mods
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.library.formatSize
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

/** The form's four steps. LB and RB move between them; the pills along the top show where you are. */
private enum class EditStep(val label: String) { Engine("Engine"), Mods("Mods"), Options("Options"), Name("Name") }

/** Doom's five skill levels, for "Start on skill". Index 0 means "show the title screen as usual". */
private val SKILLS = listOf("Title screen as usual", "I'm too young to die", "Hey, not too rough", "Hurt me plenty", "Ultra-Violence", "Nightmare!")

/**
 * Create or edit a profile, as in the approved "Create profile" mock-ups. A short form in four
 * steps: Engine, Mods (and their order), Options, Name. Start saves from any step.
 *
 * (The mock-up asked for the name first. It moved to the end so BoomDroid can suggest one
 * from the mods you picked: add brutalv21.pk3 and the name starts as "Brutal".)
 *
 * Everything you change goes into [draft], a copy of the profile kept on this screen.
 * Nothing is saved until you press Start (or "Save profile"), so B back out of the form
 * leaves the real profile as it was.
 *
 * @param original the profile being edited, or null for a new one.
 */
@Composable
fun ProfileEditor(
    game: KnownGame,
    original: Profile?,
    data: AppData,
    toast: ToastState,
    onSave: (Profile) -> Unit,
    onDuplicate: (Profile) -> Unit,
    onDelete: (Profile) -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
) {
    var draft by remember { mutableStateOf(original ?: Profile(game = game, name = "", engine = Engine.UZDOOM)) }
    var step by remember { mutableStateOf(EditStep.Engine) }
    // True while the on-screen keyboard is typing into a box: then every button goes to the box.
    var typing by remember { mutableStateOf(false) }
    // The position in the load order of the mod being moved, or null when none is.
    var moving by remember { mutableStateOf<Int?>(null) }
    val taken = data.book.forGame(game).filter { it.id != draft.id }.map { it.name }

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

    val (artTop, _) = LibraryCards.colours(game)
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
                    Key.ButtonL1 -> { if (down) step = EditStep.entries.getOrElse(step.ordinal - 1) { step }; true }
                    Key.ButtonR1 -> { if (down) step = EditStep.entries.getOrElse(step.ordinal + 1) { step }; true }
                    Key.ButtonStart -> { if (up) save(); true }
                    Key.ButtonB -> {
                        if (up) { if (step == EditStep.Engine) onBack() else step = EditStep.entries[step.ordinal - 1] }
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
                EditStep.Engine -> listOf(Hint("A", "Choose"))
                EditStep.Mods -> emptyList()
                EditStep.Options, EditStep.Name -> listOf(Hint("A", "Select"))
            }
        }
        Column(Modifier.fillMaxSize()) {
            CrumbBar(listOf(game.title, original?.name ?: "New profile"))
            Column(Modifier.weight(1f).padding(start = 56.dp, end = 56.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                StepPills(step, draft)
                // key(step): each step is built fresh, so its cursor starts on its first item.
                key(step) {
                    when (step) {
                        EditStep.Engine -> EngineStep(draft, data) { engine ->
                            draft = draft.copy(engine = engine)
                            step = EditStep.Mods
                        }
                        EditStep.Mods -> ModsStep(
                            draft, data, moving, toast, onImport,
                            onChange = { draft = it },
                            onPickUp = { moving = it },
                            setHints = { hints = it },
                        )
                        EditStep.Options -> OptionsStep(
                            draft, editing = original != null,
                            onChange = { draft = it },
                            onTyping = { typing = it },
                            onDuplicate = { onDuplicate(draft) },
                            onDelete = { onDelete(draft) },
                        )
                        EditStep.Name -> NameStep(
                            draft, suggestion = suggestedName(draft, data, taken),
                            onChange = { draft = it },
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
 * "Brutal"), or Classic / Modern for a profile without mods. " 2", " 3"... are added if the
 * game already has a profile with that name.
 */
private fun suggestedName(draft: Profile, data: AppData, taken: List<String>): String {
    val firstMod = draft.mods.firstOrNull { it.enabled }?.let { File(it.path).name }
    val base = firstMod?.let(Mods::suggestName) ?: if (draft.engine == Engine.CHOCOLATE_DOOM) "Classic" else "Modern"
    if (base !in taken) return base
    var n = 2
    while ("$base $n" in taken) n++
    return "$base $n"
}

/** "✓ Engine: UZDoom  2 · Mods  3 · Options  4 · Name": the steps, and what you chose in each. */
@Composable
private fun StepPills(current: EditStep, draft: Profile) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (step in EditStep.entries) {
            val now = step == current
            val done = step.ordinal < current.ordinal
            val summary = when (step) {
                EditStep.Engine -> ": ${draft.engine.displayName}"
                EditStep.Mods -> if (draft.mods.isEmpty()) "" else ": ${draft.mods.size}"
                else -> ""
            }
            BoomText(
                (if (done) "✓ " else "") + "${step.ordinal + 1} · ${step.label}" + summary,
                Modifier
                    .background(
                        when { now -> BoomColors.Text; done -> BoomColors.Text.copy(alpha = 0.1f); else -> Color.Transparent },
                        RoundedCornerShape(18.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                size = 16.sp,
                weight = FontWeight.SemiBold,
                color = when { now -> BoomColors.OnWhite; done -> BoomColors.TextDim; else -> BoomColors.TextQuiet },
            )
        }
    }
}

// --- Step 1: engine ------------------------------------------------------------------

@Composable
private fun EngineStep(draft: Profile, data: AppData, onChoose: (Engine) -> Unit) {
    val requesters = remember { Engine.entries.associateWith { FocusRequester() } }
    var anyFocused by remember { mutableStateOf(false) }
    // If a chosen mod needs UZDoom, say so on its card, like the mock-up's "Needed for Brutal Doom".
    val needsUzdoom = draft.mods.mapNotNull { data.modsByPath[it.path] }.firstOrNull { it.uzdoomOnly != null }

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        BoomText("Choose an engine", size = 48.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            for (engine in Engine.entries) {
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
                    BoomText(engine.bestFor, size = 16.sp, color = BoomColors.TextDim)
                }
            }
        }
        BoomText("You can change the engine later. Mods the engine can't load are greyed out in the next step.", size = 16.sp, color = BoomColors.TextDim)
    }
    // The cursor starts on the engine the profile already has.
    FocusOnStart(requesters.getValue(draft.engine), key = Unit) { anyFocused }
}

// --- Step 2: mods --------------------------------------------------------------------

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
    onChange: (Profile) -> Unit,
    onPickUp: (Int) -> Unit,
    setHints: (List<Hint>) -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val chosen = draft.mods.map { it.path }.toSet()
    val available = data.modsFor(draft.game).filter { it.path !in chosen }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        BoomText("Pick mods and their order", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            // Left column: this profile's load order.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColumnTitle("In this profile", "loads top to bottom, lower wins")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(8.dp)) {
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
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(8.dp)) {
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
                                if (problem != null) toast.show("$problem. Choose UZDoom in step 1 to use it.")
                                else onChange(draft.copy(mods = draft.mods + ModRef(mod.path)))
                            },
                        )
                    }
                    item {
                        ModRow(
                            number = null,
                            title = "+ Import a file from this device",
                            detail = "Copies it into your BoomDroid folder",
                            dim = false,
                            lifted = false,
                            dashed = true,
                            requester = if (draft.mods.isEmpty() && available.isEmpty()) first else null,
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

// --- Step 3: options -----------------------------------------------------------------

@Composable
private fun OptionsStep(
    draft: Profile,
    editing: Boolean,
    onChange: (Profile) -> Unit,
    onTyping: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // Delete asks twice: the first A turns the button into "Press A again to delete".
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.width(860.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoomText("Options", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        OptionRow(
            "Start on skill", SKILLS[draft.skill.coerceIn(0, 5)],
            "A to change. A skill skips the title screen and starts a new game straight away.",
            requester = first, onFocused = { anyFocused = true; confirmDelete = false },
        ) { onChange(draft.copy(skill = (draft.skill + 1) % SKILLS.size)) }
        TextOption(
            "Extra arguments", draft.extraArgs, placeholder = "None (for experts: e.g. -warp 7)",
            onChange = { onChange(draft.copy(extraArgs = it)) }, onTyping = onTyping,
            onFocused = { anyFocused = true; confirmDelete = false },
        )
        if (editing) {
            OptionRow("Duplicate profile", "", "Makes a copy you can change without touching this one", onFocused = { confirmDelete = false }, onSelect = onDuplicate)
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
            .then(if (editing) Modifier else Modifier.selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = { boxHadFocus = false; editing = true; onTyping(true) }, focusRequester = row))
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

// --- Step 4: name --------------------------------------------------------------------

@Composable
private fun NameStep(
    draft: Profile,
    suggestion: String,
    onChange: (Profile) -> Unit,
    onTyping: (Boolean) -> Unit,
    onSave: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // A blank name starts as the suggestion, so most of the time you just press A on Save.
    LaunchedEffect(Unit) { if (draft.name.isBlank()) onChange(draft.copy(name = suggestion)) }

    Column(Modifier.width(860.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BoomText("Name your profile", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        BoomText("This is what the hub calls it. A to type a different name.", size = 17.sp, color = BoomColors.TextDim)
        TextOption(
            "Name", draft.name, placeholder = suggestion, big = true,
            onChange = { onChange(draft.copy(name = it.take(40))) }, onTyping = onTyping,
            onFocused = { anyFocused = true }, requester = first,
        )
        SaveButton(onSave)
    }
    FocusOnStart(first, key = Unit) { anyFocused }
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
