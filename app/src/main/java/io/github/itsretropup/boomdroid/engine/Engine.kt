package io.github.itsretropup.boomdroid.engine

/**
 * The game engines BoomDroid can run. Each profile picks one when you create it.
 *
 * An enum is a fixed list of values: the compiler knows every engine there is, so a `when`
 * over them must handle each one, and adding UZDoom later will point out every place that
 * needs to learn about it.
 */
enum class Engine(val displayName: String) {
    /** Plays exactly like the 1990s DOS games. Loads WADs and .deh patches. */
    CHOCOLATE_DOOM("Chocolate Doom"),

    /** Modern renderer, mouse-look, PK3 mods. Second half of milestone 2. */
    UZDOOM("UZDoom"),
}
