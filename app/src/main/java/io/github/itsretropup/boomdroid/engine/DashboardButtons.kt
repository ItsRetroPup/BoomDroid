package io.github.itsretropup.boomdroid.engine

import android.view.KeyEvent

/**
 * WHY THIS FILE EXISTS (milestone T3)
 *
 * The big touch buttons on the second-screen dashboard, per engine, as plain data. Like
 * QuickKeys and KeyboardLayout, keeping the list apart from the drawing (Dashboard.kt) lets
 * DashboardButtonsTest check it on the Mac without a phone.
 *
 * Every button is a key press the app already knows how to send (the same tapKey() the pause
 * menu's Quick save uses), so no engine code changes:
 *   1 to 7      pick a weapon slot (Build games also use 8, 9 and 0)
 *   F6 / F3     quick save / load, as in the pause menu (ECWolf: F8 quick save, see quickSaveKey)
 *   Tab         the automap in all three engines
 *   Escape      the game's own menu
 * The one exception is Console (in Chocolate Doom, where you type cheat codes), which opens BoomDroid's keyboard
 * the same way the pause-menu button does.
 */
object DashboardButtons {

    sealed interface Action {
        /** Tap this key in the game. */
        data class Key(val keyCode: Int) : Action
        /** Open the console and the keyboard (as the pause menu's button does). */
        data object Console : Action
    }

    data class Button(val label: String, val action: Action)

    /** The weapon-slot buttons: 1 to 7, and 8, 9, 0 too for Build games. */
    fun weapons(engine: Engine): List<Button> {
        val digits = if (engine == Engine.RAZE) "1234567890" else "1234567"
        return digits.map { Button(it.toString(), Action.Key(KeyEvent.KEYCODE_0 + (it - '0'))) }
    }

    /**
     * The key that quick saves. The Doom and Build engines use F6, as Doom did in 1993. Wolfenstein
     * 3D came first and has its own keys: F6 opens its controls menu, F8 is its quick save.
     */
    fun quickSaveKey(engine: Engine): Int =
        if (engine == Engine.ECWOLF) KeyEvent.KEYCODE_F8 else KeyEvent.KEYCODE_F6

    /** The row of bigger buttons under the weapons. */
    fun actions(engine: Engine): List<Button> = listOf(
        Button("Quick save", Action.Key(quickSaveKey(engine))),
        Button("Load", Action.Key(KeyEvent.KEYCODE_F3)),
        Button("Map", Action.Key(KeyEvent.KEYCODE_TAB)),
        // "Console" in every engine (Alex, F1): in Chocolate Doom it's where you type cheat codes.
        Button("Console", Action.Console),
        Button("Game menu", Action.Key(KeyEvent.KEYCODE_ESCAPE)),
    )
}
