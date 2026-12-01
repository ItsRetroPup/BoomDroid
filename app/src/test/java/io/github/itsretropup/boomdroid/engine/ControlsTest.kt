package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Test

class ControlsTest {
    @Test
    fun onlyUzdoomJumps() {
        assertTrue(Controls.help(Engine.UZDOOM).any { it.second == "Jump" })
        assertFalse(Controls.help(Engine.CHOCOLATE_DOOM).any { it.second == "Jump" })
        assertEquals("Jump", Controls.touchLabels(Engine.UZDOOM)["X"])
        assertEquals(null, Controls.touchLabels(Engine.CHOCOLATE_DOOM)["X"])
    }

    @Test
    fun everyEngineListsTheMenuButton() {
        // Select alone opens BoomDroid's menu (it used to be Select + Start).
        for (engine in Engine.entries) {
            assertEquals("Select" to "This menu", Controls.help(engine).last())
        }
        assertEquals("Select" to "This menu", Controls.help(Engine.RAZE, KnownGame.DUKE3D).last())
    }

    @Test
    fun theLeftTriggerIsEachBuildGamesSecondAttack() {
        assertEquals("Quick kick", Controls.secondAttack(KnownGame.DUKE3D))
        assertEquals("Quick kick", Controls.secondAttack(KnownGame.REDNECK))
        assertEquals("Alt fire", Controls.secondAttack(KnownGame.BLOOD))
        assertEquals("Alt fire", Controls.secondAttack(KnownGame.SHADOW_WARRIOR))
    }

    @Test
    fun buildGamesShareOneLayoutWithNoRunButton() {
        val help = Controls.help(Engine.RAZE, KnownGame.BLOOD)
        assertTrue(help.contains("LT" to "Alt fire"))
        assertTrue(help.contains("D-pad left / right" to "Inventory"))
        assertFalse(help.any { it.second == "Run" })
        assertEquals("This menu", help.last().second)
        assertEquals("Alt fire", Controls.touchLabels(Engine.RAZE, KnownGame.BLOOD)["LT"])
        assertEquals("Jump", Controls.touchLabels(Engine.RAZE, KnownGame.DUKE3D)["X"])
    }
}
