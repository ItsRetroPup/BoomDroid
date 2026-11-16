package io.github.itsretropup.boomdroid.library

/**
 * The "How to add games" guide: for each game, which of your files BoomDroid needs and where
 * they go. The in-app guide screen shows this list; docs/importing-games.md says the same for
 * people reading on GitHub, so keep the two in step.
 *
 * Plain Kotlin (no Android code), so ImportGuideTest can check that every game has an entry.
 *
 * Two ways a game gets in:
 *  - Copy: put the files in your BoomDroid folder's iwads/ folder (over USB, or with a file
 *    manager). BoomDroid looks there every time you come back to it. Works for every game.
 *  - Import: the "Import files" button opens Android's file picker. Works for games that are
 *    one file (all the Doom games, Duke 3D, Shadow Warrior...). Not for Blood, which is a
 *    whole folder of files.
 */
object ImportGuide {

    /** What one game needs: [files] to copy, from [from] (where they are in a GOG or Steam install), to [to]. */
    data class Entry(val game: KnownGame, val files: String, val from: String, val to: String)

    private const val DOOM_TO = "iwads/, or press Import files and pick it."
    private const val BUILD_TO_FOLDER = "Copy the whole game folder into iwads/, for example iwads/%s/."

    /** Every game you can add, in the order of the game list. Freedoom isn't here: it's built in. */
    val entries: List<Entry> = listOf(
        Entry(KnownGame.DOOM, "doom.wad",
            "The Ultimate Doom on Steam or GOG (the original DOS version's file, in its base or main folder).", DOOM_TO),
        Entry(KnownGame.DOOM2, "doom2.wad",
            "Doom II on Steam or GOG (the original DOS version's file).", DOOM_TO),
        Entry(KnownGame.TNT, "tnt.wad",
            "Final Doom on Steam or GOG.", DOOM_TO),
        Entry(KnownGame.PLUTONIA, "plutonia.wad",
            "Final Doom on Steam or GOG.", DOOM_TO),
        Entry(KnownGame.HERETIC, "heretic.wad",
            "Heretic: Shadow of the Serpent Riders on Steam or GOG.", DOOM_TO),
        Entry(KnownGame.HEXEN, "hexen.wad",
            "Hexen: Beyond Heretic on Steam or GOG.", DOOM_TO),

        Entry(KnownGame.DUKE3D, "DUKE3D.GRP (and the rest of the folder for music)",
            "Duke Nukem 3D: Atomic Edition (GOG) or 20th Anniversary World Tour (Steam).",
            BUILD_TO_FOLDER.format("Duke3D")),
        Entry(KnownGame.DUKE_DC, "DUKEDC.GRP",
            "Duke It Out in D.C. (part of some Duke collections).",
            "Next to DUKE3D.GRP in your Duke 3D folder, or in its own folder in iwads/. Needs Duke Nukem 3D too."),
        Entry(KnownGame.DUKE_CARIBBEAN, "VACATION.GRP",
            "Duke Caribbean: Life's a Beach.",
            "Next to DUKE3D.GRP in your Duke 3D folder, or in its own folder in iwads/. Needs Duke Nukem 3D too."),
        Entry(KnownGame.DUKE_NUCLEAR_WINTER, "NWINTER.GRP",
            "Duke: Nuclear Winter.",
            "Next to DUKE3D.GRP in your Duke 3D folder, or in its own folder in iwads/. Needs Duke Nukem 3D too."),

        Entry(KnownGame.BLOOD, "The whole folder: BLOOD.RFF, SOUNDS.RFF, GUI.RFF, the TILES files...",
            "Blood: One Unit Whole Blood or Blood: Fresh Supply (GOG or Steam).",
            BUILD_TO_FOLDER.format("Blood") + " Blood can't be imported as one file."),
        Entry(KnownGame.BLOOD_CRYPTIC, "CRYPTIC.INI and the other Cryptic Passage files",
            "Comes with One Unit Whole Blood and Fresh Supply.",
            "In your Blood folder, next to BLOOD.RFF (it's already there if you copied the whole folder)."),

        Entry(KnownGame.SHADOW_WARRIOR, "SW.GRP (and the rest of the folder for music)",
            "Shadow Warrior Classic (Steam or GOG).",
            BUILD_TO_FOLDER.format("ShadowWarrior")),
        Entry(KnownGame.SW_WANTON, "WD.GRP",
            "Shadow Warrior: Wanton Destruction (comes with some Shadow Warrior releases).",
            "Next to SW.GRP in your Shadow Warrior folder. Needs Shadow Warrior too."),
        Entry(KnownGame.SW_TWIN_DRAGON, "TD.GRP or TWINDRAG.GRP",
            "Shadow Warrior: Twin Dragon (comes with some Shadow Warrior releases).",
            "Next to SW.GRP in your Shadow Warrior folder. Needs Shadow Warrior too."),

        Entry(KnownGame.REDNECK, "REDNECK.GRP (and the rest of the folder)",
            "Redneck Rampage Collection (GOG or Steam).",
            BUILD_TO_FOLDER.format("Redneck")),
        Entry(KnownGame.REDNECK_RIDES_AGAIN, "REDNECK.GRP (and the rest of the folder)",
            "Redneck Rampage Collection (GOG or Steam).",
            BUILD_TO_FOLDER.format("RidesAgain") +
                " Use a different folder from Redneck Rampage: both games' main file is called REDNECK.GRP."),
        Entry(KnownGame.REDNECK_ROUTE66, "GAME66.CON and the other Route 66 files",
            "Redneck Rampage Collection.",
            "In your Redneck Rampage folder, next to REDNECK.GRP."),

        Entry(KnownGame.EXHUMED, "STUFF.DAT (and the rest of the folder)",
            "The original DOS version of PowerSlave (called Exhumed in Europe).",
            BUILD_TO_FOLDER.format("PowerSlave")),

        Entry(KnownGame.NAM, "NAM.GRP (and the rest of the folder)",
            "NAM.",
            BUILD_TO_FOLDER.format("NAM")),
        Entry(KnownGame.NAPALM, "NAPALM.GRP",
            "NAPALM, NAM's add-on.",
            "Next to NAM.GRP in your NAM folder."),
        Entry(KnownGame.WW2GI, "WW2GI.GRP (and the rest of the folder)",
            "World War II GI.",
            BUILD_TO_FOLDER.format("WW2GI")),
        Entry(KnownGame.PLATOON_LEADER, "PLATOONL.DAT",
            "Platoon Leader, WWII GI's add-on.",
            "Next to WW2GI.GRP in your WWII GI folder."),
    )

    fun entryFor(game: KnownGame): Entry? = entries.firstOrNull { it.game == game }
}
