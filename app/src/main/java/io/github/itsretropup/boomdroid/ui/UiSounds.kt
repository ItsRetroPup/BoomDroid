package io.github.itsretropup.boomdroid.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import io.github.itsretropup.boomdroid.R

/**
 * The launcher's menu sounds: a soft tick when the cursor moves and a slightly warmer note when
 * you choose something. "Calm and quiet" is the brief from the design, so both are short, low
 * and fade in and out with no click (see tools in res/raw: they're plain generated tones).
 *
 * SoundPool is Android's player for short effects: it loads them once into memory and plays
 * them instantly with no delay, which a MediaPlayer can't do. It uses the "game" audio
 * category, so it follows the media volume and never fights the game engines for focus.
 *
 * One shared object (`object`), set up once from MainActivity.
 */
object UiSounds {

    private const val PREFS = "boomdroid"
    private const val KEY = "ui_sounds"
    private const val VOLUME = 0.55f

    private var pool: SoundPool? = null
    private var tick = 0
    private var select = 0
    private var ready = false
    private var prefs: android.content.SharedPreferences? = null

    /** The off switch in Settings. */
    var enabled: Boolean = true
        private set

    /** The time before which the cursor-move tick stays quiet (see [hush]). */
    private var quietUntil = 0L
    private var lastTick = 0L

    fun init(context: Context) {
        if (pool != null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        this.prefs = prefs
        enabled = prefs.getBoolean(KEY, true)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val newPool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attributes).build()
        newPool.setOnLoadCompleteListener { _, _, status -> if (status == 0) ready = true }
        tick = newPool.load(context.applicationContext, R.raw.ui_tick, 1)
        select = newPool.load(context.applicationContext, R.raw.ui_select, 1)
        pool = newPool
    }

    fun setEnabled(on: Boolean) {
        enabled = on
        prefs?.edit()?.putBoolean(KEY, on)?.apply()
        if (on) select()  // so you hear what you just switched on
    }

    /**
     * Keeps the cursor tick quiet for [millis]. When a screen opens, the cursor lands on its
     * first item by itself (see FocusOnStart), and that arrival isn't something you did, so
     * it shouldn't make a sound.
     */
    fun hush(millis: Long = 600) {
        quietUntil = SystemClock.uptimeMillis() + millis
    }

    /** The cursor moved to a new item. */
    fun tick() {
        val now = SystemClock.uptimeMillis()
        // Holding the D-pad moves fast; a tick per step would turn into a buzz.
        if (now < quietUntil || now - lastTick < 70) return
        lastTick = now
        play(tick, 0.7f)
    }

    /** You chose something (A, or a tap). */
    fun select() = play(select, 1f)

    private fun play(id: Int, volume: Float) {
        if (!enabled || !ready) return
        pool?.play(id, VOLUME * volume, VOLUME * volume, 1, 0, 1f)
    }
}
