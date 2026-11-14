package io.github.itsretropup.boomdroid.library

/** Which engine runs a game by default. See [io.github.itsretropup.boomdroid.engine.CommandLine.engineFor]. */
enum class Engine {
    /** Plays Doom like the 1990s original. WADs and .deh patches only. */
    CHOCOLATE_DOOM,
    /** A modern engine (milestone 6): Heretic, Hexen, and PK3 mods for any game. */
    UZDOOM,
}

/**
 * Every game BoomDroid knows about. An `enum class` is a fixed list of values: the compiler
 * knows them all, and each one carries its own data.
 *
 * [defaultFileName] is the IWAD's usual name. Imports are recognised by what's inside the
 * file (see [WadInspector]), not by name, so a renamed "DOOM2.WAD" still works.
 */
enum class KnownGame(
    val title: String,
    val defaultFileName: String,
    val engine: Engine,
    /** True for Freedoom, which is free to share and ships inside the APK. */
    val bundled: Boolean = false,
) {
    FREEDOOM1("Freedoom: Phase 1", "freedoom1.wad", Engine.CHOCOLATE_DOOM, bundled = true),
    FREEDOOM2("Freedoom: Phase 2", "freedoom2.wad", Engine.CHOCOLATE_DOOM, bundled = true),
    DOOM("Doom / Ultimate Doom", "doom.wad", Engine.CHOCOLATE_DOOM),
    DOOM2("Doom II", "doom2.wad", Engine.CHOCOLATE_DOOM),
    TNT("Final Doom: TNT Evilution", "tnt.wad", Engine.CHOCOLATE_DOOM),
    PLUTONIA("Final Doom: The Plutonia Experiment", "plutonia.wad", Engine.CHOCOLATE_DOOM),
    HERETIC("Heretic", "heretic.wad", Engine.UZDOOM),
    HEXEN("Hexen", "hexen.wad", Engine.UZDOOM),
}
