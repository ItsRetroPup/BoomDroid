package io.github.itsretropup.boomdroid.engine

import android.os.Handler
import android.view.KeyEvent

/**
 * WHY THIS FILE EXISTS (milestone T1)
 *
 * BoomDroid's keyboard (coming in T2) must type into three different engines without changing
 * any of them. The trick is to behave exactly like a real USB keyboard. When you press "g" on a
 * real keyboard, SDL (the library under every engine) passes on two messages:
 *   - a TEXT message, "g was typed": UZDoom's and Raze's consoles read this one;
 *   - a KEY message, "the G key went down", then "went up": Chocolate Doom's cheat codes read
 *     this one, and so do the console's special keys (Enter, Backspace, arrows, Tab).
 * The Typist sends both, in the same order a real keyboard does: text first, then key down, then
 * key up a moment later.
 *
 * Timing: engines read input once per frame (Chocolate Doom 35 times a second). A key that goes
 * down and up inside one frame can be missed, so every message waits its turn on a queue, about
 * 40 ms apart.
 *
 * The part that decides *what* to send ([steps]) is plain Kotlin, so TypistTest checks it on the
 * computer, without a phone. The part that *sends* goes through [Keys], which EngineActivity
 * connects to SDL.
 */
class Typist(private val handler: Handler, private val keys: Keys) {

    /** Where the messages go. EngineActivity passes SDL's own functions. */
    interface Keys {
        fun text(text: String)
        fun down(keyCode: Int)
        fun up(keyCode: Int)
    }

    /** The keys that type no character: they only go down and up. */
    enum class Special(val keyCode: Int) {
        ENTER(KeyEvent.KEYCODE_ENTER),
        BACKSPACE(KeyEvent.KEYCODE_DEL),  // Android calls Backspace "DEL"
        TAB(KeyEvent.KEYCODE_TAB),
        UP(KeyEvent.KEYCODE_DPAD_UP),     // SDL turns these into the keyboard's arrow keys
        DOWN(KeyEvent.KEYCODE_DPAD_DOWN),
        LEFT(KeyEvent.KEYCODE_DPAD_LEFT),
        RIGHT(KeyEvent.KEYCODE_DPAD_RIGHT),
    }

    /** One message on the queue. */
    sealed interface Step {
        data class Text(val text: String) : Step
        data class Down(val keyCode: Int) : Step
        data class Up(val keyCode: Int) : Step
    }

    /** When the queue will be free again (in the handler's clock, milliseconds). */
    private var nextFree = 0L

    /** Types [text] character by character. */
    fun type(text: String) = enqueue(steps(text))

    /** Presses one key that types no character, like Enter. */
    fun press(key: Special) = enqueue(steps(key))

    /** Forgets anything not sent yet (the game is closing, for example). */
    fun cancel() {
        handler.removeCallbacksAndMessages(TOKEN)
        nextFree = 0L
    }

    private fun enqueue(steps: List<Step>) {
        val now = android.os.SystemClock.uptimeMillis()
        var at = maxOf(now, nextFree)
        for (step in steps) {
            handler.postAtTime({ send(step) }, TOKEN, at)
            at += GAP_MS
        }
        nextFree = at
    }

    private fun send(step: Step) = when (step) {
        is Step.Text -> keys.text(step.text)
        is Step.Down -> keys.down(step.keyCode)
        is Step.Up -> keys.up(step.keyCode)
    }

    companion object {
        /** The wait between two messages. */
        const val GAP_MS = 40L
        private val TOKEN = Any()

        /** What typing [text] sends, in order. */
        fun steps(text: String): List<Step> = text.flatMap { steps(it) }

        /**
         * What typing one character sends: its text, and its key down and up when it has a key
         * of its own. Characters typed with Shift on a PC keyboard ("_", "(", '"') are sent as
         * text only: pressing their key without Shift would mean a different character, and
         * only the consoles need them, which read the text.
         */
        fun steps(c: Char): List<Step> {
            val code = keyCodeFor(c) ?: return listOf(Step.Text(c.toString()))
            return listOf(Step.Text(c.toString()), Step.Down(code), Step.Up(code))
        }

        /** A key that types nothing: down, then up. */
        fun steps(key: Special): List<Step> = listOf(Step.Down(key.keyCode), Step.Up(key.keyCode))

        /**
         * The Android key code of the key that types [c] without Shift, or null.
         * Capital letters use their letter's key: the text message carries the capital.
         * The backtick has no key here on purpose: its key opens and closes the console.
         */
        fun keyCodeFor(c: Char): Int? = when (c) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (c - 'a')
            in 'A'..'Z' -> KeyEvent.KEYCODE_A + (c - 'A')
            in '0'..'9' -> KeyEvent.KEYCODE_0 + (c - '0')
            ' ' -> KeyEvent.KEYCODE_SPACE
            '-' -> KeyEvent.KEYCODE_MINUS
            '=' -> KeyEvent.KEYCODE_EQUALS
            '[' -> KeyEvent.KEYCODE_LEFT_BRACKET
            ']' -> KeyEvent.KEYCODE_RIGHT_BRACKET
            '\\' -> KeyEvent.KEYCODE_BACKSLASH
            ';' -> KeyEvent.KEYCODE_SEMICOLON
            '\'' -> KeyEvent.KEYCODE_APOSTROPHE
            ',' -> KeyEvent.KEYCODE_COMMA
            '.' -> KeyEvent.KEYCODE_PERIOD
            '/' -> KeyEvent.KEYCODE_SLASH
            else -> null
        }
    }
}
