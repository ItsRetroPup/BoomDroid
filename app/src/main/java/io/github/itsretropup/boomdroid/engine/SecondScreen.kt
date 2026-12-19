package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.SecondScreenSetting
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * WHY THIS FILE EXISTS (milestone T3, built on the T0 test)
 *
 * Owns what BoomDroid shows on a dual-screen handheld's second (bottom) display while a game
 * runs: the dashboard (Dashboard.kt) while you play, and the on-screen keyboard while you type
 * in the console. EngineActivity calls [show] when the game is on screen and [hide] when it
 * isn't, and [showKeyboard] / [showDashboard] to swap what's on it.
 *
 * How it works, as T0 proved on the Thor:
 *  - A [Presentation] is Android's "window that belongs to my screen but shows on another
 *    display". We give it the second display, found by SecondScreenSetting.secondDisplay.
 *  - The window is FLAG_NOT_FOCUSABLE: it can be touched, but it can never take the keyboard
 *    and controller focus. So every pad press keeps going to the game on the top screen, and
 *    EngineActivity passes them on to the keyboard here when it's showing.
 *  - If the display goes away (switched off), we drop the window with it.
 *
 * With the Second screen setting Off, [show] does nothing: the bottom screen is left to the
 * Thor, and the keyboard appears on the top screen instead (EngineActivity decides that by
 * asking [isShowing]).
 */
class SecondScreen(
    private val context: Context,
    private val title: String,
    private val subtitle: String,
    private val art: ArtSource?,
    private val engine: Engine,
    private val controls: List<Pair<String, String>>,
    private val game: io.github.itsretropup.boomdroid.library.KnownGame?,
    private val quickKeys: List<QuickKeys.QuickKey>,
    private val typist: Typist,
    /** Select on the bottom keyboard: close the keyboard and the console. */
    private val onCloseKeyboard: () -> Unit,
    /** A dashboard button was touched. */
    private val onButton: (DashboardButtons.Action) -> Unit,
) {
    private val displays = context.getSystemService(DisplayManager::class.java)
    private var window: Panel? = null

    /** True while our window is on the second screen. */
    val isShowing: Boolean get() = window != null

    /** The keyboard on the second screen, while [isShowing]. */
    val keyboard: OnScreenKeyboard? get() = window?.keyboard

    /** Puts the dashboard on the second screen, if there is one and the setting is On. */
    fun show() {
        if (window != null || !SecondScreenSetting.isOn(context)) return
        val display = SecondScreenSetting.secondDisplay(context) ?: return
        val panel = Panel(display)
        try {
            panel.show()
            window = panel
            displays.registerDisplayListener(displayListener, null)
            Log.i(TAG, "Dashboard on display ${display.displayId}")
        } catch (e: WindowManager.InvalidDisplayException) {
            Log.w(TAG, "Couldn't show on display ${display.displayId}", e)  // it vanished just now
        }
    }

    /** Clears the second screen. Safe to call any number of times. */
    fun hide() {
        val panel = window ?: return
        window = null
        displays.unregisterDisplayListener(displayListener)
        panel.keyboard?.close()
        panel.dismiss()
        Log.i(TAG, "Second screen cleared")
    }

    /** Swaps the dashboard for the keyboard (opened fresh). Returns it, or null if not showing. */
    fun showKeyboard(): OnScreenKeyboard? {
        val panel = window ?: return null
        panel.dashboard?.visibility = View.GONE
        panel.keyboard?.open()
        return panel.keyboard
    }

    /** New level stats for the dashboard (null: no level being played). */
    fun showStats(stats: LevelStats?, itemsLabel: String) {
        window?.dashboard?.showStats(stats, itemsLabel)
    }

    /** True while the dashboard's Map tab is on screen. */
    val mapShowing: Boolean get() = window?.dashboard?.mapShowing == true

    fun showMapLines(lines: FloatArray?) { window?.dashboard?.showMapLines(lines) }

    fun showPlayer(position: FloatArray?) { window?.dashboard?.showPlayer(position) }

    fun showWeaponPictures(pictures: Map<Int, android.graphics.Bitmap>) { window?.dashboard?.showWeaponPictures(pictures) }

    fun showWeapons(owned: IntArray?, current: Int) { window?.dashboard?.showWeapons(owned, current) }

    fun applySkin(skin: GameSkin) { window?.dashboard?.applySkin(skin) }

    /** Back to the dashboard after typing. */
    fun showDashboard() {
        val panel = window ?: return
        panel.keyboard?.close()
        panel.dashboard?.apply { visibility = View.VISIBLE; wake() }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayRemoved(displayId: Int) {
            if (displayId == window?.display?.displayId) hide()
        }
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {}
    }

    /** The window on the second display: the dashboard and the keyboard, one at a time. */
    private inner class Panel(display: Display) : Presentation(this@SecondScreen.context, display) {
        var dashboard: Dashboard? = null
        var keyboard: OnScreenKeyboard? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            // Never take focus: the controller stays with the game (see the top of this file).
            window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            setCancelable(false)
            // Views made with this Presentation's own context get the second screen's size and
            // density, so "u" in Dashboard and OnScreenKeyboard is worked out for that screen.
            val root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
            val board = Dashboard(context, title, subtitle, art, engine, controls, game, engine.hasLiveMap, onButton)
            val keys = OnScreenKeyboard(context, engine.hasConsole, quickKeys, typist, onCloseKeyboard)
            root.addView(board, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            root.addView(keys, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            setContentView(root)
            dashboard = board
            keyboard = keys
        }
    }

    companion object {
        private const val TAG = "BoomDroidSecondScreen"
    }
}
