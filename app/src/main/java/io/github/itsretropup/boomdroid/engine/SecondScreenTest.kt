package io.github.itsretropup.boomdroid.engine

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * WHY THIS FILE EXISTS (milestone T0, a throwaway test)
 *
 * Dual-screen handhelds like the AYN Thor have a second, bottom display. Before building a real
 * "terminal" for it, we need to prove three things on the hardware:
 *   1. we can draw our own panel on the bottom screen while a game runs on the top one,
 *   2. touching that panel doesn't steal the controller from the game, and
 *   3. a button on it can talk to the game (here: quick save, by tapping F6).
 *
 * Android's tool for "show something on another display that belongs to my screen" is a
 * [Presentation]: a dialog window that lives on a display you choose. Ours is marked
 * FLAG_NOT_FOCUSABLE, which tells Android "this window never takes keyboard/controller focus",
 * so every pad press keeps going to the game on the top screen.
 *
 * EngineActivity creates one of these, calls [show] when the game is on screen and [hide] when it
 * isn't. Nothing else in the app knows about it, so it's easy to delete once T0 has answered its
 * questions.
 */
class SecondScreenTest(
    private val context: Context,
    /** What the "Quick save" button does (EngineActivity passes its tapKey(F6)). */
    private val onQuickSave: () -> Unit,
) {
    private val displays = context.getSystemService(DisplayManager::class.java)
    private var presentation: Presentation? = null

    /** Shows the panel on the first display that isn't the main one, if there is one. */
    fun show() {
        if (presentation != null) return
        val display = findSecondDisplay() ?: run {
            Log.i(TAG, "No second display found; nothing to show")
            return
        }
        logSize(display)
        val panel = Panel(context, display, onQuickSave)
        try {
            panel.show()
            presentation = panel
            displays.registerDisplayListener(displayListener, null)
        } catch (e: WindowManager.InvalidDisplayException) {
            // The display vanished between finding it and showing on it.
            Log.w(TAG, "Couldn't show on display ${display.displayId}", e)
        }
    }

    /** Clears the bottom screen. Safe to call any number of times. */
    fun hide() {
        val panel = presentation ?: return
        presentation = null
        displays.unregisterDisplayListener(displayListener)
        panel.dismiss()
        Log.i(TAG, "Second screen panel dismissed")
    }

    /**
     * Every display Android knows about, minus the main one (DEFAULT_DISPLAY, id 0). On the Thor
     * that leaves the bottom screen. We skip "private" displays, which belong to other apps.
     */
    private fun findSecondDisplay(): Display? {
        val all = displays.displays
        for (d in all) Log.i(TAG, "Display ${d.displayId} \"${d.name}\" flags=${d.flags}")
        return all.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY && it.flags and Display.FLAG_PRIVATE == 0
        }
    }

    /**
     * The display's real size in pixels, the whole panel including any area under the system
     * bars. getRealSize is deprecated in favour of WindowMetrics, but WindowMetrics needs a
     * window on that display first, and this is just a log line.
     */
    @Suppress("DEPRECATION")
    private fun logSize(display: Display) {
        val size = android.graphics.Point()
        display.getRealSize(size)
        Log.i(TAG, "Second display ${display.displayId} \"${display.name}\": ${size.x}x${size.y} px, " +
            "${display.refreshRate} Hz, rotation ${display.rotation}")
    }

    /** If the bottom screen goes away (unplugged, turned off), drop our panel with it. */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayRemoved(displayId: Int) {
            if (displayId == presentation?.display?.displayId) {
                Log.i(TAG, "Display $displayId removed")
                hide()
            }
        }
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {}
    }

    /** The panel itself: a dark background, a line of text and one button. */
    private class Panel(
        outer: Context,
        display: Display,
        private val onQuickSave: () -> Unit,
    ) : Presentation(outer, display) {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            // The key line: never take focus, so the controller stays with the game. The window
            // can still be touched; touches just don't move focus to it.
            window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            setCancelable(false)  // Back on the pad mustn't close it (it can't get Back anyway)

            val label = TextView(context).apply {
                text = "BoomDroid second screen"
                textSize = 22f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }
            val button = Button(context).apply {
                text = "Quick save (F6)"
                isFocusable = false  // belt and braces: nothing here should hold focus
                setOnClickListener {
                    Log.i(TAG, "Quick save button touched")
                    onQuickSave()
                }
            }
            setContentView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.rgb(24, 24, 28))
                addView(label)
                addView(button)
            })
        }
    }

    companion object {
        const val TAG = "BoomDroidT0"
    }
}
