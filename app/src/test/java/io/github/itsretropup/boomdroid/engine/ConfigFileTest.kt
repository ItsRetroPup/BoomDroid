package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfigFileTest {
    @Test
    fun newFileGetsOurSettings() {
        assertEquals("a 1\nb 2\n", ConfigFile.merge("", linkedMapOf("a" to "1", "b" to "2")))
    }

    @Test
    fun keepsOtherLinesAndReplacesOurs() {
        val old = "sfx_volume 8\nuse_joystick 0\nscreenblocks 9\n"
        assertEquals(
            "sfx_volume 8\nscreenblocks 9\nuse_joystick 1\n",
            ConfigFile.merge(old, mapOf("use_joystick" to "1")),
        )
    }
}
