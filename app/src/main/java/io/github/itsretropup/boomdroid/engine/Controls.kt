package io.github.itsretropup.boomdroid.engine

/**
 * The in-game controller layout, in words: shown in the in-game menu's "Controls" panel and
 * under the touch buttons. It describes the layouts the engines are given (ChocolateDoom.kt and
 * UzDoom.kt), so keep them in step when a layout changes.
 *
 * Plain Kotlin with no Android code, so ControlsTest can check it on your computer.
 */
object Controls {

    /** The rows of the Controls panel: button(s) on the left, what they do on the right. */
    fun help(engine: Engine): List<Pair<String, String>> = buildList {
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
    fun touchLabels(engine: Engine): Map<String, String> = buildMap {
        put("A", "Fire"); put("RT", "Fire"); put("LT", "Run"); put("B", "Use"); put("Y", "Map")
        put("LB", "Prev"); put("RB", "Next"); put("Start", "Menu"); put("Select", "BoomDroid")
        if (engine == Engine.UZDOOM) put("X", "Jump")
    }
}
