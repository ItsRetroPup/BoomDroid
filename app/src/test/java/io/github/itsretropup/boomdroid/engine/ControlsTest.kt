package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun everyEngineListsTheMenuCombo() {
        for (engine in Engine.entries) {
            assertEquals("This menu", Controls.help(engine).last().second)
        }
    }
}
