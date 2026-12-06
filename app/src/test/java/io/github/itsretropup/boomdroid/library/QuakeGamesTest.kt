package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Checks how Quake games are found in iwads/ (see QuakeGames and Library.findQuakeGames). */
class QuakeGamesTest {

    @get:Rule val temp = TemporaryFolder()

    /** Makes empty files: only the names matter here. */
    private fun files(folder: File, vararg names: String): File {
        names.forEach { File(folder, it).apply { parentFile!!.mkdirs() }.writeText("") }
        return folder
    }

    @Test fun sharewareIsPak0Alone() {
        val q = files(temp.newFolder("Quake shareware"), "id1/pak0.pak")
        assertEquals(KnownGame.QUAKE_SHAREWARE, QuakeGames.identify(File(q, "id1/pak0.pak")))
    }

    @Test fun fullGameHasPak1Too() {
        val q = files(temp.newFolder("Quake"), "ID1/PAK0.PAK", "ID1/PAK1.PAK")
        assertEquals(KnownGame.QUAKE, QuakeGames.identify(File(q, "ID1/PAK0.PAK")))
    }

    /** Steam and GOG: the 1996 game, both mission packs, and the 2021 edition with its add-ons. */
    @Test fun steamFolderFindsEverything() {
        val iwads = temp.newFolder("iwads")
        files(
            File(iwads, "Quake"),
            "id1/pak0.pak", "id1/pak1.pak", "hipnotic/pak0.pak", "rogue/pak0.pak",
            "rerelease/QuakeEX.kpf", "rerelease/id1/pak0.pak", "rerelease/dopa/pak0.pak", "rerelease/mg1/pak0.pak",
        )
        val found = Library.findQuakeGames(iwads).associate { it.game to it.file }
        assertEquals(
            setOf(
                KnownGame.QUAKE, KnownGame.QUAKE_2021, KnownGame.QUAKE_SCOURGE, KnownGame.QUAKE_DISSOLUTION,
                KnownGame.QUAKE_DOPA, KnownGame.QUAKE_MG1,
            ),
            found.keys,
        )
        // The mission packs nearest the top win: the 1996 ones, beside the 1996 id1/.
        val scourge = found.getValue(KnownGame.QUAKE_SCOURGE)
        assertEquals("Quake", QuakeGames.quakeFolder(scourge)!!.name)
        assertEquals("hipnotic", QuakeGames.gameFolderArg(scourge))
        assertNull(QuakeGames.gameFolderArg(found.getValue(KnownGame.QUAKE)))
    }

    /** A mission pack needs the full game beside it: the shareware won't do. */
    @Test fun missionPackNeedsFullQuake() {
        val q = files(temp.newFolder("Odd"), "id1/pak0.pak", "hipnotic/pak0.pak")
        assertNull(QuakeGames.identify(File(q, "hipnotic/pak0.pak")))
    }

    /** A pak0.pak in a folder that isn't a Quake game folder (a mod) isn't a game. */
    @Test fun modsPakIsNotAGame() {
        val q = files(temp.newFolder("Q"), "id1/pak0.pak", "id1/pak1.pak", "ad/pak0.pak")
        assertNull(QuakeGames.identify(File(q, "ad/pak0.pak")))
    }

    @Test fun markerPaths() {
        assertTrue(QuakeGames.isMarkerPath("Quake/id1/PAK0.PAK"))
        assertTrue(QuakeGames.isMarkerPath("Quake/rerelease/hipnotic/pak0.pak"))
        assertFalse(QuakeGames.isMarkerPath("Quake/ad/pak0.pak"))
        assertFalse(QuakeGames.isMarkerPath("pak0.pak"))
    }

    /** Importing a Steam Quake folder copies the whole Quake folder, add-ons and all. */
    @Test fun importCopiesTheFolderAboveId1() {
        val entries = listOf("id1/pak0.pak", "id1/pak1.pak", "hipnotic/pak0.pak", "rerelease/id1/pak0.pak")
            .map { GameFolders.Entry("Quake/$it", 1) }
        val plans = GameFolders.plan(entries, "common")
        assertEquals(1, plans.size)
        assertEquals("Quake", plans.single().destName)
        assertEquals(4, plans.single().files.size)
    }

    /** Mods are folders beside id1/ with paks, game code or maps; add-ons and empty folders aren't. */
    @Test fun modFoldersAndMaps() {
        val q = files(
            temp.newFolder("QuakeMods"),
            "id1/pak0.pak", "id1/pak1.pak", "hipnotic/pak0.pak", "ad/pak0.pak", "Quoth/progs.dat",
            "copper/maps/start.bsp", "copper/maps/b_shell.bsp", "copper/maps/notes.txt", "screenshots/shot.png",
        )
        assertEquals(listOf("ad", "copper", "Quoth"), QuakeGames.modFolders(q))
        assertEquals(listOf("b_shell", "start"), QuakeGames.maps(File(q, "copper")))
        assertEquals(emptyList<String>(), QuakeGames.maps(File(q, "ad")))
    }

    /** The stamp older BoomDroid versions left beside id1/ still marks LibreQuake, which otherwise looks like full Quake. */
    @Test fun libreQuakeByItsStamp() {
        val q = files(temp.newFolder("LibreQuake"), "id1/pak0.pak", "id1/pak1.pak", QuakeGames.LIBREQUAKE_STAMP)
        assertEquals(KnownGame.LIBREQUAKE, QuakeGames.identify(File(q, "id1/pak0.pak")))
    }

    /** LibreQuake you add yourself (no stamp) is known by the licence note in its id1/docs/. */
    @Test fun libreQuakeByItsDocs() {
        val q = files(temp.newFolder("LQ"), "id1/pak0.pak", "id1/pak1.pak", "id1/docs/README-IMPORTANT-LICENCE-INFO")
        assertEquals(KnownGame.LIBREQUAKE, QuakeGames.identify(File(q, "id1/pak0.pak")))
    }
}
