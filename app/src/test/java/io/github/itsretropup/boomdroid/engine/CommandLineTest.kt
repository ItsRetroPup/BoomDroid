package io.github.itsretropup.boomdroid.engine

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
            CommandLine.raze("/sdcard/BoomDroid/iwads/Blood/BLOOD.RFF", "/c/raze.ini", "/s", "/c/pad.cfg"),
        )
        assertEquals(
            listOf("-iwad", "Rides/REDNECK.GRP", "-config", "/c", "-savedir", "/s"),
            CommandLine.raze("/x/Rides/REDNECK.GRP", "/c", "/s", null),
        )
    }
}
