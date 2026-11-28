package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ModsTest {

    @Test
    fun mapNamesTellWhichGamesAModSuits() {
        assertEquals(setOf(KnownGame.DOOM2, KnownGame.TNT, KnownGame.PLUTONIA, KnownGame.FREEDOOM2), Mods.gamesFor(setOf("MAP01", "MAP02")))
        assertEquals(setOf(KnownGame.DOOM, KnownGame.FREEDOOM1), Mods.gamesFor(setOf("E1M1")))
        assertNull(Mods.gamesFor(setOf("DSPISTOL", "D_RUNNIN")))   // no maps: suits every game
        assertNull(Mods.gamesFor(setOf("E1M1", "MAP01")))          // both kinds: suits every game
    }

    @Test
    fun suggestedNamesDropVersionsAndSplitWords() {
        assertEquals("Brutal", Mods.suggestName("brutalv21.pk3"))
        assertEquals("Doom Metal Vol 5", Mods.suggestName("DoomMetalVol5.wad"))
        assertEquals("Ancient Aliens", Mods.suggestName("ancient_aliens.wad"))
        assertEquals("Eviternity", Mods.suggestName("Eviternity.wad"))
    }

    @Test
    fun pk3sNeedUzdoomAndAreMatchedByTheirMapsFolder() {
        val dir = Files.createTempDirectory("mods").toFile()
        val pk3 = File(dir, "maps.pk3")
        ZipOutputStream(pk3.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("maps/MAP01.wad")); zip.write(1); zip.closeEntry()
            zip.putNextEntry(ZipEntry("decorate.txt")); zip.write(1); zip.closeEntry()
        }
        val mod = Mods.inspect(pk3, "maps.pk3")
        assertNotNull(mod.problemWith(Engine.CHOCOLATE_DOOM))
        assertNull(mod.problemWith(Engine.UZDOOM))
        assertEquals(false, mod.suits(KnownGame.DOOM))
        assertEquals(true, mod.suits(KnownGame.DOOM2))
    }

    @Test
    fun patchesLoadInBothEngines() {
        val deh = File(Files.createTempDirectory("mods").toFile(), "fix.deh").apply { writeText("Patch File for DeHackEd v3.0") }
        val mod = Mods.inspect(deh, "fix.deh")
        assertNull(mod.problemWith(Engine.CHOCOLATE_DOOM))
        assertEquals(true, mod.isPatch)
    }
}
