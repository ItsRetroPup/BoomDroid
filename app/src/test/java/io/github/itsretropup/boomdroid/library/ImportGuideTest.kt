package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportGuideTest {
    @Test
    fun everyGameYouCanAddHasAnEntry() {
        for (game in KnownGame.entries.filter { !it.bundled }) {
            assertNotNull("${game.title} has no entry in the guide", ImportGuide.entryFor(game))
        }
    }

    @Test
    fun freedoomIsBuiltInSoNotInTheGuide() {
        assertNull(ImportGuide.entryFor(KnownGame.FREEDOOM1))
        assertNull(ImportGuide.entryFor(KnownGame.FREEDOOM2))
    }

    @Test
    fun eachGameIsListedOnce() {
        val games = ImportGuide.entries.map { it.game }
        assertEquals(games.size, games.toSet().size)
    }

    @Test
    fun theGuideNamesEachGamesMainFile() {
        for (entry in ImportGuide.entries) {
            val main = entry.game.defaultFileName
            assertTrue(
                "${entry.game.title}'s entry doesn't mention $main",
                entry.files.contains(main, ignoreCase = true),
            )
        }
    }
}
