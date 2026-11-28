package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A short message that fades in, waits, and fades out by itself, so the player never has to
 * dismiss it. (Android has its own Toast, but it looks like the phone's system, not BoomDroid.)
 *
 * The message is kept in a small class so any screen can call show().
 */
class ToastState {
    /** The text on screen right now, or null when nothing is showing. */
    var message by mutableStateOf<String?>(null)
        private set

    /** Counts messages, so showing the SAME text twice still restarts the timer. */
    var serial by mutableIntStateOf(0)
        private set

    fun show(text: String) {
        message = text
        serial++
    }

    fun hide() {
        message = null
    }
}

@Composable
fun Toast(state: ToastState, modifier: Modifier = Modifier) {
    // Each new message restarts this: wait 2.5 seconds, then hide.
    LaunchedEffect(state.serial) {
        if (state.message != null) {
            delay(2_500)
            state.hide()
        }
    }
    // Remember the text per message, so it stays readable while it fades out
    // (by then state.message is already null).
    val text = remember(state.serial) { state.message.orEmpty() }
    AnimatedVisibility(state.message != null, modifier, enter = fadeIn(), exit = fadeOut()) {
        BoomText(
            text,
            Modifier
                .background(Color(0xF01B1E24), RoundedCornerShape(14.dp))
                .padding(horizontal = 22.dp, vertical = 14.dp),
            weight = FontWeight.SemiBold,
        )
    }
}
