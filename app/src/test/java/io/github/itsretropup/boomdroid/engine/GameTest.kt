package io.github.itsretropup.boomdroid.engine

import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals

class GameTest {
    private fun folder(vararg names: String): File =
        kotlin.io.path.createTempDirectory("iwads").toFile().also { dir -> names.forEach { File(dir, it).writeText("x") } }

    @Test
    fun strifeLoadsItsVoicesFileWhateverTheCase() {
        val dir = folder("strife1.wad", "VOICES.WAD")
        assertEquals(listOf(File(dir, "VOICES.WAD").absolutePath), Game.companionFiles(File(dir, "strife1.wad")))
    }

    @Test
    fun otherGamesAndMissingVoicesAddNothing() {
        val dir = folder("strife1.wad", "doom2.wad", "voices.wad")
        assertEquals(emptyList<String>(), Game.companionFiles(File(dir, "doom2.wad")))
        assertEquals(emptyList<String>(), Game.companionFiles(File(folder("strife1.wad"), "strife1.wad")))
    }
}
