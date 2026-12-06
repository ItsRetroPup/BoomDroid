package io.github.itsretropup.boomdroid.library

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtTest {

    private fun root(): File = Files.createTempDirectory("boomdroid").toFile().also { File(it, "art").mkdirs() }

    @Test
    fun yourOwnImageBeatsAFetchedOneWhichBeatsTheBundledOne() {
        val root = root()
        assertEquals(ArtSource.Bundled("freedoom1.webp"), Art.find(root, KnownGame.FREEDOOM1))
        assertNull(Art.find(root, KnownGame.DOOM2))

        val fetched = Art.fetchedFile(root, KnownGame.FREEDOOM1).apply { parentFile!!.mkdirs(); writeText("x") }
        assertEquals(fetched, (Art.find(root, KnownGame.FREEDOOM1) as ArtSource.OnDisk).file)

        val yours = File(root, "art/freedoom1.png").apply { writeText("y") }
        assertEquals(yours, (Art.find(root, KnownGame.FREEDOOM1) as ArtSource.OnDisk).file)
    }

    @Test
    fun onlyGamesWithoutAnyArtWantADownload() {
        val root = root()
        assertTrue(Art.wantsDownload(root, KnownGame.DOOM2))
        assertFalse(Art.wantsDownload(root, KnownGame.FREEDOOM2))   // bundled
        File(root, "art/doom2.jpg").writeText("x")
        assertFalse(Art.wantsDownload(root, KnownGame.DOOM2))       // your own image
    }

    @Test
    fun decodingPicksTheBiggestPowerOfTwoThatKeepsTheWidth() {
        assertEquals(1, Art.sampleSize(600, 400))   // halving would give 300: too small
        assertEquals(2, Art.sampleSize(1200, 400))
        assertEquals(4, Art.sampleSize(1600, 400))
        assertEquals(1, Art.sampleSize(100, 400))   // already smaller: leave it
    }

    @Test
    fun steamGridDbAnswersAreReadForTheIdAndTheFirstCover() {
        val search = """{"success":true,"data":[{"id":4321,"name":"DOOM II","types":["steam"]},{"id":9,"name":"Other"}]}"""
        assertEquals(4321, SteamGridDb.firstGameId(search))
        assertNull(SteamGridDb.firstGameId("""{"success":true,"data":[]}"""))
        assertNull(SteamGridDb.firstGameId("not json"))

        val grids = """{"success":true,"data":[{"id":1,"url":"https://cdn.example/grid/a.png","width":600,"height":900,"score":3}]}"""
        assertEquals("https://cdn.example/grid/a.png", SteamGridDb.firstGridUrl(grids))
        assertNull(SteamGridDb.firstGridUrl("""{"success":true,"data":[]}"""))
    }

    @Test
    fun pickerAnswersListEveryGameAndCover() {
        val games = SteamGridDb.parseGames("""{"data":[{"id":1,"name":"DOOM II"},{"id":2},{"name":"no id"}]}""")
        assertEquals(listOf(SteamGridDb.GameHit(1, "DOOM II"), SteamGridDb.GameHit(2, "Game 2")), games)
        assertTrue(SteamGridDb.parseGames("not json").isEmpty())

        val covers = SteamGridDb.parseCovers("""{"data":[{"url":"https://x/a.png","thumb":"https://x/a-t.jpg"},{"url":"https://x/b.png"},{"id":3}]}""")
        assertEquals(
            listOf(SteamGridDb.CoverChoice("https://x/a.png", "https://x/a-t.jpg"), SteamGridDb.CoverChoice("https://x/b.png", "https://x/b.png")),
            covers,
        )
        assertTrue(SteamGridDb.parseCovers("").isEmpty())
    }

    @Test
    fun exactNameKeepsOnlyThatGame() {
        val hits = listOf(SteamGridDb.GameHit(1, "Quake"), SteamGridDb.GameHit(2, "Quake II"), SteamGridDb.GameHit(3, "Quake 4"))
        assertEquals(listOf(SteamGridDb.GameHit(1, "Quake")), SteamGridDb.exactFirst(hits, "quake"))
        assertEquals(hits, SteamGridDb.exactFirst(hits, "qua"))
    }
}
