package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Checks how Wolfenstein games are found in iwads/ (see WolfGames and Library.findWolfGames). */
class WolfGamesTest {

    @get:Rule val temp = TemporaryFolder()

    /** Makes empty game files: only the names matter here. */
    private fun files(folder: File, vararg names: String): File {
        folder.mkdirs()
        names.forEach { File(folder, it).writeText("") }
        return folder
    }

    @Test fun recognisedByVswapWithItsMapsBeside() {
        val folder = files(temp.newFolder("Wolf3D"), "VSWAP.WL6", "GAMEMAPS.WL6", "MAPHEAD.WL6")
        assertEquals(KnownGame.WOLF3D, WolfGames.identify(File(folder, "VSWAP.WL6")))
    }

    /** A stray VSWAP file without the levels is not a game. */
    @Test fun vswapAloneIsNotAGame() {
        val folder = files(temp.newFolder("Odd"), "VSWAP.WL6")
        assertNull(WolfGames.identify(File(folder, "VSWAP.WL6")))
    }

    @Test fun capitalsDoNotMatter() {
        val folder = files(temp.newFolder("Spear"), "vswap.sod", "gamemaps.sod")
        assertEquals(KnownGame.SPEAR, WolfGames.identify(File(folder, "vswap.sod")))
    }

    /** The shareware next to the full game: both are listed, as separate games. */
    @Test fun findsGamesInSubfolders() {
        val iwads = temp.newFolder("iwads")
        files(File(iwads, "Wolfenstein 3D/base"), "VSWAP.WL6", "GAMEMAPS.WL6")
        files(File(iwads, "Wolfenstein 3D shareware"), "VSWAP.WL1", "GAMEMAPS.WL1")
        assertEquals(
            setOf(KnownGame.WOLF3D, KnownGame.WOLF3D_SHAREWARE),
            Library.findWolfGames(iwads).map { it.game }.toSet(),
        )
    }

    /** Spear's missions need Spear of Destiny's own files in the same folder. */
    @Test fun missionPacksNeedSpearBesideThem() {
        val iwads = temp.newFolder("iwads")
        files(File(iwads, "Spear"), "VSWAP.SOD", "GAMEMAPS.SOD", "VSWAP.SD2", "GAMEMAPS.SD2")
        files(File(iwads, "Lonely"), "VSWAP.SD3", "GAMEMAPS.SD3")
        assertEquals(
            setOf(KnownGame.SPEAR, KnownGame.SPEAR_RETURN),
            Library.findWolfGames(iwads).map { it.game }.toSet(),
        )
    }

    /** Two copies of one game: the one nearest the top wins. */
    @Test fun nearestCopyWins() {
        val iwads = temp.newFolder("iwads")
        files(File(iwads, "a/b"), "VSWAP.WL6", "GAMEMAPS.WL6")
        files(File(iwads, "z"), "VSWAP.WL6", "GAMEMAPS.WL6")
        val found = Library.findWolfGames(iwads).single()
        assertEquals("z", found.file.parentFile!!.name)
    }
}
