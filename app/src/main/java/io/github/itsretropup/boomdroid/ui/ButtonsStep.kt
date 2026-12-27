package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.engine.ButtonMap
import io.github.itsretropup.boomdroid.engine.ButtonMap.PadAction
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import kotlinx.coroutines.delay

/**
 * WHY THIS FILE EXISTS (milestone F1)
 *
 * The profile editor's Buttons step: which controller button does what in this profile.
 *
 *  - One row per action this engine has (Chocolate Doom has no Jump or Crouch), with its
 *    button on the right as a chip ([RT]). Changed rows say "changed".
 *  - A on a row opens a panel: "Press a button for Fire", with a 5-second countdown. The first
 *    button you press is the new one (PadCapture.kt catches it, even the triggers and D-pad).
 *    Select cancels: it's always BoomDroid's menu, so it can't be mapped.
 *  - If that button already did something else, the two actions swap buttons, and a toast
 *    says so ("Crouch moved to A"), so no button ever does two things.
 *  - X on a row clears it: no button.
 *  - "Reset buttons to defaults" asks for a second A, then puts BoomDroid's layout back.
 *
 * The rules (defaults, swapping, what's saved) are all in engine/ButtonMap.kt, which has unit
 * tests; this file only draws them and passes your presses on. Nothing is saved until the
 * profile is (Start), like every other step.
 */
@Composable
internal fun ButtonsStep(
    draft: Profile,
    toast: ToastState,
    onChange: (Profile) -> Unit,
    onNext: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    // The action waiting for a button, while the "Press a button" panel shows.
    var capturing by remember { mutableStateOf<PadAction?>(null) }
    val layout = draft.layout()
    val defaults = ButtonMap.defaults(draft.engine, draft.alwaysRun)

    Box(Modifier.fillMaxSize()) {
        // Scrolls, because the list is taller than the screen; the cursor scrolls it into view.
        Column(Modifier.width(860.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BoomText("Buttons", size = 44.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
                NextButton(onNext) { confirmReset = false }
            }
            BoomText(
                "Set here, not in the game's own controls menu: these buttons are written into the game each time it starts. " +
                    "Select is always BoomDroid's menu and Start the game's menu.",
                size = 15.sp, color = BoomColors.TextDim, maxLines = 3,
            )
            ButtonMap.actions(draft.engine).forEachIndexed { index, action ->
                val button = layout[action]
                ButtonRow(
                    label = ButtonMap.label(action, draft.game),
                    button = button?.label,
                    changed = defaults[action] != button,
                    note = ButtonMap.note(draft.engine, action),
                    requester = if (index == 0) first else null,
                    onFocused = { anyFocused = true; confirmReset = false },
                    onSelect = { capturing = action },
                    onClear = {
                        onChange(draft.copy(buttons = ButtonMap.clear(draft.engine, draft.alwaysRun, draft.buttons, action)))
                    },
                )
            }
            ButtonRow(
                label = if (confirmReset) "Press A again to reset" else "Reset buttons to defaults",
                button = null, changed = false, danger = true, plain = true,
                detail = "Puts BoomDroid's layout back for this profile",
                onFocused = {},
                onSelect = {
                    if (confirmReset) {
                        onChange(draft.copy(buttons = emptyMap()))
                        toast.show("Buttons reset to BoomDroid's defaults")
                        confirmReset = false
                    } else confirmReset = true
                },
            )
            Spacer(Modifier.height(16.dp))   // room under the last row for its focus outline
        }
        capturing?.let { action ->
            CapturePanel(ButtonMap.label(action, draft.game)) { pressed ->
                capturing = null
                if (pressed == null) return@CapturePanel
                val result = ButtonMap.assign(draft.engine, draft.alwaysRun, draft.buttons, action, pressed)
                onChange(draft.copy(buttons = result.changes))
                result.swapped?.let { other ->
                    val where = result.swappedTo?.label ?: "no button"
                    toast.show("${ButtonMap.label(other, draft.game)} moved to $where")
                }
            }
        }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/** One action: its name on the left, its button as a chip on the right. */
@Composable
private fun ButtonRow(
    label: String,
    button: String?,
    changed: Boolean,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    requester: FocusRequester? = null,
    onClear: (() -> Unit)? = null,
    danger: Boolean = false,
    plain: Boolean = false,
    detail: String? = null,
    note: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Row(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 14.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester, onX = onClear)
            .background(BoomColors.Surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BoomText(label, size = 20.sp, weight = FontWeight.SemiBold, color = if (danger) Color(0xFFFFB4A0) else BoomColors.Text)
            val line = detail ?: when {
                focused -> "A to change · X for no button"
                note != null -> note
                changed -> "Changed"
                else -> null
            }
            if (line != null) BoomText(line, Modifier.padding(top = 2.dp), size = 14.sp, color = if (changed && !focused) BoomColors.Text else BoomColors.TextDim)
        }
        if (!plain) {
            BoomText(
                button ?: "—",
                Modifier
                    .background(if (button == null) Color.Transparent else BoomColors.Text.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                size = 18.sp, weight = FontWeight.Bold,
                color = if (button == null) BoomColors.TextQuiet else BoomColors.Text,
            )
        }
    }
}

/**
 * "Press a button for Fire": waits up to 5 seconds for one button (via PadCapture), then
 * calls [onDone] with it, or with null if you pressed Select or the time ran out.
 */
@Composable
private fun CapturePanel(action: String, onDone: (ButtonMap.PadButton?) -> Unit) {
    var secondsLeft by remember { mutableIntStateOf(5) }
    DisposableEffect(Unit) {
        PadCapture.listener = { pressed -> onDone(pressed) }
        onDispose { PadCapture.listener = null }
    }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
        PadCapture.listener = null
        onDone(null)
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .background(BoomColors.Surface, RoundedCornerShape(20.dp))
                .padding(horizontal = 56.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BoomText("Press a button for", size = 20.sp, color = BoomColors.TextDim)
            BoomText(action, size = 40.sp, weight = FontWeight.ExtraBold)
            BoomText("$secondsLeft", size = 34.sp, weight = FontWeight.Bold, color = BoomColors.TextDim)
            BoomText("Select cancels", size = 15.sp, color = BoomColors.TextQuiet)
        }
    }
}
