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
    fun modsAreFoundInTheSharedFolderAndInGameFolders() {
        val root = tempDir()
        File(root, "mods/doom2").mkdirs(); File(root, "mods/doom2/eviternity.wad").writeText("x")
        File(root, "mods/doom").mkdirs(); File(root, "mods/doom/sigil.wad").writeText("x")
        File(root, "mods/brutal.pk3").writeText("x")          // shared: straight in mods/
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
        assertNotNull(mods[0].problemWith(Engine.CRISPY_DOOM))
        assertEquals("Folder", mods[0].type)
    }

    @Test
    fun aFamilySharesItsModsAndTheGamesOwnFolderComesFirst() {
        val root = tempDir()
        for (path in listOf("doom/sigil.wad", "doom2/eviternity.wad", "brutal.wad", "blood/fresh.zip", "fix.deh", "weapons.grp")) {
            File(root, "mods/$path").apply { parentFile!!.mkdirs() }.writeText("x")
        }
        val mods = Mods.scan(root)
        fun names(game: KnownGame) = Mods.forGame(mods, game).map { it.name }
        assertEquals(listOf("eviternity.wad", "brutal.wad", "sigil.wad", "fix.deh"), names(KnownGame.DOOM2))
        assertEquals("sigil.wad", names(KnownGame.DOOM).first())
        assertEquals(listOf("fresh.zip", "weapons.grp"), names(KnownGame.BLOOD))
        assertEquals(listOf("fresh.zip", "weapons.grp"), names(KnownGame.DUKE3D))
        assertEquals(listOf("brutal.wad"), names(KnownGame.WOLF3D))   // no DeHackEd patches there
    }

    @Test
    fun userMapsStayWithTheirOwnGame() {
        val root = tempDir()
        File(root, "mods/duke3d").mkdirs(); File(root, "mods/duke3d/roof.map").writeText("x")
        val mods = Mods.scan(root)
        assertEquals(1, Mods.forGame(mods, KnownGame.DUKE3D).size)
        assertEquals(0, Mods.forGame(mods, KnownGame.BLOOD).size)
    }

    @Test
    fun packsAreSortedByWhatIsInside() {
        val dir = tempDir()
        val build = setOf(GameFamily.BUILD)
        val doom = setOf(GameFamily.DOOM, GameFamily.WOLF)
        val any = GameFamily.entries.toSet()
        assertEquals(build, Mods.familiesOf(zip(File(dir, "a.zip"), "GAME.CON", "TILES014.ART")))
        assertEquals(doom, Mods.familiesOf(zip(File(dir, "b.pk3"), "zscript.txt", "sprites/gun.png")))
        assertEquals(doom, Mods.familiesOf(zip(File(dir, "c.pk3"), "maps/MAP01.wad")))
        assertEquals(any, Mods.familiesOf(zip(File(dir, "d.pk3"), "sounds/a.ogg")))                  // no clue
        assertEquals(any, Mods.familiesOf(zip(File(dir, "e.pk3"), "zscript.txt", "duke3d.def")))     // both
        assertEquals(any, Mods.familiesOf(File(dir, "f.pk7").apply { writeText("x") }))              // can't look
    }

    @Test
    fun importsAreSharedAndTheSameModIsNotCopiedTwice() {
        val root = tempDir()
        fun picked(text: String) = File(tempDir(), "import.partial").apply { writeText(text) }
        val first = Importer.placeMod(picked("mod"), "brutal.wad", root, KnownGame.DOOM2)
        assertEquals(File(root, "mods/brutal.wad"), first.copiedTo)
        assertNull(first.message)
        // The same mod again, for another game: the first copy is used.
        val again = Importer.placeMod(picked("mod"), "brutal.wad", root, KnownGame.DOOM)
        assertEquals(first.copiedTo, again.copiedTo)
        assertNotNull(again.message)
        // A different mod with the same name is kept beside it.
        assertEquals("brutal (2).wad", Importer.placeMod(picked("other"), "brutal.wad", root, KnownGame.DOOM).copiedTo!!.name)
        assertEquals(2, File(root, "mods").listFiles()!!.size)
    }

    @Test
    fun anImportAlwaysShowsUpForTheGameItWasPickedFor() {
        val root = tempDir()
        val map = File(tempDir(), "import.partial").apply { writeText("x") }
        assertEquals(File(root, "mods/duke3d/roof.map"), Importer.placeMod(map, "roof.map", root, KnownGame.DUKE3D).copiedTo)
        // Looks like a Doom mod, but was picked for Duke: it goes in Duke's folder.
        val odd = zip(File(tempDir(), "import.partial"), "zscript.txt")
        assertEquals(File(root, "mods/duke3d/odd.pk3"), Importer.placeMod(odd, "odd.pk3", root, KnownGame.DUKE3D).copiedTo)
        assertEquals(2, Mods.forGame(Mods.scan(root), KnownGame.DUKE3D).size)
    }

    @Test
    fun theWrappedZipCheckIsNotForRaze() {
        val wrapper = zip(File(tempDir(), "pack.zip"), "pack.pk3")
        val mod = Mods.inspect(wrapper, "pack.zip", null)
        assertNotNull(mod.problemWith(Engine.UZDOOM))
        assertNull(mod.problemWith(Engine.RAZE))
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
