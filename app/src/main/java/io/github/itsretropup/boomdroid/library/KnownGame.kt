package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine

/**
 * The families of games, for the headings in the Game step. Games of one family were made with
 * the same 1990s engine, so they share mods and controls.
 */
enum class GameFamily(val heading: String) {
    DOOM("Doom"),
    BUILD("Build"),
    WOLF("Wolfenstein"),
    QUAKE("Quake"),
}

/**
 * Every base game BoomDroid plays, in the order the game list shows them: the Doom family
 * first, then the Build family, then Wolfenstein, then Quake (the order Alex picked).
 *
 * Files are recognised by what's inside them (see [WadInspector] and [BuildGames]), not by
 * their names, so a renamed doom2.wad still works. [fileName] is only the usual name, used for
 * messages.
 *
 * An enum class is a fixed list: each value carries its own data, and the compiler knows them all.
 */
enum class KnownGame(
    val title: String,
    /** The small line above the title on the Games tab's banner. */
    val kicker: String,
    val fileName: String,
    /** Its own folder inside mods/ ("doom2" = mods/doom2). */
    val folder: String,
    /**
     * The engines that can run it, best first. Chocolate Doom and Crispy Doom only play Doom,
     * Doom II and Final Doom; Heretic, Hexen, Strife and Chex Quest need UZDoom; the Build games
     * (Duke Nukem 3D, Blood...) need Raze.
     */
    val engines: List<Engine> = listOf(Engine.CHOCOLATE_DOOM, Engine.CRISPY_DOOM, Engine.UZDOOM),
) {
    DOOM("Doom", "Knee-deep in the dead", "doom.wad", "doom"),
    DOOM2("Doom II", "Hell on Earth", "doom2.wad", "doom2"),
    TNT("TNT: Evilution", "Final Doom", "tnt.wad", "tnt"),
    PLUTONIA("Plutonia", "Final Doom", "plutonia.wad", "plutonia"),
    HERETIC("Heretic", "Quest of the Serpent Riders", "heretic.wad", "heretic", engines = listOf(Engine.UZDOOM)),
    HEXEN("Hexen", "Beyond Heretic", "hexen.wad", "hexen", engines = listOf(Engine.UZDOOM)),
    STRIFE("Strife", "Quest for the Sigil", "strife1.wad", "strife", engines = listOf(Engine.UZDOOM)),
    CHEX("Chex Quest", "Eat your greens", "chex.wad", "chex", engines = listOf(Engine.UZDOOM)),
    /** Hacx 1.2: a 1997 commercial Doom II conversion, freeware since 2000. UZDoom only, as its own game ("Hacx" in UZDoom). */
    HACX("Hacx", "Twitch 'n Kill · Free game", "hacx.wad", "hacx", engines = listOf(Engine.UZDOOM)),
    // Free games: BoomDroid doesn't ship them, but knows them when you add their files.
    FREEDOOM1("Freedoom 1", "Free game · Phase 1", "freedoom1.wad", "freedoom1"),
    FREEDOOM2("Freedoom 2", "Free game · Phase 2", "freedoom2.wad", "freedoom2"),

    // --- The Build engine games, played in Raze. Each add-on follows its main game. ---
    DUKE3D("Duke Nukem 3D", "Come get some", "DUKE3D.GRP", "duke3d", engines = listOf(Engine.RAZE)),
    DUKE_DC("Duke It Out in D.C.", "Duke Nukem 3D add-on", "DUKEDC.GRP", "duke-dc", engines = listOf(Engine.RAZE)),
    DUKE_CARIBBEAN("Duke Caribbean", "Life's a Beach", "VACATION.GRP", "duke-caribbean", engines = listOf(Engine.RAZE)),
    DUKE_NUCLEAR_WINTER("Duke: Nuclear Winter", "Duke Nukem 3D add-on", "NWINTER.GRP", "duke-nuclear-winter", engines = listOf(Engine.RAZE)),
    BLOOD("Blood", "Be afraid, be very afraid", "BLOOD.RFF", "blood", engines = listOf(Engine.RAZE)),
    BLOOD_CRYPTIC("Blood: Cryptic Passage", "Blood add-on", "CRYPTIC.INI", "blood-cryptic", engines = listOf(Engine.RAZE)),
    SHADOW_WARRIOR("Shadow Warrior", "Lo Wang is here", "SW.GRP", "shadow-warrior", engines = listOf(Engine.RAZE)),
    SW_WANTON("Wanton Destruction", "Shadow Warrior add-on", "WT.GRP", "sw-wanton", engines = listOf(Engine.RAZE)),
    SW_TWIN_DRAGON("Twin Dragon", "Shadow Warrior add-on", "TD.GRP", "sw-twin-dragon", engines = listOf(Engine.RAZE)),
    REDNECK("Redneck Rampage", "Yee-haw", "REDNECK.GRP", "redneck", engines = listOf(Engine.RAZE)),
    REDNECK_RIDES_AGAIN("Redneck Rides Again", "Redneck Rampage 2", "REDNECK.GRP", "redneck-rides-again", engines = listOf(Engine.RAZE)),
    REDNECK_ROUTE66("Redneck: Route 66", "Redneck Rampage add-on", "GAME66.CON", "redneck-route66", engines = listOf(Engine.RAZE)),
    EXHUMED("PowerSlave", "Also called Exhumed", "STUFF.DAT", "exhumed", engines = listOf(Engine.RAZE)),
    NAM("NAM", "Vietnam, 1968", "NAM.GRP", "nam", engines = listOf(Engine.RAZE)),
    NAPALM("Napalm", "NAM stand-alone", "NAPALM.GRP", "napalm", engines = listOf(Engine.RAZE)),
    WW2GI("WWII GI", "Invasion of Normandy", "WW2GI.GRP", "ww2gi", engines = listOf(Engine.RAZE)),
    PLATOON_LEADER("Platoon Leader", "WWII GI add-on", "PLATOONL.DAT", "platoon-leader", engines = listOf(Engine.RAZE)),

    // --- The Wolfenstein 3D engine games, played in ECWolf. Each is a folder of files sharing
    // one ending (VSWAP.WL6, GAMEMAPS.WL6...); [fileName] is the one we recognise it by. ---
    WOLF3D("Wolfenstein 3D", "Get Psyched!", "VSWAP.WL6", "wolf3d", engines = listOf(Engine.ECWOLF)),
    WOLF3D_SHAREWARE("Wolfenstein 3D shareware", "Episode 1 · Free to try", "VSWAP.WL1", "wolf3d-shareware", engines = listOf(Engine.ECWOLF)),
    SPEAR("Spear of Destiny", "Operation Spear", "VSWAP.SOD", "spear", engines = listOf(Engine.ECWOLF)),
    SPEAR_RETURN("Spear: Return to Danger", "Spear of Destiny mission 2", "VSWAP.SD2", "spear-return", engines = listOf(Engine.ECWOLF)),
    SPEAR_ULTIMATE("Spear: Ultimate Challenge", "Spear of Destiny mission 3", "VSWAP.SD3", "spear-ultimate", engines = listOf(Engine.ECWOLF)),
    SPEAR_DEMO("Spear of Destiny demo", "Free to try", "VSWAP.SDM", "spear-demo", engines = listOf(Engine.ECWOLF)),
    NOAH("Super 3D Noah's Ark", "Feed the animals", "VSWAP.N3D", "noah3d", engines = listOf(Engine.ECWOLF)),

    // --- Quake and its add-ons, played in vkQuake. Each is a game folder with a pak0.pak in it
    // (see QuakeGames); [fileName] says which folder. ---
    QUAKE("Quake", "1996 · All four episodes", "id1/PAK1.PAK", "quake", engines = listOf(Engine.VKQUAKE)),
    QUAKE_2021("Quake (2021 Enhanced)", "The 2021 re-release", "rerelease/id1/PAK0.PAK", "quake-2021", engines = listOf(Engine.VKQUAKE)),
    // A free game: not shipped with BoomDroid, known by its docs (see QuakeGames.identify).
    LIBREQUAKE("LibreQuake", "Free game", "id1/PAK0.PAK", "librequake", engines = listOf(Engine.VKQUAKE)),
    QUAKE_SHAREWARE("Quake shareware", "Episode 1 · Free to try", "id1/PAK0.PAK", "quake-shareware", engines = listOf(Engine.VKQUAKE)),
    QUAKE_SCOURGE("Scourge of Armagon", "Quake mission pack 1", "hipnotic/PAK0.PAK", "quake-scourge", engines = listOf(Engine.VKQUAKE)),
    QUAKE_DISSOLUTION("Dissolution of Eternity", "Quake mission pack 2", "rogue/PAK0.PAK", "quake-dissolution", engines = listOf(Engine.VKQUAKE)),
    QUAKE_DOPA("Dimension of the Past", "Quake add-on (2021 edition)", "dopa/PAK0.PAK", "quake-dopa", engines = listOf(Engine.VKQUAKE)),
    QUAKE_MG1("Dimension of the Machine", "Quake add-on (2021 edition)", "mg1/PAK0.PAK", "quake-mg1", engines = listOf(Engine.VKQUAKE)),
    ;

    /** Which heading the game is listed under. */
    val family: GameFamily
        get() = when {
            Engine.RAZE in engines -> GameFamily.BUILD
            Engine.ECWOLF in engines -> GameFamily.WOLF
            Engine.VKQUAKE in engines -> GameFamily.QUAKE
            else -> GameFamily.DOOM
        }

    /** The engine a new profile starts with: UZDoom for the Doom family, and otherwise the only one there is. */
    val defaultEngine: Engine get() = if (Engine.UZDOOM in engines) Engine.UZDOOM else engines.first()

    /**
     * The game an add-on needs next to it (Duke It Out in D.C. needs Duke Nukem 3D's own files),
     * or null for a game that stands on its own. An add-on is only listed when its main game is
     * there too: without it Raze can't start it, so a card for it would only be a dead end.
     * (These follow the "dependency" lines in Raze's own game list, grpinfo.txt.)
     */
    val requires: KnownGame?
        get() = when (this) {
            DUKE_DC, DUKE_CARIBBEAN, DUKE_NUCLEAR_WINTER -> DUKE3D
            BLOOD_CRYPTIC -> BLOOD
            SW_WANTON, SW_TWIN_DRAGON -> SHADOW_WARRIOR
            REDNECK_ROUTE66 -> REDNECK
            PLATOON_LEADER -> WW2GI
            // Spear's mission packs only hold new levels: the rest comes from Spear of Destiny itself.
            SPEAR_RETURN, SPEAR_ULTIMATE -> SPEAR
            else -> null
        }
}
