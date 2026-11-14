package io.github.itsretropup.boomdroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
                GameListScreen()
            }
        }
    }
}
