package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the quick-key lists (see the top of QuickKeys.kt). */
class QuickKeysTest {

    private fun noclip(game: KnownGame) =
        QuickKeys.forGame(Engine.CHOCOLATE_DOOM, game).first { it.label == "No clip" }.text

    @Test
    fun doomTwoGetsIdclipAndDoomGetsIdspispopd() {
        assertEquals("idclip", noclip(KnownGame.DOOM2))
        assertEquals("idclip", noclip(KnownGame.TNT))
        assertEquals("idclip", noclip(KnownGame.PLUTONIA))
        assertEquals("idspispopd", noclip(KnownGame.DOOM))
    }

    @Test
    fun uzdoomListIsInThePlansOrder() {
        assertEquals(
            listOf("god", "buddha", "noclip", "fly", "notarget", "give all", "kill monsters", "freeze", "resurrect", "map", "summon"),
            QuickKeys.forGame(Engine.UZDOOM, KnownGame.DOOM2).map { it.label },
        )
    }

    @Test
    fun consoleCommandsPressEnterButValueOnesWaitAfterASpace() {
        val keys = QuickKeys.forGame(Engine.UZDOOM, KnownGame.DOOM2)
        val god = keys.first { it.label == "god" }
        assertTrue(god.enter)
        assertFalse(god.needsValue)
        val map = keys.first { it.label == "map" }
        assertEquals("map ", map.text)
        assertTrue(map.needsValue)
        assertFalse(map.enter)
    }

    @Test
    fun razeHasItsShortList() {
        assertEquals(listOf("god", "noclip", "give all", "map"), QuickKeys.forGame(Engine.RAZE, KnownGame.DUKE3D).map { it.label })
    }

    @Test
    fun cheatsAreTypedLowercaseWithNoEnterAndNoSpace() {
        val keys = QuickKeys.forGame(Engine.CHOCOLATE_DOOM, KnownGame.DOOM)
        assertTrue(keys.none { it.enter })
        val idclev = keys.first { it.label == "IDCLEV" }
        assertEquals("idclev", idclev.text)
        assertTrue(idclev.needsValue)
        assertEquals(listOf("IDCLEV", "IDMUS", "IDBEHOLD"), keys.filter { it.needsValue }.map { it.label })
    }
}
