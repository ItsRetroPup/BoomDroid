package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Test

class CommandLineTest {
    @Test
    fun chocolateDoomGetsGameSettingsAndSaves() {
        val args = CommandLine.chocolateDoom("/d/iwads/freedoom1.wad", "/d/default.cfg", "/d/choco.cfg", "/d/saves")
        assertEquals(
            listOf("-iwad", "/d/iwads/freedoom1.wad", "-config", "/d/default.cfg", "-extraconfig", "/d/choco.cfg", "-savedir", "/d/saves"),
            args,
        )
    }

    @Test
    fun uzdoomRunsControlsOnlyWhenGiven() {
        assertEquals(
            listOf("-iwad", "/i.wad", "-config", "/u.ini", "-savedir", "/s", "-exec", "/c.cfg", "+set", "quicksaverotation", "1"),
            CommandLine.uzdoom("/i.wad", "/u.ini", "/s", "/c.cfg"),
        )
        assertEquals(
            listOf("-iwad", "/i.wad", "-config", "/u.ini", "-savedir", "/s", "+set", "quicksaverotation", "1"),
            CommandLine.uzdoom("/i.wad", "/u.ini", "/s", null),
        )
    }

    @Test
    fun profileContentListsModsPatchesSkillThenExtras() {
        assertEquals(
            listOf("-file", "/m/a.wad", "/m/b.pk3", "-deh", "/m/c.deh", "-skill", "4", "-warp", "7"),
            CommandLine.content(listOf("/m/a.wad", "/m/b.pk3"), listOf("/m/c.deh"), skill = 4, extra = "-warp 7"),
        )
        assertEquals(emptyList<String>(), CommandLine.content(emptyList(), emptyList(), skill = 0, extra = ""))
    }

    @Test
    fun extraArgumentsSplitLikeATerminal() {
        assertEquals(listOf("-warp", "7", "+name", "Doom Guy"), CommandLine.split("  -warp 7  +name \"Doom Guy\" "))
    }

    /** Raze gets the last two parts of the game's path, so the folder tells the Redneck games apart. */
    @Test
    fun razeNamesTheGameByFolderAndFile() {
        assertEquals(
            listOf("-iwad", "Blood/BLOOD.RFF", "-config", "/c/raze.ini", "-savedir", "/s", "-exec", "/c/pad.cfg"),
            CommandLine.raze(KnownGame.BLOOD, "/sdcard/BoomDroid/iwads/Blood/BLOOD.RFF", "/c/raze.ini", "/s", "/c/pad.cfg"),
        )
        assertEquals(
            listOf("-iwad", "Rides/REDNECK.GRP", "-config", "/c", "-savedir", "/s"),
            CommandLine.raze(KnownGame.REDNECK_RIDES_AGAIN, "/x/Rides/REDNECK.GRP", "/c", "/s", null),
        )
    }

    /** The two add-ons that live inside their main game's folder start with their own switch. */
    @Test
    fun razeStartsInFolderAddOnsWithTheirOwnSwitch() {
        assertEquals(
            listOf("-cryptic", "-config", "/c", "-savedir", "/s"),
            CommandLine.raze(KnownGame.BLOOD_CRYPTIC, "/x/Blood/cryptic.zip", "/c", "/s", null),
        )
        assertEquals(
            listOf("-route66", "-config", "/c", "-savedir", "/s"),
            CommandLine.raze(KnownGame.REDNECK_ROUTE66, "/x/Redneck/GAME66.CON", "/c", "/s", null),
        )
    }

    /** The profile's own extra words come last, so they can override anything before them. */
    @Test
    fun razeAddsTheProfilesExtraWordsLast() {
        assertEquals(
            listOf("-iwad", "Duke3d/DUKE3D.GRP", "-config", "/c", "-savedir", "/s", "-nomonsters"),
            CommandLine.raze(KnownGame.DUKE3D, "/x/Duke3d/DUKE3D.GRP", "/c", "/s", null, listOf("-nomonsters")),
        )
    }

    @Test
    fun razeGetsModsInOrderScriptsAndAStartMap() {
        assertEquals(emptyList<String>(), CommandLine.razeContent(emptyList(), null))
        assertEquals(
            listOf("-file", "/m/a.grp", "/m/b.zip", "/m/lvl.map", "-con", "/m/two.con", "-def", "/m/x.def", "-map", "lvl.map"),
            CommandLine.razeContent(listOf("/m/a.grp", "/m/one.con", "/m/b.zip", "/m/two.con", "/m/x.def"), "/m/lvl.map"),
        )
        // The content goes between the controller file and the profile's own extra words.
        assertEquals(
            listOf("-iwad", "Blood/BLOOD.RFF", "-config", "/c", "-savedir", "/s", "-file", "/m/a.grp", "-nomonsters"),
            CommandLine.raze(KnownGame.BLOOD, "/g/Blood/BLOOD.RFF", "/c", "/s", null, listOf("-file", "/m/a.grp"), listOf("-nomonsters")),
        )
    }
}
