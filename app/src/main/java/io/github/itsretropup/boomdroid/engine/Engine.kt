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

    /** Chocolate Doom with modern comforts: widescreen, sharper picture, smooth motion, no 1993 limits. */
    CRISPY_DOOM(
        "Crispy Doom", "crispy-doom",
        pitch = "The 1993 game in widescreen, with a sharper picture and smooth motion.",
        loads = "Loads: classic WAD maps and DeHackEd patches",
        bestFor = "Best for: the original feel on a modern screen, big classic maps",
    ),

    /** Modern renderer, mouse-look, jumping, PK3 mods. */
    UZDOOM(
        "UZDoom", "uzdoom",
        pitch = "Modern renderer with free look, smooth motion and high resolution.",
        loads = "Loads: WAD, PK3, PK7, ZIP and DeHackEd",
        bestFor = "Best for: gameplay mods, new weapons, total conversions",
    ),

    /** The Build engine games (Duke Nukem 3D, Blood, Shadow Warrior...). Raze plays all of them. */
    RAZE(
        "Raze", "raze",
        pitch = "Plays the Build engine classics with a modern renderer and controller support.",
        loads = "Loads: GRP, ZIP and PK3 packs",
        bestFor = "Best for: Duke Nukem 3D, Blood, Shadow Warrior and friends",
    ),

    /** The Wolfenstein 3D engine games (Wolfenstein 3D, Spear of Destiny, Super 3D Noah's Ark). */
    ECWOLF(
        "ECWolf", "ecwolf",
        pitch = "Plays the 1992 Wolfenstein 3D engine with widescreen, an automap and controller support.",
        loads = "Loads: PK3, ZIP and WAD mods",
        bestFor = "Best for: Wolfenstein 3D, Spear of Destiny, Super 3D Noah's Ark",
    ),

    /** Quake (1996) and its mission packs: QuakeSpasm's gameplay with a Vulkan renderer. */
    VKQUAKE(
        "vkQuake", "vkquake",
        pitch = "Plays Quake exactly like QuakeSpasm, drawn with Vulkan for a smooth frame rate.",
        loads = "Loads: Quake mod folders, one at a time",
        bestFor = "Best for: Quake, its mission packs, Arcane Dimensions and other map packs",
    ),
    ;

    /**
     * Whether the engine has a console you can type commands into. UZDoom and Raze do (the
     * Console button opens it); Chocolate Doom, Crispy Doom and ECWolf don't, like the original games.
     * BoomDroid only asks the C code "is the console open?" when this is true.
     */
    val hasConsole: Boolean get() = this == UZDOOM || this == RAZE || this == VKQUAKE

    /**
     * Whether the engine plays its sound through OpenAL Soft instead of SDL. SDL can't pause
     * that sound when the game goes to the background, so BoomDroid does (boomdroid_audio.cpp),
     * or Android would keep the device awake for it with the lid closed.
     */
    val usesOpenAl: Boolean get() = this == UZDOOM || this == RAZE

    /**
     * Can send its map to the bottom screen's Map tab (milestones S2, S3). Quake has no automap,
     * so it never gets one: its bottom screen keeps the stats and buttons.
     */
    val hasLiveMap: Boolean get() = this != VKQUAKE

    /** Can say which weapons you carry and their pictures' names (the Doom engines). */
    val hasWeaponPictures: Boolean get() = this == CHOCOLATE_DOOM || this == CRISPY_DOOM || this == UZDOOM
}
