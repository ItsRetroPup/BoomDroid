package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The button bar along the bottom of every screen, like a console's menus:
 *
 *   Pinned Brutal Doom to the home page.        (A) Play  (X) Edit  (Y) Unpin  (B) Back
 *
 * On the left: a message, when there is one. On the right: only the buttons that do something
 * right now. The item under the cursor says what A, X and Y do to it; the screen adds B, Start
 * and the rest. This replaces the old hint in the header and the tip in the status line, which
 * said the same thing on every visit and so stopped being read.
 */

/** A controller button the bar can show, with its colour (the classic A red, B yellow...). */
enum class PadButton(val glyph: String, val color: Color, val round: Boolean = true) {
    A("A", Color(0xFFE5342B)),
    B("B", Color(0xFFFFC22E)),
    X("X", Color(0xFF3D9BFF)),
    Y("Y", Color(0xFF6CCB3E)),
    START("☰", Color(0xFF9A918A), round = false),
}

/** What one button does right now: "X Edit". [run] is called when it's pressed (or tapped in the bar). */
class PadAction(val label: String, val run: () -> Unit)

/**
 * The hints the bar shows, as Compose state, so changing them redraws the bar.
 *
 * Two parts: [focused] comes from the item under the cursor (Components.kt's `selectable`
 * writes it when an item gains focus), [screen] from the current screen (BoomDroidApp).
 * [owner] remembers which item wrote [focused], so an item losing focus only clears the hints
 * if they're still its own, not the ones the next item has just written.
 */
class HintBoard {
    var focused by mutableStateOf<Map<PadButton, PadAction>>(emptyMap())
        private set
    private var owner: Any? = null

    var screen by mutableStateOf<Map<PadButton, PadAction>>(emptyMap())

    fun show(item: Any, actions: Map<PadButton, PadAction>) {
        owner = item
        focused = actions
    }

    fun clear(item: Any) {
        if (owner === item) {
            owner = null
            focused = emptyMap()
        }
    }

    /** Everything the bar shows: the item's buttons first, then the screen's, in button order. */
    val all: Map<PadButton, PadAction>
        get() = (screen + focused).toSortedMap(compareBy { order.indexOf(it) })

    private companion object {
        // A first, Back last, like most console menus.
        val order = listOf(PadButton.A, PadButton.X, PadButton.Y, PadButton.START, PadButton.B)
    }
}

/**
 * The hint board for everything inside BoomDroidApp. "static" because it's set once and never
 * replaced: the board itself is what changes.
 */
val LocalHints = staticCompositionLocalOf<HintBoard?> { null }

/** The bar itself. [message] fades in and out as it changes. */
@Composable
fun ButtonBar(message: String?, hints: HintBoard, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0A08))
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        AnimatedContent(
            targetState = message,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
            modifier = Modifier.weight(1f),
            label = "message",
        ) { shown ->
            Text(
                text = shown ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        for ((button, action) in hints.all) {
            // Tapping a hint does the same as pressing its button, so touch players can reach
            // X and Y too.
            Row(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { action.run() }.padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ButtonGlyph(button)
                Text(action.label, style = MaterialTheme.typography.labelLarge, color = Color(0xFFD8CFC8))
            }
        }
    }
}

/** A button's coloured circle with its letter (a rounded square for Start). */
@Composable
private fun ButtonGlyph(button: PadButton) {
    Box(
        modifier = Modifier
            .then(if (button.round) Modifier.size(22.dp) else Modifier.width(28.dp).padding(vertical = 2.dp))
            .clip(if (button.round) CircleShape else RoundedCornerShape(5.dp))
            .background(button.color),
        contentAlignment = Alignment.Center,
    ) {
        Text(button.glyph, color = Color(0xFF120E0B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
