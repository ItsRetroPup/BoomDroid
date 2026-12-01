package io.github.itsretropup.boomdroid.engine

/**
 * WHY THIS FILE EXISTS (milestone T2)
 *
 * The on-screen keyboard has two parts: what keys there are (this file) and how they're drawn
 * and driven (OnScreenKeyboard.kt). Keeping the list of keys as plain data, with no Android
 * code in it, lets KeyboardLayoutTest check it on the Mac in a second, without a phone.
 *
 * There are two pages: letters (QWERTY, like a PC) and symbols (the characters console
 * commands need). Both end with the same bottom row of special keys. A few keys only make sense
 * where there is a console (UZDoom, Raze), so Chocolate Doom's keyboard leaves them out:
 *   Tab    finishes a word in the console; Chocolate Doom has nothing to finish.
 *   Space  is the "use" key in Chocolate Doom (it would open doors), and cheats need no spaces.
 *   arrows go back through the console's history; in Chocolate Doom they would walk the player.
 */
object KeyboardLayout {

    /** What a key does when pressed. */
    sealed interface Action {
        /** Types a character. Letters follow Shift. */
        data class Type(val char: Char) : Action
        /** A key that types nothing: Enter, Backspace, Tab, arrows. */
        data class Press(val key: Typist.Special) : Action
        /** Capital letters for the next letter. */
        data object Shift : Action
        /** Swaps between the letters page and the symbols page. */
        data object SwitchPage : Action
    }

    /** One key: the words on it, what it does, and how wide it is (1 = a letter key). */
    data class Key(val label: String, val action: Action, val width: Float = 1f)

    enum class Page { LETTERS, SYMBOLS }

    /** The rows of [page], top to bottom, for an engine with or without a console. */
    fun rows(page: Page, hasConsole: Boolean): List<List<Key>> = when (page) {
        Page.LETTERS -> listOf(
            chars("1234567890"),
            chars("qwertyuiop"),
            chars("asdfghjkl"),
            listOf(Key("Shift", Action.Shift, 1.5f)) + chars("zxcvbnm") + backspace(),
        )
        Page.SYMBOLS -> listOf(
            chars("1234567890"),
            chars("-_=+.,/\"';"),
            chars(":()[]<>!?*"),
            chars("#") + backspace(),
        )
    } + listOf(bottomRow(page, hasConsole))

    /** ?123 (or ABC), Tab, Space, the history arrows, Enter. */
    fun bottomRow(page: Page, hasConsole: Boolean): List<Key> = buildList {
        add(Key(if (page == Page.LETTERS) "?123" else "ABC", Action.SwitchPage, 1.5f))
        if (hasConsole) add(Key("Tab", Action.Press(Typist.Special.TAB), 1.5f))
        if (hasConsole) add(Key("Space", Action.Type(' '), 4f))
        if (hasConsole) add(Key("↑", Action.Press(Typist.Special.UP)))
        if (hasConsole) add(Key("↓", Action.Press(Typist.Special.DOWN)))
        add(Key("Enter", Action.Press(Typist.Special.ENTER), 2f))
    }

    /** The label a character key shows: letters as capitals when Shift is on. */
    fun label(key: Key, shift: Boolean): String {
        val action = key.action
        return if (action is Action.Type && action.char.isLetter()) {
            if (shift) action.char.uppercase() else action.char.toString()
        } else key.label
    }

    private fun chars(text: String) = text.map { Key(it.toString(), Action.Type(it)) }

    private fun backspace() = listOf(Key("⌫", Action.Press(Typist.Special.BACKSPACE), 1.5f))
}
