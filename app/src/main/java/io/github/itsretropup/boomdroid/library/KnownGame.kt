package io.github.itsretropup.boomdroid.library

/** Which engine runs a game by default. See [io.github.itsretropup.boomdroid.engine.CommandLine.engineFor]. */
enum class Engine {
    /** Plays Doom like the 1990s original. WADs and .deh patches only. */
    CHOCOLATE_DOOM,
    /** A modern engine (milestone 6): Heretic, Hexen, and PK3 mods for any game. */
    UZDOOM,
    /** The Build engine games (Duke Nukem 3D, Blood, Shadow Warrior...), in GZDoom's sister engine. */
    RAZE,
}

/**
 * Families of games, for the headings in the game list. Games in one family were made with
 * the same 1990s engine and share mods and controls.
 */
enum class GameFamily(val heading: String) {
    DOOM("Doom"),
    BUILD("Build"),
}

/**
 * Every game BoomDroid knows about. An `enum class` is a fixed list of values: the compiler
 * knows them all, and each one carries its own data.
 *
 * [defaultFileName] is the main game file's usual name. Files are recognised by what's inside
 * them (see [WadInspector] and [BuildGames]), not by name, so a renamed file still works.
 *
 * The order here is the order of the game list.
 */
enum class KnownGame(
    val title: String,
    val defaultFileName: String,
    val engine: Engine,
    /** True for Freedoom, which is free to share and ships inside the APK. */
    val bundled: Boolean = false,
    /**
     * True for official expansions that need their main game's files too (Duke It Out in D.C.
     * needs Duke Nukem 3D's). They only appear in the list once they're found, so the list
     * isn't full of locked add-ons nobody owns.
     */
    val addon: Boolean = false,
) {
    FREEDOOM1("Freedoom: Phase 1", "freedoom1.wad", Engine.CHOCOLATE_DOOM, bundled = true),
    FREEDOOM2("Freedoom: Phase 2", "freedoom2.wad", Engine.CHOCOLATE_DOOM, bundled = true),
    DOOM("Doom / Ultimate Doom", "doom.wad", Engine.CHOCOLATE_DOOM),
    DOOM2("Doom II", "doom2.wad", Engine.CHOCOLATE_DOOM),
    TNT("Final Doom: TNT Evilution", "tnt.wad", Engine.CHOCOLATE_DOOM),
    PLUTONIA("Final Doom: The Plutonia Experiment", "plutonia.wad", Engine.CHOCOLATE_DOOM),
    HERETIC("Heretic", "heretic.wad", Engine.UZDOOM),
    HEXEN("Hexen", "hexen.wad", Engine.UZDOOM),

    // --- Build engine games, played in Raze. The file names are the ones Raze looks for. ---
    DUKE3D("Duke Nukem 3D", "DUKE3D.GRP", Engine.RAZE),
    DUKE_DC("Duke It Out in D.C.", "DUKEDC.GRP", Engine.RAZE, addon = true),
    DUKE_CARIBBEAN("Duke Caribbean: Life's a Beach", "VACATION.GRP", Engine.RAZE, addon = true),
    DUKE_NUCLEAR_WINTER("Duke: Nuclear Winter", "NWINTER.GRP", Engine.RAZE, addon = true),
    BLOOD("Blood", "BLOOD.RFF", Engine.RAZE),
    BLOOD_CRYPTIC("Blood: Cryptic Passage", "CRYPTIC.INI", Engine.RAZE, addon = true),
    SHADOW_WARRIOR("Shadow Warrior", "SW.GRP", Engine.RAZE),
    SW_WANTON("Shadow Warrior: Wanton Destruction", "WD.GRP", Engine.RAZE, addon = true),
    SW_TWIN_DRAGON("Shadow Warrior: Twin Dragon", "TD.GRP", Engine.RAZE, addon = true),
    REDNECK("Redneck Rampage", "REDNECK.GRP", Engine.RAZE),
    REDNECK_RIDES_AGAIN("Redneck Rampage Rides Again", "REDNECK.GRP", Engine.RAZE),
    REDNECK_ROUTE66("Redneck Rampage: Suckin' Grits on Route 66", "GAME66.CON", Engine.RAZE, addon = true),
    EXHUMED("PowerSlave / Exhumed", "STUFF.DAT", Engine.RAZE),
    NAM("NAM", "NAM.GRP", Engine.RAZE),
    NAPALM("NAPALM", "NAPALM.GRP", Engine.RAZE, addon = true),
    WW2GI("WWII GI", "WW2GI.GRP", Engine.RAZE),
    PLATOON_LEADER("WWII GI: Platoon Leader", "PLATOONL.DAT", Engine.RAZE, addon = true),
    ;

    /**
     * True for games whose main file needs other files next to it: Blood's BLOOD.RFF needs
     * SOUNDS.RFF, GUI.RFF and its picture files, and the two add-ons are extra files inside
     * their main game's folder. These must be copied into iwads/ as a whole folder.
     */
    val needsFolder: Boolean
        get() = this == BLOOD || this == BLOOD_CRYPTIC || this == REDNECK_ROUTE66

    /** Which family's heading this game is listed under. */
    val family: GameFamily get() = if (engine == Engine.RAZE) GameFamily.BUILD else GameFamily.DOOM
}
