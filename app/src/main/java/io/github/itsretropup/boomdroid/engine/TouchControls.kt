package io.github.itsretropup.boomdroid.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import org.libsdl.app.TouchPad
import kotlin.math.hypot
import kotlin.math.min

/**
 * On-screen controls for playing without a controller: two thumb sticks and the buttons of a
 * game controller, drawn see-through over the game.
 *
 * The trick: every touch is turned into a *controller* event for a made-up controller (see
 * TouchPad and TouchPadJoystickHandler). The engines already know what each controller button
 * does, so the touch controls follow the same layout automatically.
 *
 * Layout (the screen is landscape):
 *   left half    touch anywhere: a stick appears under your thumb and moves you
 *   right half   touch anywhere: a stick appears and turns / looks
 *   right side   A, B, X, Y in the usual diamond
 *   top corners  LT, LB on the left, RB, RT on the right
 *   top middle   Select (BoomDroid's in-game menu) and Start (the game's menu)
 *   upper left   a small D-pad
 *
 * [labels] are the small words under each button ("Fire", "Use"...), per engine (see Controls).
 */
@SuppressLint("ViewConstructor")
class TouchControls(
    context: Context,
    private val labels: Map<String, String>,
    /** Called when Select is touched: on touch, Select opens BoomDroid's in-game menu. */
    private val onMenu: () -> Unit,
) : View(context) {

    /** One round on-screen button: where it is (as fractions of the screen) and its Android key. */
    private class Button(val name: String, val keycode: Int, val fx: Float, val fy: Float, val size: Float) {
        var x = 0f; var y = 0f; var r = 0f
        var pointer = -1   // which finger holds it, or -1
    }

    /** A stick that appears where the finger lands. [axisX] and [axisX]+1 are its two axes. */
    private class Stick(val axisX: Int) {
        var pointer = -1
        var cx = 0f; var cy = 0f   // where the finger first touched
        var x = 0f; var y = 0f     // where it is now
    }

    // Triggers are axes on a real controller, so they get made-up keycodes here and are sent
    // as axis 4 (LT) and 5 (RT) instead of as button presses.
    private val buttons = listOf(
        // The A/B/X/Y diamond sits above Doom's status bar (the bottom sixth of the picture),
        // so the buttons don't hide your ammo and health.
        Button("A", KeyEvent.KEYCODE_BUTTON_A, 0.89f, 0.68f, 0.08f),
        Button("B", KeyEvent.KEYCODE_BUTTON_B, 0.955f, 0.52f, 0.07f),
        Button("X", KeyEvent.KEYCODE_BUTTON_X, 0.825f, 0.52f, 0.07f),
        Button("Y", KeyEvent.KEYCODE_BUTTON_Y, 0.89f, 0.36f, 0.065f),
        Button("LT", TRIGGER_LEFT, 0.06f, 0.13f, 0.07f),
        Button("LB", KeyEvent.KEYCODE_BUTTON_L1, 0.17f, 0.13f, 0.065f),
        Button("RB", KeyEvent.KEYCODE_BUTTON_R1, 0.83f, 0.13f, 0.065f),
        Button("RT", TRIGGER_RIGHT, 0.94f, 0.13f, 0.07f),
        Button("Select", KeyEvent.KEYCODE_BUTTON_SELECT, 0.43f, 0.09f, 0.05f),
        Button("Start", KeyEvent.KEYCODE_BUTTON_START, 0.57f, 0.09f, 0.05f),
        Button("▲", KeyEvent.KEYCODE_DPAD_UP, 0.10f, 0.33f, 0.045f),
        Button("▼", KeyEvent.KEYCODE_DPAD_DOWN, 0.10f, 0.53f, 0.045f),
        Button("◀", KeyEvent.KEYCODE_DPAD_LEFT, 0.05f, 0.43f, 0.045f),
        Button("▶", KeyEvent.KEYCODE_DPAD_RIGHT, 0.15f, 0.43f, 0.045f),
    )
    private val moveStick = Stick(axisX = 0)
    private val lookStick = Stick(axisX = 2)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
    private val pressedFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(130, 255, 255, 255) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.argb(120, 255, 255, 255)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 255, 255, 255); textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 255, 255, 255); textAlign = Paint.Align.CENTER
    }

    /** How far (in pixels) a stick reaches full speed. Set from the screen size. */
    private var stickRange = 1f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        // Sizes are fractions of the screen's *height*, so the buttons stay round and
        // thumb-sized on any screen shape.
        for (b in buttons) {
            b.x = b.fx * w; b.y = b.fy * h; b.r = b.size * h
        }
        stickRange = 0.12f * h
        ring.strokeWidth = 0.006f * h
        text.textSize = 0.045f * h
        small.textSize = 0.028f * h
    }

    @SuppressLint("ClickableViewAccessibility")  // a game pad, not something to "click"
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                fingerDown(id, event.getX(index), event.getY(index))
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until event.pointerCount) fingerMoved(event.getPointerId(i), event.getX(i), event.getY(i))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> fingerUp(id)
            MotionEvent.ACTION_CANCEL -> for (i in 0 until event.pointerCount) fingerUp(event.getPointerId(i))
        }
        invalidate()   // redraw, to show what's pressed
        return true    // touches stop here: the game itself never sees them as mouse clicks
    }

    private fun fingerDown(id: Int, x: Float, y: Float) {
        // A button? Fingers are fat, so the touch area is a little bigger than the circle.
        buttons.firstOrNull { it.pointer == -1 && hypot(x - it.x, y - it.y) <= it.r * 1.25f }?.let {
            it.pointer = id
            press(it)
            return
        }
        // Otherwise a stick: left half moves, right half looks.
        val stick = if (x < width / 2f) moveStick else lookStick
        if (stick.pointer == -1) {
            stick.pointer = id
            stick.cx = x; stick.cy = y; stick.x = x; stick.y = y
        }
    }

    private fun fingerMoved(id: Int, x: Float, y: Float) {
        for (stick in listOf(moveStick, lookStick)) {
            if (stick.pointer != id) continue
            stick.x = x; stick.y = y
            // -1 to 1 on each axis, full speed at stickRange pixels from where the finger landed.
            val ax = ((x - stick.cx) / stickRange).coerceIn(-1f, 1f)
            val ay = ((y - stick.cy) / stickRange).coerceIn(-1f, 1f)
            TouchPad.axis(stick.axisX, ax)
            TouchPad.axis(stick.axisX + 1, ay)
        }
    }

    private fun fingerUp(id: Int) {
        buttons.filter { it.pointer == id }.forEach { it.pointer = -1; release(it) }
        for (stick in listOf(moveStick, lookStick)) {
            if (stick.pointer != id) continue
            stick.pointer = -1
            TouchPad.axis(stick.axisX, 0f)   // back to the middle: stop
            TouchPad.axis(stick.axisX + 1, 0f)
        }
    }

    private fun press(b: Button) = when (b.keycode) {
        KeyEvent.KEYCODE_BUTTON_SELECT -> onMenu()
        TRIGGER_LEFT -> TouchPad.axis(4, 1f)
        TRIGGER_RIGHT -> TouchPad.axis(5, 1f)
        else -> TouchPad.press(b.keycode)
    }

    private fun release(b: Button) = when (b.keycode) {
        KeyEvent.KEYCODE_BUTTON_SELECT -> Unit
        TRIGGER_LEFT -> TouchPad.axis(4, -1f)
        TRIGGER_RIGHT -> TouchPad.axis(5, -1f)
        else -> TouchPad.release(b.keycode)
    }

    override fun onDraw(canvas: Canvas) {
        for (b in buttons) {
            canvas.drawCircle(b.x, b.y, b.r, if (b.pointer != -1) pressedFill else fill)
            canvas.drawCircle(b.x, b.y, b.r, ring)
            // Letter in the middle (text is drawn from its baseline, so nudge it down a bit).
            canvas.drawText(b.name, b.x, b.y + text.textSize * 0.35f, text)
            labels[b.name]?.let { canvas.drawText(it, b.x, b.y + b.r + small.textSize * 1.1f, small) }
        }
        for (stick in listOf(moveStick, lookStick)) {
            if (stick.pointer == -1) continue
            canvas.drawCircle(stick.cx, stick.cy, stickRange, ring)
            val dx = (stick.x - stick.cx).coerceIn(-stickRange, stickRange)
            val dy = (stick.y - stick.cy).coerceIn(-stickRange, stickRange)
            canvas.drawCircle(stick.cx + dx, stick.cy + dy, stickRange * 0.45f, pressedFill)
        }
        // While no stick is held, faint hints show where to put your thumbs.
        if (moveStick.pointer == -1) hint(canvas, width * 0.22f, height * 0.75f, "Move")
        if (lookStick.pointer == -1) hint(canvas, width * 0.62f, height * 0.75f, "Look")
    }

    private fun hint(canvas: Canvas, x: Float, y: Float, label: String) {
        canvas.drawCircle(x, y, min(stickRange, height * 0.12f), ring)
        canvas.drawText(label, x, y + small.textSize * 0.35f, small)
    }

    companion object {
        private const val TRIGGER_LEFT = -1
        private const val TRIGGER_RIGHT = -2

        /**
         * Whether a real game controller is connected: the Thor's and the Duo's built-in
         * buttons count. Only without one do we show touch controls.
         */
        fun controllerConnected(): Boolean = InputDevice.getDeviceIds().any { id ->
            val device = InputDevice.getDevice(id) ?: return@any false
            val sources = device.sources
            !device.isVirtual && (
                sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                    sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
                )
        }
    }
}
