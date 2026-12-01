package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.R
import io.github.itsretropup.boomdroid.engine.KeyboardLayout.Action
import io.github.itsretropup.boomdroid.engine.KeyboardLayout.Page
import io.github.itsretropup.boomdroid.ui.theme.TEXT_SCALE
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * WHY THIS FILE EXISTS (milestone T2)
 *
 * BoomDroid's own keyboard, for typing into the console (UZDoom, Raze) or typing cheat codes
 * (Chocolate Doom) with a controller. Android's keyboard is made for fingers, can't be driven
 * well with a D-pad, and covers the game, so we draw our own across the lower 45% of the
 * screen, leaving the console's text visible above it.
 *
 * It's built the same way as the pause menu (InGameMenu), for the same reasons:
 *  - plain Android Views, because SDL's game screen can't host Compose easily;
 *  - its own cursor ([row], [col]) instead of Android's focus, because the game screen is in
 *    "touch mode", where Android won't move focus with a D-pad. EngineActivity hands us every
 *    pad press while we're open ([handleKey], [handleMotion]) and we paint the highlight.
 *
 * What it draws comes from KeyboardLayout (the keys) and QuickKeys (the pills on top). What it
 * types goes through the Typist, which makes every key look like a real USB keyboard press.
 *
 * Pad controls (the plan's table):
 *   D-pad or left stick  move the highlight (holding repeats)
 *   A                    press the highlighted key
 *   B                    Backspace (holding repeats)
 *   X                    Space            Y   Shift
 *   LB / RB              earlier / later command in the console's history
 *   Start                Enter            Select   close (EngineActivity also closes the console)
 * Touch works at the same time: tap any key.
 */
@SuppressLint("ViewConstructor")
class OnScreenKeyboard(
    context: Context,
    /** UZDoom and Raze: true. Chocolate Doom: false (see KeyboardLayout for what changes). */
    private val hasConsole: Boolean,
    private val quickKeys: List<QuickKeys.QuickKey>,
    private val typist: Typist,
    /** Select: close the keyboard (and the console). */
    private val onClose: () -> Unit,
) : LinearLayout(context) {

    private val u = resources.displayMetrics.heightPixels / 720f
    private val handler = Handler(Looper.getMainLooper())

    private var page = Page.LETTERS
    private var shift = false

    /** Cursor: row 0 is the quick keys (if any), then the keyboard's rows, top to bottom. */
    private var row = 1
    private var col = 0

    /** The views of each row, in the same order as the cursor rows. */
    private val rowViews = mutableListOf<List<TextView>>()
    /** What each view does, in the same shape as [rowViews]. */
    private val rowActions = mutableListOf<List<() -> Unit>>()
    /** How to repaint each key's face (labels change with Shift). */
    private val keyFaces = mutableMapOf<TextView, KeyboardLayout.Key>()

    private val quickScroll = HorizontalScrollView(context)
    private val keysArea = LinearLayout(context)
    /** Chocolate Doom only: what you've typed so far, because the game shows nothing until a cheat works. */
    private val typedStrip = TextView(context)
    private var typedSoFar = ""

    init {
        orientation = VERTICAL
        visibility = View.GONE
        isClickable = true  // touches on the keyboard mustn't fall through to the game
        setPadding(px(24), px(10), px(24), px(8))
        background = GradientDrawable().apply {
            cornerRadii = floatArrayOf(18 * u, 18 * u, 18 * u, 18 * u, 0f, 0f, 0f, 0f)
            setColor(Color.argb(240, 10, 11, 14))
        }

        if (!hasConsole) {
            typedStrip.apply {
                typeface = resources.getFont(R.font.inter_semibold)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, 17f * u * TEXT_SCALE)
                setTextColor(Color.WHITE)
                letterSpacing = 0.12f
                gravity = Gravity.CENTER
            }
            addView(typedStrip, LayoutParams(LayoutParams.MATCH_PARENT, px(30)))
        }

        quickScroll.isHorizontalScrollBarEnabled = false
        val pills = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        quickScroll.addView(pills)
        addView(quickScroll, LayoutParams(LayoutParams.MATCH_PARENT, px(44)).apply { bottomMargin = px(8) })
        val pillViews = quickKeys.map { key ->
            text(key.label, 15f, R.font.inter_semibold).apply {
                setPadding(px(16), 0, px(16), 0)
                gravity = Gravity.CENTER
                pills.addView(this, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, px(38)).apply { marginEnd = px(8) })
            }
        }
        rowViews.add(pillViews)
        rowActions.add(quickKeys.mapIndexed { i, key -> { moveTo(0, i); quickKey(key) } })
        pillViews.forEachIndexed { i, view -> view.setOnClickListener { rowActions[0][i]() } }

        keysArea.orientation = VERTICAL
        // 1000 units wide, or less on a narrow screen (the Thor's bottom screen is 1240 pixels).
        val keysWidth = minOf(px(1000), resources.displayMetrics.widthPixels - px(48))
        addView(keysArea, LayoutParams(keysWidth, 0, 1f).apply { gravity = Gravity.CENTER_HORIZONTAL })
        addView(
            text(hint(), 13f, R.font.inter_medium).apply {
                setTextColor(Color.argb(150, 255, 255, 255))
                gravity = Gravity.CENTER
            },
            LayoutParams(LayoutParams.MATCH_PARENT, px(22)),
        )
        buildKeys()
    }

    /** Opens the keyboard fresh: letters page, no Shift, cursor on Q. */
    fun open() {
        page = Page.LETTERS
        shift = false
        typedSoFar = ""
        waitingFor = null
        waitingLeft = 0
        buildKeys()
        visibility = View.VISIBLE
        moveTo(2, 0)
        quickScroll.scrollTo(0, 0)
        showTyped()
    }

    fun close() {
        stopRepeat()
        visibility = View.GONE
    }

    val isOpen: Boolean get() = visibility == View.VISIBLE

    // --- Pad input ---------------------------------------------------------------------------

    /**
     * A button press while the keyboard is open. Everything is acted on when it goes down;
     * Backspace and the D-pad repeat while held (we time the repeats ourselves, because pad
     * buttons don't repeat on their own).
     */
    fun handleKey(event: KeyEvent) {
        val down = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        if (event.action == KeyEvent.ACTION_UP) {
            if (event.keyCode == heldKey) stopRepeat()
            return
        }
        if (!down) return
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> repeat(event.keyCode) { move(0, -1) }
            KeyEvent.KEYCODE_DPAD_DOWN -> repeat(event.keyCode) { move(0, 1) }
            KeyEvent.KEYCODE_DPAD_LEFT -> repeat(event.keyCode) { move(-1, 0) }
            KeyEvent.KEYCODE_DPAD_RIGHT -> repeat(event.keyCode) { move(1, 0) }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> rowActions.getOrNull(row)?.getOrNull(col)?.invoke()
            KeyEvent.KEYCODE_BUTTON_B -> repeat(event.keyCode) { act(Action.Press(Typist.Special.BACKSPACE)) }
            KeyEvent.KEYCODE_BUTTON_X -> if (hasConsole) act(Action.Type(' '))
            KeyEvent.KEYCODE_BUTTON_Y -> act(Action.Shift)
            KeyEvent.KEYCODE_BUTTON_L1 -> if (hasConsole) act(Action.Press(Typist.Special.UP))
            KeyEvent.KEYCODE_BUTTON_R1 -> if (hasConsole) act(Action.Press(Typist.Special.DOWN))
            KeyEvent.KEYCODE_BUTTON_START -> act(Action.Press(Typist.Special.ENTER))
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BACK -> onClose()
        }
    }

    /** Which way the hat or stick points now, as (dx, dy), each -1, 0 or 1. */
    private var stickDirection = 0 to 0

    /**
     * The Thor's D-pad is a "hat" (it arrives as motion, not key presses), and the left stick
     * moves the highlight too. A new direction moves once, then repeats while held.
     */
    fun handleMotion(event: MotionEvent) {
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = event.getAxisValue(MotionEvent.AXIS_Y)
        val dx = when { hatX < -0.5f || stickX < -0.6f -> -1; hatX > 0.5f || stickX > 0.6f -> 1; else -> 0 }
        val dy = when { hatY < -0.5f || stickY < -0.6f -> -1; hatY > 0.5f || stickY > 0.6f -> 1; else -> 0 }
        // One direction at a time: up/down wins over a slightly diagonal push.
        val direction = if (dy != 0) 0 to dy else dx to 0
        if (direction == stickDirection) return
        stickDirection = direction
        if (heldKey == STICK) stopRepeat()
        if (direction != (0 to 0)) repeat(STICK) { move(direction.first, direction.second) }
    }

    // --- Holding a button --------------------------------------------------------------------

    /** The button (or [STICK]) being held, whose action repeats. */
    private var heldKey = 0
    private var repeating: Runnable? = null

    /** Does [action] now, then again every [REPEAT_MS] after [REPEAT_DELAY_MS], until let go. */
    private fun repeat(key: Int, action: () -> Unit) {
        stopRepeat()
        action()
        heldKey = key
        val runnable = object : Runnable {
            override fun run() {
                action()
                handler.postDelayed(this, REPEAT_MS)
            }
        }
        repeating = runnable
        handler.postDelayed(runnable, REPEAT_DELAY_MS)
    }

    private fun stopRepeat() {
        repeating?.let { handler.removeCallbacks(it) }
        repeating = null
        heldKey = 0
    }

    // --- The cursor --------------------------------------------------------------------------

    /**
     * Moves the highlight. Left and right stop at the ends of a row. Up and down land on the
     * key nearest the same spot, because rows have different numbers of keys.
     */
    private fun move(dx: Int, dy: Int) {
        if (dy == 0) {
            moveTo(row, col + dx)
            return
        }
        var target = row + dy
        if (target == 0 && rowViews[0].isEmpty()) target += dy
        if (target !in rowViews.indices) return
        moveTo(target, nearest(rowViews[row].getOrNull(col), rowViews[target]))
    }

    /** The index of the key in [candidates] whose middle is closest to the middle of [from]. */
    private fun nearest(from: View?, candidates: List<View>): Int {
        if (from == null) return 0
        val x = centreOnScreen(from)
        return candidates.indices.minByOrNull { kotlin.math.abs(centreOnScreen(candidates[it]) - x) } ?: 0
    }

    private fun centreOnScreen(view: View): Int {
        val where = IntArray(2)
        view.getLocationOnScreen(where)
        return where[0] + view.width / 2
    }

    private fun moveTo(newRow: Int, newCol: Int) {
        row = newRow.coerceIn(0, rowViews.lastIndex)
        col = newCol.coerceIn(0, (rowViews[row].size - 1).coerceAtLeast(0))
        paint()
        // Keep the highlighted pill in view as the cursor goes along the quick-key row.
        if (row == 0) rowViews[0].getOrNull(col)?.let { quickScroll.requestChildRectangleOnScreen(it, android.graphics.Rect(0, 0, it.width, it.height), false) }
    }

    // --- What keys do ------------------------------------------------------------------------

    private fun act(action: Action) {
        when (action) {
            is Action.Type -> {
                val c = if (shift && action.char.isLetter()) action.char.uppercaseChar() else action.char
                typist.type(c.toString())
                // One more character of the value a cheat is waiting for (IDCLEV's digits).
                if (waitingLeft > 0 && --waitingLeft == 0) waitingFor = null
                typed(typedSoFar + c)
                if (shift) setShift(false)  // Shift is for one letter, like a phone keyboard
            }
            is Action.Press -> {
                typist.press(action.key)
                // Doom can't take back a key: Enter or Backspace while a cheat waits for its
                // value would count as part of the value, so the cheat is spoilt. Say so plainly.
                if (waitingFor != null && (action.key == Typist.Special.ENTER || action.key == Typist.Special.BACKSPACE)) {
                    waitingFor = null
                    waitingLeft = 0
                    typed("")
                    return
                }
                when (action.key) {
                    Typist.Special.ENTER -> typed("")
                    Typist.Special.BACKSPACE -> typed(typedSoFar.dropLast(1))
                    else -> Unit
                }
            }
            Action.Shift -> setShift(!shift)
            Action.SwitchPage -> {
                page = if (page == Page.LETTERS) Page.SYMBOLS else Page.LETTERS
                buildKeys()
                moveTo(row, col)
            }
        }
    }

    /**
     * A quick key: type the whole thing, and press Enter if it's complete and there's a console.
     *
     * One that waits for a value moves the cursor straight to where the value is typed: the
     * number row for IDCLEV and IDMUS, the letters for the rest. This matters for cheats:
     * Doom takes the very next keys you press as the value, so a stray press on the way (the
     * "7" under the IDCLEV pill, say) used it up, and the game ignored the cheat without a word.
     */
    private fun quickKey(key: QuickKeys.QuickKey) {
        typist.type(key.text)
        if (key.enter) typist.press(Typist.Special.ENTER)
        waitingFor = key.takeIf { it.needsValue && it.valueLength > 0 }
        waitingLeft = waitingFor?.valueLength ?: 0
        // A quick key starts a new code, so the strip shows just that one (not "IDDQDIDKFA").
        typed(if (key.enter) "" else key.text)
        if (key.needsValue) {
            if (page != Page.LETTERS) {
                page = Page.LETTERS
                buildKeys()
            }
            moveTo(if (key.valueIsDigits) DIGITS_ROW else LETTERS_ROW, 0)
        }
    }

    /** A cheat waiting for its value (IDCLEV, IDMUS, IDBEHOLD), and how many characters are left. */
    private var waitingFor: QuickKeys.QuickKey? = null
    private var waitingLeft = 0

    private fun setShift(on: Boolean) {
        shift = on
        for ((view, key) in keyFaces) view.text = KeyboardLayout.label(key, shift)
        paint()
    }

    // --- Chocolate Doom's typed-so-far strip -------------------------------------------------

    private val clearTyped = Runnable { typed("") }

    /**
     * Shows [text] in the strip, and clears it after 3 seconds without typing. Not while a
     * cheat waits for its value: then the strip stays, so you can see what it still needs.
     */
    private fun typed(text: String) {
        if (hasConsole) return
        typedSoFar = text
        showTyped()
        handler.removeCallbacks(clearTyped)
        if (text.isNotEmpty() && waitingFor == null) handler.postDelayed(clearTyped, TYPED_CLEAR_MS)
    }

    private fun showTyped() {
        if (hasConsole) return
        val waiting = waitingFor
        typedStrip.text = when {
            // "IDCLEV _ _   ·   episode, map (e.g. 1 3)", then "IDCLEV1 _", then "IDCLEV13".
            waiting != null -> typedSoFar.uppercase() + " _".repeat(waitingLeft) + "   ·   " + waiting.valueHint
            else -> typedSoFar.uppercase().ifEmpty { "Type a cheat code" }
        }
        typedStrip.setTextColor(if (typedSoFar.isEmpty()) Color.argb(120, 255, 255, 255) else Color.WHITE)
    }

    // --- Drawing -----------------------------------------------------------------------------

    /** (Re)builds the key rows for the current page. The quick-key row (row 0) stays. */
    private fun buildKeys() {
        keysArea.removeAllViews()
        keyFaces.clear()
        while (rowViews.size > 1) rowViews.removeAt(rowViews.lastIndex)
        while (rowActions.size > 1) rowActions.removeAt(rowActions.lastIndex)
        for (keys in KeyboardLayout.rows(page, hasConsole)) {
            val line = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                weightSum = ROW_UNITS
            }
            val views = keys.map { key ->
                text(KeyboardLayout.label(key, shift), if (key.label.length > 1) 16f else 20f, R.font.inter_semibold).apply {
                    gravity = Gravity.CENTER
                    keyFaces[this] = key
                    line.addView(this, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, key.width).apply {
                        setMargins(px(3), px(3), px(3), px(3))
                    })
                }
            }
            val index = rowViews.size
            rowViews.add(views)
            rowActions.add(keys.mapIndexed { i, key -> { moveTo(index, i); act(key.action) } })
            views.forEachIndexed { i, view -> view.setOnClickListener { rowActions[index][i]() } }
            keysArea.addView(line, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }

    /** White with dark text under the cursor; a faint panel otherwise. Shift lights up when on. */
    private fun paint() {
        rowViews.forEachIndexed { r, views ->
            views.forEachIndexed { c, view ->
                val here = r == row && c == col
                val key = keyFaces[view]
                val special = key != null && key.action !is Action.Type
                val lit = key?.action == Action.Shift && shift
                view.background = GradientDrawable().apply {
                    cornerRadius = (if (r == 0) 19f else 10f) * u
                    setColor(
                        when {
                            here -> Color.WHITE
                            lit -> Color.argb(110, 255, 255, 255)
                            special || r == 0 -> Color.argb(40, 255, 255, 255)
                            else -> Color.argb(22, 255, 255, 255)
                        },
                    )
                }
                view.setTextColor(if (here) Color.rgb(17, 19, 24) else Color.WHITE)
            }
        }
    }

    private fun hint() = if (hasConsole) {
        "A type   B ⌫   X space   Y shift   LB/RB history   Start enter   Select close"
    } else {
        "A type   B ⌫   Y shift   Start enter   Select close"
    }

    private fun px(units: Int): Int = (units * u).toInt()

    private fun text(value: String, size: Float, font: Int) = TextView(context).apply {
        text = value
        typeface = resources.getFont(font)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u * TEXT_SCALE)
        setTextColor(Color.WHITE)
        includeFontPadding = false
    }

    companion object {
        /** Hold a direction or B this long before it starts repeating... */
        private const val REPEAT_DELAY_MS = 400L
        /** ...then repeat this often. */
        private const val REPEAT_MS = 90L
        /** Chocolate Doom's typed-so-far strip clears after this long without typing. */
        private const val TYPED_CLEAR_MS = 3_000L
        /** Every row is laid out on 11 letter-widths, so shorter rows sit in the middle. */
        private const val ROW_UNITS = 11f
        /** Cursor rows: 0 is the quick keys, 1 the numbers, 2 the top row of letters. */
        private const val DIGITS_ROW = 1
        private const val LETTERS_ROW = 2
        /** Stands for "the stick or hat" in [heldKey] (not a real key code). */
        private const val STICK = -1
    }

    /** For FrameLayout.addView: the bottom 45% of the screen. */
    fun layoutParams(screenHeight: Int) =
        FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (screenHeight * 0.45f).toInt(), Gravity.BOTTOM)
}
