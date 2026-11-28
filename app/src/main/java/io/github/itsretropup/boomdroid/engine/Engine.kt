package io.github.itsretropup.boomdroid.engine

/**
 * The game engines BoomDroid can run. Each profile picks one when you create it.
 *
 * An enum is a fixed list of values: the compiler knows every engine there is, so a `when`
 * over them must handle each one, and adding UZDoom later will point out every place that
 * needs to learn about it.
 */
enum class Engine(
    val displayName: String,
    /** Its folder name inside configs/ and saves/. */
    val folder: String,
    /** The one-line pitch on the profile form's engine step. */
    val pitch: String,
    val loads: String,
    val bestFor: String,
) {
    /** Plays exactly like the 1990s DOS games. Loads WADs and .deh patches. */
    CHOCOLATE_DOOM(
        "Chocolate Doom", "chocolate-doom",
        pitch = "Plays exactly like the 1993 original: same pixels, same physics, same bugs.",
        loads = "Loads: classic WAD maps and DeHackEd patches",
        bestFor = "Best for: vanilla map packs, speedruns, nostalgia",
    ),

    /** Modern renderer, mouse-look, jumping, PK3 mods. */
    UZDOOM(
        "UZDoom", "uzdoom",
        pitch = "Modern renderer with free look, smooth motion and high resolution.",
        loads = "Loads: WAD, PK3, PK7, ZIP and DeHackEd",
        bestFor = "Best for: gameplay mods, new weapons, total conversions",
    ),
}
