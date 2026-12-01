package io.github.itsretropup.boomdroid.ui

import android.view.KeyEvent
import android.view.MotionEvent
import io.github.itsretropup.boomdroid.engine.ButtonMap.PadButton

/**
 * WHY THIS FILE EXISTS (milestone F1)
 *
 * The Buttons step's "Press a button for Fire" panel has to catch ANY controller button,
 * including ones Compose never sees as keys:
 *  - the triggers (LT, RT) arrive as stick-like movement, not key presses;
 *  - the Thor's D-pad is a "hat", also movement; Android turns it into arrow-key presses for
 *    menus, but only after the screen has had its chance at the movement.
 * So while the panel waits, MainActivity hands every key press and movement here FIRST
 * ([dispatchKey], [dispatchMotion]), before Android or Compose do anything with it. We catch
 * the first button, tell the panel, and swallow the rest of that press (including its "let go",
 * so the A you mapped doesn't also press the row behind the panel).
 *
 * Select can't be mapped (it's always BoomDroid's menu): pressing it cancels instead.
 */
object PadCapture {

    /** Set by the panel while it waits: called once with the button, or null if cancelled. */
    var listener: ((PadButton?) -> Unit)? = null

    /** Buttons we caught on the way down whose "let go" we still have to swallow. */
    private val swallowUps = mutableSetOf<Int>()

    private val KEYS = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to PadButton.A, KeyEvent.KEYCODE_BUTTON_B to PadButton.B,
        KeyEvent.KEYCODE_BUTTON_X to PadButton.X, KeyEvent.KEYCODE_BUTTON_Y to PadButton.Y,
        KeyEvent.KEYCODE_BUTTON_L1 to PadButton.LB, KeyEvent.KEYCODE_BUTTON_R1 to PadButton.RB,
        KeyEvent.KEYCODE_BUTTON_L2 to PadButton.LT, KeyEvent.KEYCODE_BUTTON_R2 to PadButton.RT,
        KeyEvent.KEYCODE_BUTTON_THUMBL to PadButton.L_CLICK, KeyEvent.KEYCODE_BUTTON_THUMBR to PadButton.R_CLICK,
        KeyEvent.KEYCODE_DPAD_UP to PadButton.DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN to PadButton.DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT to PadButton.DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT to PadButton.DPAD_RIGHT,
    )

    /** True if the press was ours (caught, or swallowed while waiting). */
    fun dispatchKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && swallowUps.remove(event.keyCode)) return true
        val waiting = listener ?: return false
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return true
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BACK -> finish(waiting, null, event.keyCode)
            else -> KEYS[event.keyCode]?.let { finish(waiting, it, event.keyCode) }
        }
        return true  // while waiting, nothing reaches the screen behind the panel
    }

    /** The triggers and the D-pad hat, which arrive as movement. True if it was ours. */
    fun dispatchMotion(event: MotionEvent): Boolean {
        val waiting = listener ?: return false
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val lt = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val rt = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
        val button = when {
            hatY < -0.5f -> PadButton.DPAD_UP
            hatY > 0.5f -> PadButton.DPAD_DOWN
            hatX < -0.5f -> PadButton.DPAD_LEFT
            hatX > 0.5f -> PadButton.DPAD_RIGHT
            lt > 0.6f -> PadButton.LT
            rt > 0.6f -> PadButton.RT
            else -> null   // a stick, or a button let go: keep waiting
        }
        if (button != null) finish(waiting, button, null)
        return true
    }

    private fun finish(waiting: (PadButton?) -> Unit, button: PadButton?, keyCode: Int?) {
        listener = null
        if (keyCode != null) swallowUps += keyCode
        waiting(button)
    }
}
