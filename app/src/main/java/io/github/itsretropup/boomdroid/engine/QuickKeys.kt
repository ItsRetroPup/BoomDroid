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
     *
     * For cheats that wait, the keyboard also needs to know what comes next, because Doom
     * takes the very next keys you press as the value, whatever they are:
     * [valueLength] how many characters (0 = any number, as in a console), [valueIsDigits]
     * whether they're numbers (the keyboard jumps to the number row), and [valueHint], shown
     * in the typed-so-far strip while it waits ("episode, map").
     */
    data class QuickKey(
        val label: String,
        val text: String,
        val needsValue: Boolean,
        val enter: Boolean,
        val valueLength: Int = 0,
        val valueIsDigits: Boolean = false,
        val valueHint: String = "",
    )

    fun forGame(engine: Engine, game: KnownGame?): List<QuickKey> = when (engine) {
        Engine.UZDOOM -> console(
            listOf("god", "buddha", "noclip", "fly", "notarget", "give all", "kill monsters", "freeze", "resurrect"),
            listOf("map", "summon"),
        )
        Engine.RAZE -> console(listOf("god", "noclip", "give all"), listOf("map"))
        Engine.CHOCOLATE_DOOM -> cheats(game)
        // The 1993 codes, plus some of the extra ones Crispy Doom adds.
        Engine.CRISPY_DOOM -> cheats(game) + listOf("NOTARGET", "KILLEM", "SHOWFPS").map {
            QuickKey(it, it.lowercase(), needsValue = false, enter = false)
        }
        // Wolfenstein 3D has no console and its cheats are held-down key combinations, which
        // the typing keyboard can't do. Its quick keys come with the controls (milestone W3).
        Engine.ECWOLF -> emptyList()
        // Quake has no "give all": impulse 9 gives every weapon and ammo, impulse 255 quad damage.
        Engine.VKQUAKE -> console(listOf("god", "noclip", "fly", "notarget", "impulse 9", "impulse 255"), listOf("map", "skill"))
    }

    /** The same pill for every console command: the label is the command. */
    private fun console(complete: List<String>, withValue: List<String>): List<QuickKey> =
        complete.map { QuickKey(it, it, needsValue = false, enter = true) } +
            withValue.map { QuickKey(it, "$it ", needsValue = true, enter = false) }

    private fun cheats(game: KnownGame?): List<QuickKey> {
        // Doom (and Freedoom Phase 1) kept the old name; every Doom II-based game uses IDCLIP.
        val noclip = if (game == KnownGame.DOOM || game == KnownGame.FREEDOOM1) "IDSPISPOPD" else "IDCLIP"
        fun cheat(label: String, code: String) = QuickKey(label, code.lowercase(), needsValue = false, enter = false)
        // Doom II-based games number their maps 01 to 32; Doom has episodes and maps (E1M3).
        val doomOne = game == KnownGame.DOOM || game == KnownGame.FREEDOOM1
        val levelHint = if (doomOne) "episode, map (e.g. 1 3)" else "map number (e.g. 0 7)"
        fun value(code: String, length: Int, digits: Boolean, hint: String) =
            QuickKey(code, code.lowercase(), needsValue = true, enter = false, length, digits, hint)
        return listOf(
            cheat("IDDQD", "IDDQD"),
            cheat("IDKFA", "IDKFA"),
            cheat("IDFA", "IDFA"),
            cheat("No clip", noclip),
            cheat("IDDT", "IDDT"),
            cheat("IDCHOPPERS", "IDCHOPPERS"),
            cheat("IDMYPOS", "IDMYPOS"),
            value("IDCLEV", 2, digits = true, levelHint),
            value("IDMUS", 2, digits = true, levelHint),
            value("IDBEHOLD", 1, digits = false, "V S I R A or L"),
        )
    }
}
