package io.github.itsretropup.boomdroid.library

/**
 * Every base game BoomDroid v1 plays, in the order the Games tab lists them.
 *
 * Files are recognised by what's inside them (see [WadInspector]), not by their names, so a
 * renamed doom2.wad still works. [fileName] is only the usual name, used for messages and
 * for the copies of Freedoom we make.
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
    /** Freedoom is free to share, so it ships inside the APK. */
    val bundled: Boolean = false,
) {
    DOOM("Doom", "Knee-deep in the dead", "doom.wad", "doom"),
    DOOM2("Doom II", "Hell on Earth", "doom2.wad", "doom2"),
    TNT("TNT: Evilution", "Final Doom", "tnt.wad", "tnt"),
    PLUTONIA("Plutonia", "Final Doom", "plutonia.wad", "plutonia"),
    FREEDOOM1("Freedoom 1", "Free · bundled", "freedoom1.wad", "freedoom1", bundled = true),
    FREEDOOM2("Freedoom 2", "Free · bundled", "freedoom2.wad", "freedoom2", bundled = true),
}
