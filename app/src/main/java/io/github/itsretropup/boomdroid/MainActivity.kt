package io.github.itsretropup.boomdroid

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import io.github.itsretropup.boomdroid.engine.ChocolateDoom
import io.github.itsretropup.boomdroid.engine.EcWolf
import io.github.itsretropup.boomdroid.library.Shortcuts
import io.github.itsretropup.boomdroid.ui.BoomDroidApp
import io.github.itsretropup.boomdroid.ui.PadCapture
import io.github.itsretropup.boomdroid.ui.UiSounds
import io.github.itsretropup.boomdroid.ui.theme.BoomDroidTheme
import java.io.File

/**
 * The app's entry point. Android creates this Activity when you open BoomDroid.
 *
 * An Activity is "one screen" in Android's eyes. With Compose it does very little: it hides
 * the system bars and hands Android our Compose UI. Everything you see lives in BoomDroidApp.
 */
class MainActivity : ComponentActivity() {

    /**
     * The profile another app asked us to start (its name or id), or null. It's Compose state, so
     * BoomDroidApp notices when it changes; it starts the game once the profiles have loaded
     * and then calls [launchHandled].
     */
    private var launchRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        goFullScreen()
        UiSounds.init(this)
        if (savedInstanceState == null) debugLaunchEcWolf(intent)
        // Only on a fresh start: if Android rebuilds this screen later, the same Intent comes
        // back with it, and the game must not start a second time.
        if (savedInstanceState == null) launchRequest = requestFrom(intent)
        setContent {
            BoomDroidTheme {
                BoomDroidApp(launchRequest = launchRequest, onLaunchHandled = ::launchHandled)
            }
        }
    }

    /**
     * Called instead of onCreate when BoomDroid is already open and another app launches it again
     * (this screen is "singleTop" in the manifest, so Android reuses it).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchRequest = requestFrom(intent)
    }

    /**
     * Milestone W1's test door (see [EcWolf.debugIntent]): starts a Wolfenstein game from a
     * folder, for testing over adb before the game list knows these games. Only in debug builds;
     * a normal install ignores it. Removed in milestone W2.
     */
    private fun debugLaunchEcWolf(intent: Intent?) {
        if (intent?.action != EcWolf.DEBUG_ACTION) return
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val folder = intent.getStringExtra(EcWolf.DEBUG_EXTRA_FOLDER)?.let(::File) ?: return
        // File work, so off the main thread; the game screen is started back on it.
        Thread {
            val engineIntent = EcWolf.debugIntent(this, folder, ChocolateDoom.dataFolder(this))
            runOnUiThread {
                if (engineIntent != null) startActivity(engineIntent)
                else Log.w("BoomDroid", "ECWolf test door: no Wolfenstein files in $folder")
            }
        }.start()
    }

    /**
     * Every button press reaches the screen through here. While the Buttons step's "Press a
     * button" panel waits, PadCapture sees it first (F1): it can catch any button, even the
     * triggers and the D-pad hat, which otherwise never arrive as plain key presses.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        PadCapture.dispatchKey(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        PadCapture.dispatchMotion(event) || super.dispatchGenericMotionEvent(event)

    private fun launchHandled() {
        launchRequest = null
    }

    /**
     * Reads which profile an Intent asks for, in the three forms listed in the manifest. Returns
     * null for a normal start (the home screen icon). A shortcut file holds the profile's id; if
     * it can't be read we fall back to its file name, which is the profile's name.
     */
    private fun requestFrom(intent: Intent?): String? {
        intent ?: return null
        intent.getStringExtra(Shortcuts.EXTRA_PROFILE)?.takeIf { it.isNotBlank() }?.let { return fromPathOrName(it) }
        val data: Uri = intent.data ?: return null
        return when (data.scheme) {
            "boomdroid" -> data.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
            "file", "content" -> readShortcut(data) ?: data.lastPathSegment?.let { fromPathOrName(it) }
            else -> null
        }
    }

    /** A text extra may be a profile name or id, or the path of a shortcut file (some frontends pass the game's path). */
    private fun fromPathOrName(text: String): String {
        if (!text.endsWith(".${Shortcuts.EXTENSION}", ignoreCase = true)) return text
        val fromFile = runCatching { java.io.File(text).readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() && it.length < 100 }
        return fromFile ?: text
    }

    private fun readShortcut(uri: Uri): String? = runCatching {
        contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString().trim() }
    }.getOrNull()?.takeIf { it.isNotEmpty() && it.length < 100 }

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
