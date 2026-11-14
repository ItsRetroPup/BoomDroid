package io.github.itsretropup.boomdroid.ui

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.compositionLocalOf
import java.io.File
import java.util.concurrent.Executors

/**
 * When the player last pressed a button, so the screens can tell "the player moved the
 * cursor" apart from "something else moved it". MainActivity updates it for every button press.
 *
 * `object`: there's exactly one, shared by the whole app. `@Volatile`: written by Android's
 * input code and read by the screens, so every thread must see the newest value.
 */
object PlayerInput {
    @Volatile
    var lastPressAt = 0L
        private set

    fun pressed(what: String) {
        lastPressAt = SystemClock.uptimeMillis()
        log("press $what")
    }

    /** Where the log is also written (see [start]); null until then. */
    private var file: File? = null

    /**
     * One background thread that does the file writing, in order, so logging never slows down
     * the screen. ("Executor": something you hand jobs to, and it runs them.)
     */
    private val writer = Executors.newSingleThreadExecutor()

    /**
     * Starts a fresh log file in BoomDroid's private folder. A computer can read it over USB:
     *   adb shell run-as io.github.itsretropup.boomdroid cat files/focus-log.txt
     * (run-as works for debug builds). We write our own file because on some handhelds the
     * system log didn't show these lines at all.
     */
    fun start(context: Context) {
        val log = File(context.filesDir, "focus-log.txt")
        writer.execute { runCatching { log.writeText("") } }   // a new file each launch
        file = log
    }

    /**
     * Records a line: every press and every move of the cursor, to track down cursor problems
     * on real handhelds. It goes to Android's log (`adb logcat -s BoomDroidFocus`) and to the
     * file from [start], each line with the time in ms since the device started.
     */
    fun log(message: String) {
        // Log.i ("info") rather than Log.d ("debug"): some handheld systems hide debug lines.
        Log.i("BoomDroidFocus", message)
        val target = file ?: return
        val line = "${SystemClock.uptimeMillis()} $message\n"
        writer.execute { runCatching { target.appendText(line) } }
    }
}

/**
 * When the current screen opened (in ms since the device started). BoomDroidApp provides it
 * for each screen; see the first-focus rule in Components.kt's `selectable`.
 */
val LocalScreenOpenedAt = compositionLocalOf<Long?> { null }
