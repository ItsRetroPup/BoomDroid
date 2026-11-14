package io.github.itsretropup.boomdroid

import android.os.Bundle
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
