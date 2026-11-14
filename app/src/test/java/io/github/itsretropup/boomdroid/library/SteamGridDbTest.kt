package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Reading SteamGridDB's answers (see SteamGridDb), with sample answers instead of the internet. */
class SteamGridDbTest {

    @Test fun searchResults() {
        val games = SteamGridDb.parseGames(
            """{"success":true,"data":[
                {"id":5248,"name":"DOOM II","types":["steam"],"verified":true,"release_date":780969600},
                {"id":91,"name":"Brutal Doom","types":[],"verified":false}
            ]}""",
        )
        assertEquals(2, games.size)
        assertEquals(SteamGridDb.Game(5248, "DOOM II", 1994, true), games[0])
        assertNull(games[1].year)     // no release date given
    }

    @Test fun pictures() {
        val pictures = SteamGridDb.parsePictures(
            """{"success":true,"data":[{"id":7,"score":3,"style":"alternate",
                "url":"https://cdn.example/full.png","thumb":"https://cdn.example/thumb.png",
                "width":920,"height":430,"author":{"name":"Ranger"}}]}""",
        )
        assertEquals(
            SteamGridDb.Picture(7, "https://cdn.example/full.png", "https://cdn.example/thumb.png", 920, 430, "Ranger"),
            pictures.single(),
        )
    }

    @Test fun noPictures() = assertTrue(SteamGridDb.parsePictures("""{"success":true,"data":[]}""").isEmpty())

    @Test fun errorMessageIsPassedOn() {
        val error = runCatching { SteamGridDb.parseGames("""{"success":false,"errors":["Game not found"]}""") }
            .exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals("SteamGridDB: Game not found", error!!.message)
    }
}
