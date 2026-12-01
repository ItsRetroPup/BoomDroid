package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * WHY THIS FILE EXISTS (milestone T2)
 *
 * The row of pills on top of the on-screen keyboard: one press types a whole common command,
 * so you don't spell "give all" letter by letter with a D-pad. The lists live here, as plain
 * data, so they're easy to change and QuickKeysTest can check them on the Mac.
 *
 * Two kinds of quick key:
 *  - complete ones (god, IDDQD) type everything and, in a console, press Enter;
 *  - ones that need a value (map, summon, IDCLEV) type the start and wait for you to finish.
 *    In a console they add a space first ("map "). Chocolate Doom's cheats take their value
 *    straight after the letters (IDCLEV13), and Space there is the use key, so no space.
 *
 * Chocolate Doom has no console: its "commands" are the 1993 cheat codes, typed into the game
 * while you play. The no-clip cheat changed name between games: IDSPISPOPD in Doom, IDCLIP in
 * Doom II and Final Doom.
 */
object QuickKeys {

    /**
     * [label] is what the pill says, [text] what gets typed. [needsValue]: stop and wait for
     * you to type the rest. [enter]: press Enter after typing (consoles only).
     */
    data class QuickKey(val label: String, val text: String, val needsValue: Boolean, val enter: Boolean)

    fun forGame(engine: Engine, game: KnownGame?): List<QuickKey> = when (engine) {
        Engine.UZDOOM -> console(
            listOf("god", "buddha", "noclip", "fly", "notarget", "give all", "kill monsters", "freeze", "resurrect"),
            listOf("map", "summon"),
        )
        Engine.RAZE -> console(listOf("god", "noclip", "give all"), listOf("map"))
        Engine.CHOCOLATE_DOOM -> cheats(game)
    }

    /** The same pill for every console command: the label is the command. */
    private fun console(complete: List<String>, withValue: List<String>): List<QuickKey> =
        complete.map { QuickKey(it, it, needsValue = false, enter = true) } +
            withValue.map { QuickKey(it, "$it ", needsValue = true, enter = false) }

    private fun cheats(game: KnownGame?): List<QuickKey> {
        // Doom (and Freedoom Phase 1) kept the old name; every Doom II-based game uses IDCLIP.
        val noclip = if (game == KnownGame.DOOM || game == KnownGame.FREEDOOM1) "IDSPISPOPD" else "IDCLIP"
        fun cheat(label: String, code: String) = QuickKey(label, code.lowercase(), needsValue = false, enter = false)
        fun value(code: String) = QuickKey(code, code.lowercase(), needsValue = true, enter = false)
        return listOf(
            cheat("IDDQD", "IDDQD"),
            cheat("IDKFA", "IDKFA"),
            cheat("IDFA", "IDFA"),
            cheat("No clip", noclip),
            cheat("IDDT", "IDDT"),
            cheat("IDCHOPPERS", "IDCHOPPERS"),
            cheat("IDMYPOS", "IDMYPOS"),
            value("IDCLEV"),
            value("IDMUS"),
            value("IDBEHOLD"),
        )
    }
}
