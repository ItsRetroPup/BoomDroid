package io.github.itsretropup.boomdroid.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.itsretropup.boomdroid.R

/**
 * The menu's sound effects: a tick when the cursor moves, a chirp on A, a lower note on B.
 * The sounds are made by tools/make_sounds.py and live in res/raw/.
 *
 * SoundPool is Android's player for short sounds. It loads them into memory once, so playing
 * one is instant; a music player would have a small delay, which feels laggy in a menu.
 */
class MenuSounds(context: Context) {

    /** Off in Settings: nothing plays. */
    var enabled = true

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)   // up to 4 sounds at once (fast scrolling overlaps ticks)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)                       // follows the game volume
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)  // "interface sounds"
                .build(),
        )
        .build()

    // load() returns an id to play it with later. Loading takes a moment; playing before it's
    // ready simply plays nothing.
    private val moveId = pool.load(context, R.raw.ui_move, 1)
    private val selectId = pool.load(context, R.raw.ui_select, 1)
    private val backId = pool.load(context, R.raw.ui_back, 1)

    /** When we last played select or back (in ms since the device started). */
    private var lastPress = 0L

    /**
     * The cursor moved. Skipped right after A or B, because opening a screen moves the cursor
     * to its first item too, and a tick on top of the select chirp sounds messy.
     */
    fun move() {
        if (SystemClock.uptimeMillis() - lastPress < 250) return
        play(moveId, 0.6f)
    }

    fun select() {
        lastPress = SystemClock.uptimeMillis()
        play(selectId, 0.8f)
    }

    fun back() {
        lastPress = SystemClock.uptimeMillis()
        play(backId, 0.8f)
    }

    private fun play(id: Int, volume: Float) {
        // play(sound, left volume, right volume, priority, loop (0 = once), speed)
        if (enabled) pool.play(id, volume, volume, 1, 0, 1f)
    }

    /** Frees the sounds' memory. Called when the launcher closes. */
    fun release() = pool.release()
}

/**
 * Hands the sounds to every card and button (see [androidx.compose.runtime.CompositionLocal]).
 * Null in Android Studio's previews, where there's no sound.
 */
val LocalMenuSounds = staticCompositionLocalOf<MenuSounds?> { null }
