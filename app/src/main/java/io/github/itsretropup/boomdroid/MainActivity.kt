package io.github.itsretropup.boomdroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.itsretropup.boomdroid.ui.BoomDroidApp
import io.github.itsretropup.boomdroid.ui.UiSounds
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme

/**
 * The app's entry point. Android creates this Activity when you open BoomDroid.
 *
 * An Activity is "one screen" in Android's eyes. With Compose it does very little: it hides
 * the system bars and hands Android our Compose UI. Everything you see lives in BoomDroidApp.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        goFullScreen()
        UiSounds.init(this)
        setContent {
            BoomDroidTheme {
                BoomDroidApp()
            }
        }
    }

    /**
     * Gives BoomDroid the whole screen, like a console: no status bar at the top and no
     * navigation bar at the bottom. A swipe from the edge shows them for a moment.
     *
     * setDecorFitsSystemWindows(false): draw under where the bars were, instead of leaving
     * black strips there.
     */
    private fun goFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
