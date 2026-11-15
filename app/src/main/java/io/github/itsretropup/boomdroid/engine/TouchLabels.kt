package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * The small words under each touch button, so a player without a controller knows what each
 * one does. They describe the controller layouts the engines are given (ChocolateDoom.kt,
 * UzDoom.kt, Raze.kt), so keep them in step when a layout changes.
 *
 * Kept apart from TouchControls (an Android View) so plain unit tests can check it.
 */
object TouchLabels {

    private val COMMON = mapOf(
        "A" to "Fire", "RT" to "Fire", "LT" to "Run", "B" to "Use", "Y" to "Map",
        "LB" to "Prev", "RB" to "Next", "Start" to "Menu", "Select" to "Map",
    )

    fun labelsFor(engine: Engine, game: KnownGame): Map<String, String> = when {
        // Chocolate Doom is the 1993 game: no jumping, so X does nothing there.
        // Its automap is on Y only, so Select is left unlabelled too.
        engine == Engine.CHOCOLATE_DOOM -> COMMON - "Select"
        // Blood's layout (see Raze.controlsFor): LT jumps, RB is alt-fire, LB next weapon, X runs.
        game == KnownGame.BLOOD || game == KnownGame.BLOOD_CRYPTIC ->
            COMMON + mapOf("LT" to "Jump", "RB" to "Alt fire", "LB" to "Next", "X" to "Run")
        else -> COMMON + ("X" to "Jump")
    }
}
