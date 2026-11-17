package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtSearchTest {
    private fun game(id: Long, name: String, verified: Boolean = false) = SteamGridDb.Game(id, name, null, verified)

    // What a search for an add-on often gives: the main game first (and verified).
    private val swResults = listOf(
        game(1, "Shadow Warrior", verified = true),
        game(2, "Shadow Warrior: Wanton Destruction"),
    )

    @Test
    fun anAddOnGetsItsOwnEntryNotTheMainGame() {
        val query = artQueries(KnownGame.SW_WANTON).first()
        assertEquals(2L, pickMatch(swResults, query)?.id)
    }

    @Test
    fun aStrictSearchWithNoNamedResultGivesNothing() {
        val query = ArtQuery("Twin Dragon", strict = true)
        assertNull(pickMatch(swResults, query))
    }

    @Test
    fun anAddOnFallsBackToItsMainGamesSearches() {
        val queries = artQueries(KnownGame.SW_TWIN_DRAGON)
        assertTrue(queries.first().strict)
        assertEquals(ArtQuery("Shadow Warrior", strict = false), queries.last())
    }

    @Test
    fun namesMatchIgnoringPunctuation() {
        val results = listOf(game(5, "Duke Nukem 3D", verified = true), game(7, "WWII G.I."))
        assertEquals(7L, pickMatch(results, ArtQuery("WWII GI", strict = true))?.id)
    }

    @Test
    fun aMainGamesLastSearchTakesTheBestGuess() {
        val last = artQueries(KnownGame.WW2GI).last()
        assertEquals(false, last.strict)
        val results = listOf(game(3, "Something Else"), game(4, "Another", verified = true))
        assertEquals(4L, pickMatch(results, last)?.id)
    }

    @Test
    fun everyAddOnHasAMainGame() {
        for (game in KnownGame.entries.filter { it.addon }) {
            assertTrue("${game.title} has no main game", mainGame(game) != null)
        }
    }
}
