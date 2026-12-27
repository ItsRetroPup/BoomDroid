package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one-time tidy deletes files without asking, so what it must NOT do matters as much as what it does. */
class ModTidyTest {

    private val root: File = Files.createTempDirectory("boomdroid").toFile()

    private fun mod(path: String, text: String = "mod") = File(root, "mods/$path").apply { parentFile!!.mkdirs(); writeText(text) }

    private fun profile(game: KnownGame, vararg mods: String) =
        Profile(game = game, name = game.title, engine = Engine.UZDOOM, mods = mods.map { ModRef(it) })

    private fun save(vararg profiles: Profile) = ProfileStore.save(root, ProfileBook(profiles = profiles.toList()))

    private fun files() = File(root, "mods").walkTopDown().filter { it.isFile }.map { it.relativeTo(File(root, "mods")).path }.toSortedSet().toList()

    @Test
    fun copiesBecomeOneSharedModAndEveryProfileFollows() {
        mod("doom/brutal.wad"); mod("doom2/brutal.wad"); mod("tnt/brutal.wad"); mod("doom/sigil.wad")
        save(profile(KnownGame.DOOM, "doom/sigil.wad", "doom/brutal.wad"), profile(KnownGame.DOOM2, "doom2/brutal.wad"))

        assertEquals(ModTidy.Result(copies = 2, bytes = 6), ModTidy.run(root))
        assertEquals(listOf("brutal.wad", "doom/sigil.wad"), files())
        val profiles = ProfileStore.load(root).profiles
        assertEquals(listOf("doom/sigil.wad", "brutal.wad"), profiles[0].mods.map { it.path })   // same load order
        assertEquals(listOf("brutal.wad"), profiles[1].mods.map { it.path })
    }

    @Test
    fun aCopyAlreadyInModsIsTheOneThatStays() {
        mod("brutal.wad"); mod("doom/brutal.wad")
        save(profile(KnownGame.DOOM, "doom/brutal.wad"))
        ModTidy.run(root)
        assertEquals(listOf("brutal.wad"), files())
        assertEquals("brutal.wad", ProfileStore.load(root).profiles[0].mods[0].path)
    }

    @Test
    fun sameNameAndSizeButDifferentContentsBothStay() {
        mod("doom/maps.wad", "aaa"); mod("doom2/maps.wad", "bbb")
        assertEquals(0, ModTidy.run(root)!!.copies)
        assertEquals(listOf("doom/maps.wad", "doom2/maps.wad"), files())
    }

    @Test
    fun aDifferentSharedModWithTheSameNameIsNeverOverwritten() {
        mod("maps.wad", "other!"); mod("doom/maps.wad"); mod("doom2/maps.wad")
        save(profile(KnownGame.DOOM2, "doom2/maps.wad"))
        ModTidy.run(root)
        assertEquals("other!", File(root, "mods/maps.wad").readText())
        assertEquals("maps (2).wad", ProfileStore.load(root).profiles[0].mods[0].path)
    }

    @Test
    fun folderModsAreComparedFileByFile() {
        for (game in listOf("doom", "doom2")) { mod("$game/KYIV.8/zscript.zs"); mod("$game/KYIV.8/maps/E1M1.wad") }
        for (game in listOf("doom", "doom2")) { mod("$game/Other/zscript.zs"); mod("$game/Other/$game.txt") }
        assertEquals(1, ModTidy.run(root)!!.copies)
        assertEquals(6, files().size)
        assertTrue(File(root, "mods/KYIV.8/maps/E1M1.wad").exists())
    }

    @Test
    fun userMapsAreLeftAlone() {
        mod("duke3d/roof.map"); mod("duke-dc/roof.map")
        assertEquals(0, ModTidy.run(root)!!.copies)
        assertEquals(2, files().size)
    }

    @Test
    fun modsOfAProfileThisVersionCannotReadAreLeftAlone() {
        mod("doom/brutal.wad"); mod("doom2/brutal.wad")
        ProfileStore.file(root).apply { parentFile!!.mkdirs() }
            .writeText("""{"version":2,"profiles":[{"id":"x","game":"DOOM_9","name":"New","engine":"UZDOOM","mods":[{"path":"doom/brutal.wad"}]}]}""")
        assertEquals(0, ModTidy.run(root)!!.copies)
        assertEquals(2, files().size)
    }

    @Test
    fun aBrokenProfilesFileStopsTheTidy() {
        mod("doom/brutal.wad"); mod("doom2/brutal.wad")
        ProfileStore.file(root).apply { parentFile!!.mkdirs() }.writeText("{ cut sho")
        assertNull(ModTidy.run(root))
        assertEquals(2, files().size)
    }

    @Test
    fun aTidyStoppedHalfwayIsFinishedNextTime() {
        // As if BoomDroid was closed right after moving doom/brutal.wad into mods/.
        mod("brutal.wad"); mod("doom2/brutal.wad")
        save(profile(KnownGame.DOOM, "doom/brutal.wad"), profile(KnownGame.DOOM2, "doom2/brutal.wad"))
        File(root, "configs/mods-merging").writeText("brutal.wad\ndoom/brutal.wad\ndoom2/brutal.wad")

        assertEquals(1, ModTidy.run(root)!!.copies)
        assertEquals(listOf("brutal.wad"), files())
        assertEquals(setOf("brutal.wad"), ProfileStore.load(root).profiles.flatMap { p -> p.mods.map { it.path } }.toSet())
        assertFalse(File(root, "configs/mods-merging").exists())
    }

    @Test
    fun itRunsOnceAndSaysWhenItHasWork() {
        var started = 0
        mod("doom/brutal.wad"); mod("doom2/brutal.wad")
        ModTidy.run(root) { started++ }
        mod("doom2/brutal.wad")
        assertNull(ModTidy.run(root) { started++ })
        assertEquals(1, started)
        assertEquals(2, files().size)
    }
}
