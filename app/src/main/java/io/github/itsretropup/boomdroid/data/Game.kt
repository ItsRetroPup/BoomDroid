package io.github.itsretropup.boomdroid.data

/**
 * One entry in the launcher's game list.
 *
 * A `data class` is Kotlin's way of saying "this just holds values". Kotlin writes
 * equals(), hashCode() and toString() for us, which Compose uses to tell if a list changed.
 */
data class Game(
    val id: String,          // stable key, so Compose can track each row even if the list reorders
    val title: String,
    val iwadFile: String,    // the IWAD the engine will be given with -iwad (used from milestone 3)
    val availability: Availability,
)

/**
 * Where a game's data comes from. A sealed interface means "exactly these options and no others",
 * so a `when` over it must handle every case, and the compiler tells us if we forget one.
 */
sealed interface Availability {
    /** Freedoom: free to redistribute, so BoomDroid ships it inside the app. */
    data object Bundled : Availability

    /** Commercial games: the player must import their own copy of the file. */
    data object ImportToUnlock : Availability
}

/**
 * The fixed list for milestone 1. In milestone 4 this is replaced by a real library
 * built from the files the player has imported.
 */
val placeholderGames = listOf(
    Game("freedoom1", "Freedoom: Phase 1", "freedoom1.wad", Availability.Bundled),
    Game("freedoom2", "Freedoom: Phase 2", "freedoom2.wad", Availability.Bundled),
    Game("doom", "Doom / Ultimate Doom", "doom.wad", Availability.ImportToUnlock),
    Game("doom2", "Doom II", "doom2.wad", Availability.ImportToUnlock),
    Game("tnt", "Final Doom: TNT Evilution", "tnt.wad", Availability.ImportToUnlock),
    Game("plutonia", "Final Doom: The Plutonia Experiment", "plutonia.wad", Availability.ImportToUnlock),
    Game("heretic", "Heretic", "heretic.wad", Availability.ImportToUnlock),
    Game("hexen", "Hexen", "hexen.wad", Availability.ImportToUnlock),
)
