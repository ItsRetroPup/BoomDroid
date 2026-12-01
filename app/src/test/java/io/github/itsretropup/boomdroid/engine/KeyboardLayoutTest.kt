package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.engine.KeyboardLayout.Action
import io.github.itsretropup.boomdroid.engine.KeyboardLayout.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the keys of the on-screen keyboard (see the top of KeyboardLayout.kt). */
class KeyboardLayoutTest {

    private fun typed(row: List<KeyboardLayout.Key>) =
        row.mapNotNull { (it.action as? Action.Type)?.char }.joinToString("")

    @Test
    fun lettersAreQwerty() {
        val rows = KeyboardLayout.rows(Page.LETTERS, hasConsole = true)
        assertEquals("1234567890", typed(rows[0]))
        assertEquals("qwertyuiop", typed(rows[1]))
        assertEquals("asdfghjkl", typed(rows[2]))
        assertEquals("zxcvbnm", typed(rows[3]))
        assertEquals(Action.Shift, rows[3].first().action)
        assertEquals(Action.Press(Typist.Special.BACKSPACE), rows[3].last().action)
    }

    @Test
    fun symbolsPageHasEveryCharacterThePlanLists() {
        val all = KeyboardLayout.rows(Page.SYMBOLS, hasConsole = true).joinToString("") { typed(it) }
        for (c in "-_=+.,/\"';:()[]<>!?*#") assertTrue("missing $c", c in all)
    }

    @Test
    fun consoleBottomRowHasTabSpaceArrowsAndEnter() {
        val labels = KeyboardLayout.bottomRow(Page.LETTERS, hasConsole = true).map { it.label }
        assertEquals(listOf("?123", "Tab", "Space", "↑", "↓", "Enter"), labels)
        assertEquals("ABC", KeyboardLayout.bottomRow(Page.SYMBOLS, hasConsole = true).first().label)
    }

    @Test
    fun chocolateDoomLeavesOutKeysThatWouldMoveThePlayer() {
        val actions = KeyboardLayout.rows(Page.LETTERS, hasConsole = false).flatten().map { it.action }
        assertFalse(Action.Type(' ') in actions)
        assertFalse(Action.Press(Typist.Special.TAB) in actions)
        assertFalse(Action.Press(Typist.Special.UP) in actions)
        assertTrue(Action.Press(Typist.Special.ENTER) in actions)
    }

    @Test
    fun shiftShowsCapitalsOnLettersOnly() {
        val q = KeyboardLayout.Key("q", Action.Type('q'))
        val one = KeyboardLayout.Key("1", Action.Type('1'))
        assertEquals("Q", KeyboardLayout.label(q, shift = true))
        assertEquals("q", KeyboardLayout.label(q, shift = false))
        assertEquals("1", KeyboardLayout.label(one, shift = true))
    }
}
