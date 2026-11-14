package io.github.itsretropup.boomdroid

import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.itsretropup.boomdroid.data.Game
import io.github.itsretropup.boomdroid.engine.ChocolateDoom
import io.github.itsretropup.boomdroid.engine.EngineActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.itsretropup.boomdroid.ui.GameListScreen
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme

/**
 * The app's entry point. Android creates this Activity when the player taps the icon.
 *
 * An Activity is "one screen" in Android. With Compose, the Activity does very little:
 * it just hands Android a Compose UI to draw. All the real UI lives in [GameListScreen].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status and navigation bars; the Scaffold in GameListScreen
        // then adds padding so nothing important hides under them.
        enableEdgeToEdge()
        setContent {
            BoomDroidTheme {
                GameListScreen(onLaunch = ::launchGame)
            }
        }
    }

    /**
     * Runs for every button press before any screen content sees it.
     *
     * The bug this fixes: right after the app opened, the first A press did nothing.
     * Android starts every app in "touch mode", where nothing has *Android* focus. Compose
     * had already highlighted the first card (that's Compose's own focus), but Android only
     * delivers button presses to the view that has Android focus. So the first press was
     * spent by Android moving its focus onto our Compose view, and only the second one
     * reached the card.
     *
     * The fix: when a controller or keyboard button arrives and our Compose view doesn't
     * have Android focus yet, give it focus first (`requestFocusFromTouch` also leaves
     * touch mode, since the player is clearly using buttons), then deliver the press as
     * normal. Now the very first A press reaches the highlighted card.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fromButtons = event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)
        if (fromButtons && event.action == KeyEvent.ACTION_DOWN) {
            // android.R.id.content is the box our setContent { } UI lives in.
            val composeView = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            if (composeView != null && !composeView.hasFocus()) composeView.requestFocusFromTouch()
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Gets [game]'s files ready and starts Chocolate Doom.
     *
     * `suspend` means this function can pause without freezing the screen. The slow part
     * (copying a 28 MB WAD) runs on [Dispatchers.IO], a pool of background threads meant
     * for file and network work; when it finishes, we come back to the main thread to
     * start the next screen. If we copied on the main thread, the UI would freeze and
     * Android could show "BoomDroid isn't responding".
     */
    private suspend fun launchGame(game: Game) {
        val args = withContext(Dispatchers.IO) {
            val iwad = ChocolateDoom.installBundledIwad(this@MainActivity, game.iwadFile)
            ChocolateDoom.arguments(this@MainActivity, iwad)
        }
        startActivity(EngineActivity.intent(this, args))
    }
}
