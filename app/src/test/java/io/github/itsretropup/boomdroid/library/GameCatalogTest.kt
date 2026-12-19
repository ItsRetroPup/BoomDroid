package io.github.itsretropup.boomdroid.library

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCatalogTest {

    private fun row(rows: List<CatalogRow>, id: String) = rows.firstOrNull { it.entry.id == id }

    @Test
    fun everyKnownGameHasARowAndSharewareRowsFollowTheirGame() {
        val ids = GameCatalog.entries.map { it.id }
        for (game in KnownGame.entries) assertTrue(game.name, game.name in ids)
        assertEquals(ids.indexOf("DOOM") + 1, ids.indexOf("DOOM-shareware"))
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun withNothingFoundEverythingIsMissingAndAddOnsNeedTheirGame() {
        val rows = GameCatalog.rows(emptyList())
        assertEquals(GameStatus.MISSING, row(rows, "DOOM2")!!.status)
        assertEquals(GameStatus.NEEDS_BASE, row(rows, "DUKE_CARIBBEAN")!!.status)
        assertTrue(GameCatalog.rows(emptyList(), onlyMine = true).isEmpty())
    }

    @Test
    fun sharewareDoomIsReadyOnItsOwnRowOnly() {
        val rows = GameCatalog.rows(listOf(FoundGame(KnownGame.DOOM, File("doom1.wad"), shareware = true)))
        assertEquals(GameStatus.READY, row(rows, "DOOM-shareware")!!.status)
        assertEquals(GameStatus.MISSING, row(rows, "DOOM")!!.status)
    }

    @Test
    fun theSharewareRowHidesOnceYouHaveTheFullGame() {
        val rows = GameCatalog.rows(
            listOf(
                FoundGame(KnownGame.DOOM, File("doom.wad")),
                FoundGame(KnownGame.WOLF3D, File("VSWAP.WL6")),
            ),
        )
        assertEquals(GameStatus.READY, row(rows, "DOOM")!!.status)
        assertEquals(null, row(rows, "DOOM-shareware"))
        assertEquals(null, row(rows, "WOLF3D_SHAREWARE"))
        // Quake isn't there, so its shareware still shows.
        assertEquals(GameStatus.MISSING, row(rows, "QUAKE_SHAREWARE")!!.status)
    }

    @Test
    fun onlyMineKeepsReadyGames() {
        val mine = GameCatalog.rows(listOf(FoundGame(KnownGame.DOOM2, File("doom2.wad"))), onlyMine = true)
        assertEquals(listOf("DOOM2"), mine.map { it.entry.id })
    }

    @Test
    fun foldersForEverythingButDoom() {
        assertFalse(GameCatalog.importsAsFolder(KnownGame.DOOM2))
        assertTrue(GameCatalog.importsAsFolder(KnownGame.BLOOD))
        assertTrue(GameCatalog.importsAsFolder(KnownGame.QUAKE))
    }

    @Test
    fun doomSharewareIsToldApartByItsMissingSecondEpisode() {
        assertTrue(WadInspector.isDoomShareware(setOf("E1M1", "E1M2")))
        assertFalse(WadInspector.isDoomShareware(setOf("E1M1", "E2M1")))
    }

    @Test
    fun removeTakesTheWadOrTheWholeGameFolder() {
        val iwads = java.nio.file.Files.createTempDirectory("iwads").toFile()
        val wad = File(iwads, "doom2.wad").apply { writeText("x") }
        val duke = File(iwads, "Duke3d/DUKE3D.GRP").apply { parentFile.mkdirs(); writeText("x") }
        val vacation = File(iwads, "Duke3d/VACATION.GRP").apply { writeText("x") }
        assertEquals(wad.canonicalFile, GameCatalog.removalTarget(iwads, wad))
        val target = GameCatalog.removalTarget(iwads, duke)!!
        assertEquals(File(iwads, "Duke3d").canonicalFile, target)
        val found = listOf(FoundGame(KnownGame.DUKE3D, duke), FoundGame(KnownGame.DUKE_CARIBBEAN, vacation), FoundGame(KnownGame.DOOM2, wad))
        assertEquals(listOf(KnownGame.DUKE_CARIBBEAN), GameCatalog.alsoRemoved(target, KnownGame.DUKE3D, found))
        assertEquals(null, GameCatalog.removalTarget(iwads, File("/somewhere/else.wad")))
        iwads.deleteRecursively()
    }
}
