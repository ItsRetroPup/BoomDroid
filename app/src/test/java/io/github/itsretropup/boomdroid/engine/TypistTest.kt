package io.github.itsretropup.boomdroid.engine

import android.view.KeyEvent
import io.github.itsretropup.boomdroid.engine.Typist.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Checks which messages each character becomes (see the top of Typist.kt for why). */
class TypistTest {

    @Test
    fun lettersAndDigitsUseTheirOwnKeys() {
        assertEquals(KeyEvent.KEYCODE_A, Typist.keyCodeFor('a'))
        assertEquals(KeyEvent.KEYCODE_Z, Typist.keyCodeFor('z'))
        assertEquals(KeyEvent.KEYCODE_Q, Typist.keyCodeFor('Q'))
        assertEquals(KeyEvent.KEYCODE_0, Typist.keyCodeFor('0'))
        assertEquals(KeyEvent.KEYCODE_9, Typist.keyCodeFor('9'))
        assertEquals(KeyEvent.KEYCODE_SPACE, Typist.keyCodeFor(' '))
    }

    @Test
    fun unshiftedSymbolsUseTheirKeys() {
        assertEquals(KeyEvent.KEYCODE_MINUS, Typist.keyCodeFor('-'))
        assertEquals(KeyEvent.KEYCODE_PERIOD, Typist.keyCodeFor('.'))
        assertEquals(KeyEvent.KEYCODE_SLASH, Typist.keyCodeFor('/'))
        assertEquals(KeyEvent.KEYCODE_APOSTROPHE, Typist.keyCodeFor('\''))
    }

    @Test
    fun shiftedSymbolsAndTheConsoleKeyHaveNoKey() {
        for (c in "_+\"():<>!?*#~`") assertNull("$c", Typist.keyCodeFor(c))
    }

    @Test
    fun aLetterIsTextThenDownThenUp() {
        assertEquals(
            listOf(Step.Text("g"), Step.Down(KeyEvent.KEYCODE_G), Step.Up(KeyEvent.KEYCODE_G)),
            Typist.steps('g'),
        )
    }

    @Test
    fun aCapitalKeepsItsCaseInTheText() {
        assertEquals(
            listOf(Step.Text("G"), Step.Down(KeyEvent.KEYCODE_G), Step.Up(KeyEvent.KEYCODE_G)),
            Typist.steps('G'),
        )
    }

    @Test
    fun aShiftedSymbolIsTextOnly() {
        assertEquals(listOf(Step.Text("_")), Typist.steps('_'))
    }

    @Test
    fun specialKeysAreDownAndUpOnly() {
        assertEquals(
            listOf(Step.Down(KeyEvent.KEYCODE_ENTER), Step.Up(KeyEvent.KEYCODE_ENTER)),
            Typist.steps(Typist.Special.ENTER),
        )
        assertEquals(KeyEvent.KEYCODE_DEL, Typist.Special.BACKSPACE.keyCode)
        assertEquals(KeyEvent.KEYCODE_TAB, Typist.Special.TAB.keyCode)
        assertEquals(KeyEvent.KEYCODE_DPAD_UP, Typist.Special.UP.keyCode)
    }

    @Test
    fun aWordIsEachLetterInOrder() {
        val steps = Typist.steps("god")
        assertEquals(9, steps.size)
        assertEquals(listOf("g", "o", "d"), steps.filterIsInstance<Step.Text>().map { it.text })
    }
}
