package io.github.itsretropup.boomdroid.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Checks the settings files and command line Crispy Doom starts with (see CrispyDoom.kt). */
class CrispyDoomTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun prepare(root: File) = ChocolateDoom.prepare(
        root, Engine.CRISPY_DOOM, Game(File(root, "iwads/doom2.wad"), File(root, "saves/test"), emptyList()),
        defaultsVersion = 1, ChocolateDoom.DEFAULT_CFG, CrispyDoom.CRISPY_DOOM_CFG,
    )

    /** The settings in a file, as name to value. */
    private fun settings(file: File) =
        file.readLines().filter { it.isNotBlank() }.associate { it.split(Regex("\\s+"), 2).let { (name, value) -> name to value } }

    @Test
    fun itHasItsOwnSettingsFolder() {
        val args = prepare(temp.root)
        val config = File(temp.root, "configs/crispy-doom/crispy-doom.cfg")
        assertEquals(config.absolutePath, args[args.indexOf("-extraconfig") + 1])
        assertTrue(File(temp.root, "saves/test").isDirectory)
        assertFalse(File(temp.root, "configs/chocolate-doom").exists())
        val written = settings(config)
        assertEquals("1", written["crispy_widescreen"])
        assertEquals("3", written["joystick_look_axis"])
        assertEquals("7", written["joyb_jump"])
        assertEquals("0", written["show_endoom"])  // carried over from Chocolate Doom's settings
    }

    @Test
    fun whatYouChangeInTheGameIsKept() {
        prepare(temp.root)
        val config = File(temp.root, "configs/crispy-doom/crispy-doom.cfg")
        config.writeText(ConfigFile.merge(config.readText(), mapOf("crispy_widescreen" to "0")))
        prepare(temp.root)
        assertEquals("0", settings(config)["crispy_widescreen"])
    }

    @Test
    fun chocolateDoomsOwnSettingsStayTheSame() {
        assertEquals("-1", ChocolateDoom.CHOCOLATE_DOOM_CFG["joystick_look_axis"])
        assertFalse("crispy_hires" in ChocolateDoom.CHOCOLATE_DOOM_CFG)
    }
}
