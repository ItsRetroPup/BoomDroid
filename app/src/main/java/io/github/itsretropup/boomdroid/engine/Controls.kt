package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * The in-game controller layout, in words: shown in the in-game menu's "Controls" panel and
 * under the touch buttons. It describes the layouts the engines are given (ChocolateDoom.kt and
 * UzDoom.kt), so keep them in step when a layout changes.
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

    /** The rows of the Controls panel: button(s) on the left, what they do on the right. */
    fun help(engine: Engine, game: KnownGame? = null): List<Pair<String, String>> =
        if (engine == Engine.RAZE && game != null) buildHelp(game) else doomHelp(engine)

    /** The Build layout: the same for every Build game (see Raze.controls). You always run. */
    private fun buildHelp(game: KnownGame) = listOf(
        "A or RT" to "Fire",
        "LT" to secondAttack(game),
        "B" to "Use / open",
        "X" to "Jump",
        "Right stick click" to "Crouch",
        "Y" to "Map",
        "LB / RB" to "Weapons",
        "D-pad left / right" to "Inventory",
        "D-pad up" to "Use item",
        "Left stick" to "Move (always run)",
        "Right stick" to "Turn and look",
        "Start" to "Game menu",
        "Select + Start" to "This menu",
    )

    private fun doomHelp(engine: Engine): List<Pair<String, String>> = buildList {
        add("A or RT" to "Fire")
        add("LT (hold)" to "Run")
        add("B" to "Use / open")
        // Chocolate Doom is the 1993 game: no jumping, and no looking up or down.
        if (engine == Engine.UZDOOM) add("X" to "Jump")
        add("Y" to "Automap")
        add("LB / RB" to "Weapons")
        add("Right stick" to if (engine == Engine.UZDOOM) "Turn and look" else "Turn")
        add("Start" to "Game menu")
        add("Select + Start" to "This menu")
    }

    /** The small word under each touch button. Select opens BoomDroid's menu on touch. */
    fun touchLabels(engine: Engine, game: KnownGame? = null): Map<String, String> = buildMap {
        if (engine == Engine.RAZE && game != null) {
            put("A", "Fire"); put("RT", "Fire"); put("LT", secondAttack(game)); put("B", "Use"); put("X", "Jump")
            put("Y", "Map"); put("LB", "Prev"); put("RB", "Next"); put("Start", "Menu"); put("Select", "BoomDroid")
            return@buildMap
        }
        put("A", "Fire"); put("RT", "Fire"); put("LT", "Run"); put("B", "Use"); put("Y", "Map")
        put("LB", "Prev"); put("RB", "Next"); put("Start", "Menu"); put("Select", "BoomDroid")
        if (engine == Engine.UZDOOM) put("X", "Jump")
    }
}
