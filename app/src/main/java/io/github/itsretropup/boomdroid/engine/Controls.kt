package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * The in-game controller layout, in words: shown in the in-game menu's "Controls" panel, on the
 * second-screen dashboard's Controls tab, and under the touch buttons. Since F1 it's built from
 * the profile's own layout (ButtonMap), so it always matches what the buttons really do.
 *
 * Plain Kotlin with no Android code, so ControlsTest can check it on your computer.
 */
object Controls {

    /**
     * What the left trigger does in a Build game. Duke, Redneck, NAM and the other Duke-engine
     * games have a quick kick; Blood has a second fire mode; Shadow Warrior and PowerSlave have
     * neither, so the trigger gets the same "second fire" slot Raze gives every game.
     */
    fun secondAttack(game: KnownGame): String = when (game) {
        KnownGame.BLOOD, KnownGame.BLOOD_CRYPTIC -> "Alt fire"
        KnownGame.SHADOW_WARRIOR, KnownGame.SW_WANTON, KnownGame.SW_TWIN_DRAGON, KnownGame.EXHUMED -> "Alt fire"
        else -> "Quick kick"
    }

    /**
     * The rows of the Controls panel: button(s) on the left, what they do on the right, for the
     * profile's real [layout] (its Buttons step, F1). Without one, BoomDroid's defaults.
     * A pair of neighbouring actions on two buttons shares a row ("LB / RB  Weapons").
     */
    fun help(
        engine: Engine,
        game: KnownGame? = null,
        layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.effective(engine, true, emptyMap()),
    ): List<Pair<String, String>> = buildList {
        val shown = mutableSetOf<ButtonMap.PadAction>()
        fun pair(first: ButtonMap.PadAction, second: ButtonMap.PadAction, name: String) {
            val a = layout[first] ?: return
            val b = layout[second] ?: return
            // "D-pad left / right" rather than "D-pad left / D-pad right".
            val right = if (a.label.startsWith("D-pad ") && b.label.startsWith("D-pad ")) b.label.removePrefix("D-pad ") else b.label
            add("${a.label} / $right" to name)
            shown += first; shown += second
        }
        for (action in ButtonMap.actions(engine)) {
            if (action in shown) continue
            when (action) {
                ButtonMap.PadAction.PREV_WEAPON -> pair(action, ButtonMap.PadAction.NEXT_WEAPON, "Weapons")
                ButtonMap.PadAction.INV_PREV -> pair(action, ButtonMap.PadAction.INV_NEXT, "Inventory")
                else -> {}
            }
            if (action in shown) continue
            val button = layout[action] ?: continue
            add(button.label to ButtonMap.label(action, game).removeSuffix(" (hold)"))
        }
        add("Left stick" to "Move")
        // Chocolate Doom is the 1993 game: no looking up or down.
        // Crispy Doom is the same until you allow free look in its Crispness menu.
        val turnOnly = engine == Engine.CHOCOLATE_DOOM || engine == Engine.CRISPY_DOOM || engine == Engine.ECWOLF
        add("Right stick" to if (turnOnly) "Turn" else "Turn and look")
        add("Start" to "Game menu")
        add("Select" to "This menu")
    }

    /**
     * The small word under each touch button: what that button does in the profile's [layout].
     * Select opens BoomDroid's menu on touch.
     */
    fun touchLabels(
        engine: Engine,
        game: KnownGame? = null,
        layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.effective(engine, true, emptyMap()),
    ): Map<String, String> = buildMap {
        for ((action, button) in layout) {
            if (button != null && button.label.length <= 2) put(button.label, ButtonMap.shortLabel(action, game))
        }
        put("Start", "Menu")
        put("Select", "BoomDroid")
    }
}
