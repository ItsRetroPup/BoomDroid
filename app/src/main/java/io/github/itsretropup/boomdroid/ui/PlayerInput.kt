package io.github.itsretropup.boomdroid.ui

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.compositionLocalOf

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

    /**
     * Writes a line to Android's log (logcat), which a computer can read over USB with
     * `adb logcat -s BoomDroidFocus`. It records every press and every move of the cursor, to
     * track down cursor problems on real handhelds.
     */
    fun log(message: String) {
        // Log.i ("info") rather than Log.d ("debug"): some handheld systems hide debug lines.
        Log.i("BoomDroidFocus", message)
    }
}

/**
 * When the current screen opened (in ms since the device started). BoomDroidApp provides it
 * for each screen; see the first-focus rule in Components.kt's `selectable`.
 */
val LocalScreenOpenedAt = compositionLocalOf<Long?> { null }
