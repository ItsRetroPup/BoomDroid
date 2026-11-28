package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.engine.ControlMap
import io.github.itsretropup.boomdroid.engine.PadAction
import io.github.itsretropup.boomdroid.engine.PadButton
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/** The hints for the bottom bar, for each state of [ControlsScreen]. */
fun controlsHints(picking: Boolean): List<Hint> =
    if (picking) listOf(Hint("A", "Choose"), Hint("B", "Cancel"))
    else listOf(Hint("A", "Change"), Hint("X", "Clear"), Hint("B", "Back"))

/**
 * Settings > Controls: which button does what in game.
 *
 * Instead of "press the new button now" (which would need every pad, trigger and all, to send
 * a recognisable key), A opens a short list of the eight buttons and you pick one with the
 * D-pad. That works the same on any controller.
 *
 * @param map the layout being shown.
 * @param onChange called with the new layout after every choice. The caller saves it.
 * @param onPicking told when the picker opens or closes, so Settings knows B belongs to the picker.
 */
@Composable
fun ControlsScreen(map: ControlMap, onChange: (ControlMap) -> Unit, onPicking: (Boolean) -> Unit) {
    var picking by remember { mutableStateOf<PadAction?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }

    val action = picking
    Column(
        Modifier
            .width(820.dp)
            // Controls handles its own B while the picker is open: it only closes the picker.
            .onPreviewKeyEvent { event ->
                if (picking != null && event.key == Key.ButtonB) {
                    if (event.type == KeyEventType.KeyUp) { picking = null; focused = false; onPicking(false) }
                    true
                } else false
            }
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (action == null) {
            BoomText("Controls", size = 38.sp, weight = FontWeight.ExtraBold)
            BoomText(
                "What each button does in game. Start opens the game's menu and Select + Start opens BoomDroid's menu: those stay put.",
                size = 16.sp, color = BoomColors.TextDim, maxLines = 2,
            )
            for ((index, job) in PadAction.entries.withIndex()) {
                ListRow(
                    title = job.label,
                    value = map[job]?.label ?: "None",
                    detail = detailFor(job),
                    requester = if (index == 0) first else null,
                    onFocused = { focused = true },
                    onSelect = { picking = job; onPicking(true); focused = false },
                    onX = if (job.canBeEmpty) ({ onChange(map.with(job, null)); message = "${job.label} cleared." }) else null,
                )
            }
            ListRow(
                title = "Reset to defaults",
                detail = "A and RT fire, LT runs, B uses, X jumps, Y opens the automap, LB and RB change weapons",
                requester = null, onFocused = { focused = true },
                onSelect = { onChange(ControlMap.DEFAULT); message = "Back to the defaults." },
                dashed = true,
            )
            message?.let { BoomText(it, Modifier.padding(top = 4.dp), size = 16.sp, color = BoomColors.TextDim) }
        } else {
            BoomText("${action.label}: choose a button", size = 34.sp, weight = FontWeight.ExtraBold)
            BoomText("A button that already has a job swaps with this one.", size = 16.sp, color = BoomColors.TextDim)
            for (button in PadButton.entries) {
                val now = map.actionOf(button)
                ListRow(
                    title = button.label,
                    value = if (map[action] == button) "Current" else "",
                    detail = if (now == null) "Not used" else if (now == action) "Does this now" else "Now: ${now.label}",
                    requester = if (button == (map[action] ?: PadButton.A)) first else null,
                    onFocused = { focused = true },
                    onSelect = {
                        onChange(map.with(action, button))
                        message = null
                        picking = null
                        focused = false
                        onPicking(false)
                    },
                )
            }
        }
    }
    // A new copy of the cursor each time the screen switches between the list and the picker.
    androidx.compose.runtime.key(action) { FocusOnStart(first, key = action) { focused } }
}

/** The small line under each job. */
private fun detailFor(job: PadAction): String = when (job) {
    PadAction.ALT_FIRE -> "UZDoom: any button. Chocolate Doom only uses A, and only while Fire is on RT. X clears it"
    PadAction.JUMP -> "UZDoom only: Chocolate Doom has no jump. X clears it"
    PadAction.RUN -> "Hold the button to run"
    PadAction.USE -> "Open doors, press switches"
    else -> ""
}
