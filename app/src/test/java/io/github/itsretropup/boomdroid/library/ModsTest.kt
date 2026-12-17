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

    private fun tempDir(): File = Files.createTempDirectory("boomdroid").toFile()

    @Test
    fun eachGameSeesOnlyItsOwnFolderAndLooseModsAreKeptApart() {
        val root = tempDir()
        File(root, "mods/doom2").mkdirs(); File(root, "mods/doom2/eviternity.wad").writeText("x")
        File(root, "mods/doom").mkdirs(); File(root, "mods/doom/sigil.wad").writeText("x")
        File(root, "mods/brutal.pk3").writeText("x")          // loose: straight in mods/
        File(root, "mods/doom2/readme.txt").writeText("x")    // not a mod file

        val mods = Mods.scan(root).associateBy { it.path }
        assertEquals(setOf("doom2/eviternity.wad", "doom/sigil.wad", "brutal.pk3"), mods.keys)
        assertEquals(KnownGame.DOOM2, mods.getValue("doom2/eviternity.wad").game)
        assertEquals(KnownGame.DOOM, mods.getValue("doom/sigil.wad").game)
        assertNull(mods.getValue("brutal.pk3").game)
    }

    @Test
    fun anUnzippedModFolderIsOneModNotOnePerFile() {
        val root = tempDir()
        val kyiv = File(root, "mods/doom/KYIV.8").apply { mkdirs() }
        File(kyiv, "zscript.zs").writeText("x")
        File(kyiv, "maps").mkdirs(); File(kyiv, "maps/E6M1.wad").writeText("x"); File(kyiv, "maps/E6M2.wad").writeText("x")

        val mods = Mods.scan(root)
        assertEquals(listOf("doom/KYIV.8"), mods.map { it.path })
        assertNotNull(mods[0].problemWith(Engine.CHOCOLATE_DOOM))   // folders are UZDoom only
        assertEquals("Folder", mods[0].type)
    }

    @Test
    fun movingALooseModPutsItInTheGamesFolder() {
        val root = tempDir()
        File(root, "mods").mkdirs(); File(root, "mods/brutal.pk3").writeText("x")
        val loose = Mods.scan(root).single()
        assertEquals("doom2/brutal.pk3", Mods.moveInto(root, loose, KnownGame.DOOM2))
        assertEquals(KnownGame.DOOM2, Mods.scan(root).single().game)
    }

    @Test
    fun suggestedNamesDropVersionsAndSplitWords() {
        assertEquals("Brutal", Mods.suggestName("brutalv21.pk3"))
        assertEquals("Doom Metal Vol 5", Mods.suggestName("DoomMetalVol5.wad"))
        assertEquals("Ancient Aliens", Mods.suggestName("ancient_aliens.wad"))
        assertEquals("Eviternity", Mods.suggestName("Eviternity.wad"))
    }

    @Test
    fun pk3sNeedUzdoomAndPatchesLoadInBoth() {
        val dir = tempDir()
        val pk3 = File(dir, "weapons.pk3")
        ZipOutputStream(pk3.outputStream()).use { zip -> zip.putNextEntry(ZipEntry("decorate.txt")); zip.write(1); zip.closeEntry() }
        val mod = Mods.inspect(pk3, "weapons.pk3", null)
        assertNotNull(mod.problemWith(Engine.CHOCOLATE_DOOM))
        assertNull(mod.problemWith(Engine.UZDOOM))

        val deh = File(dir, "fix.deh").apply { writeText("Patch File for DeHackEd v3.0") }
        val patch = Mods.inspect(deh, "fix.deh", null)
        assertNull(patch.problemWith(Engine.CHOCOLATE_DOOM))
        assertEquals(true, patch.isPatch)
    }

    private fun zip(file: File, vararg entries: String) = file.apply {
        ZipOutputStream(outputStream()).use { zip -> entries.forEach { zip.putNextEntry(ZipEntry(it)); zip.write(it.toByteArray()); zip.closeEntry() } }
    }

    @Test
    fun aZipThatOnlyWrapsAPk3IsFlaggedForEveryEngine() {
        // Brutal Doom's download: brutal22test6.zip with brutal22test6.pk3 (and maybe a readme) inside.
        val dir = tempDir()
        val wrapper = zip(File(dir, "brutal22test6.zip"), "brutal22test6.pk3", "readme.txt")
        val mod = Mods.inspect(wrapper, "doom2/brutal22test6.zip", KnownGame.DOOM2)
        assertEquals(listOf("brutal22test6.pk3"), mod.wrapped)
        assertNotNull(mod.problemWith(Engine.UZDOOM))
        assertNotNull(mod.problemWith(Engine.CHOCOLATE_DOOM))
    }

    @Test
    fun aRealZipModIsLeftAlone() {
        val dir = tempDir()
        // Its own content (UZDoom reads this), even with a .pk3 beside it: not a wrapper.
        val real = zip(File(dir, "weapons.zip"), "zscript.zs", "sprites/gun.png", "extra.pk3")
        assertEquals(emptyList<String>(), Mods.wrappedMods(real))
        assertNull(Mods.inspect(real, "doom2/weapons.zip", KnownGame.DOOM2).problemWith(Engine.UZDOOM))
        // A .wad inside a ZIP: UZDoom opens that itself.
        assertEquals(emptyList<String>(), Mods.wrappedMods(zip(File(dir, "maps.zip"), "maps.wad", "extra.pk3")))
        // Not a ZIP at all.
        assertEquals(emptyList<String>(), Mods.wrappedMods(File(dir, "broken.zip").apply { writeText("x") }))
    }

    @Test
    fun unwrappingPutsTheInnerModsInTheFolderWithoutOverwriting() {
        val dir = tempDir()
        val wrapper = zip(File(dir, "pack.zip"), "Brutal/brutal22test6.pk3", "extras/hud.pk7", "readme.txt")
        val out = File(dir, "mods/doom2").apply { mkdirs() }
        File(out, "hud.pk7").writeText("already here")
        val made = Mods.unwrap(wrapper, out)
        assertEquals(listOf("brutal22test6.pk3", "hud (2).pk7"), made.map { it.name })
        assertEquals("Brutal/brutal22test6.pk3", made[0].readText())
        assertEquals("already here", File(out, "hud.pk7").readText())
    }
}
