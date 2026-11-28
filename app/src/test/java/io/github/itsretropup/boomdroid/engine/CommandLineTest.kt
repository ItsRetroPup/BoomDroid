package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandLineTest {
    @Test
    fun chocolateDoomGetsGameSettingsAndSaves() {
        val args = CommandLine.chocolateDoom("/d/iwads/freedoom1.wad", "/d/default.cfg", "/d/choco.cfg", "/d/saves")
        assertEquals(
            listOf("-iwad", "/d/iwads/freedoom1.wad", "-config", "/d/default.cfg", "-extraconfig", "/d/choco.cfg", "-savedir", "/d/saves"),
            args,
        )
    }
}
