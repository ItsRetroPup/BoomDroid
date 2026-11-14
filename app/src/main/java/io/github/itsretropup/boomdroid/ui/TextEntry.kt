package io.github.itsretropup.boomdroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction

/**
 * A text box that takes focus and opens the on-screen keyboard as soon as it appears, so on a
 * handheld you can type straight away. Used to rename a profile, to search SteamGridDB, and to
 * enter its API key.
 *
 * It hands back the text ([onDone]) however you leave it, so nothing you typed is lost:
 *  - the keyboard's Done key, or Enter on a real keyboard;
 *  - B (Back), once the on-screen keyboard is closed;
 *  - moving the cursor out of the box with the D-pad, if you changed the text;
 *  - the screen closing under it, if you changed the text.
 * The last two skip unchanged text, so just passing through doesn't count as "saving".
 */
@Composable
fun TextEntry(label: String, initial: String, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // rememberUpdatedState: the save code below runs later (on Back, or when the box goes away),
    // so it must call the newest onDone and see the newest text, not the ones from the first draw.
    val latestOnDone by rememberUpdatedState(onDone)
    val latestText by rememberUpdatedState(text)
    // Several of the ways out can happen together (Done closes the keyboard, which can move
    // focus), so `finished` makes sure we hand the text back only once.
    var finished by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    fun finish(onlyIfChanged: Boolean) {
        if (finished || (onlyIfChanged && latestText == initial)) return
        finished = true
        keyboard?.hide()
        latestOnDone(latestText)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    // While the box is open, B saves and closes the box instead of leaving the screen. (When
    // the on-screen keyboard is up, the first B only closes the keyboard: Android does that.)
    BackHandler(enabled = !finished) { finish(onlyIfChanged = false) }
    // DisposableEffect's onDispose runs when the box leaves the screen for any reason.
    DisposableEffect(Unit) { onDispose { finish(onlyIfChanged = true) } }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        // Show "Done" on the keyboard's enter key, and treat pressing it as "save".
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish(onlyIfChanged = false) }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            // A real (or Bluetooth) keyboard's Enter key, which doesn't go through Done.
            .onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (enter && event.type == KeyEventType.KeyUp) finish(onlyIfChanged = false)
                enter
            }
            .onFocusChanged { state ->
                if (state.isFocused) hadFocus = true
                else if (hadFocus) finish(onlyIfChanged = true)   // the cursor moved away
            },
    )
}
