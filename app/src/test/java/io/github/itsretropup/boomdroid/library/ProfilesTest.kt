package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesTest {

    @Test
    fun everyNewGameGetsClassicAndModernOnce() {
        val book = ProfileBook().withStarters(listOf(KnownGame.DOOM2))
        assertEquals(listOf("Classic", "Modern"), book.forGame(KnownGame.DOOM2).map { it.name })
        assertEquals(listOf(Engine.CHOCOLATE_DOOM, Engine.UZDOOM), book.forGame(KnownGame.DOOM2).map { it.engine })
        assertEquals(listOf(false, true), book.forGame(KnownGame.DOOM2).map { it.pinned })  // Modern starts on Home

        // Delete Classic: the next scan must not bring it back.
        val classic = book.forGame(KnownGame.DOOM2).first()
        val after = book.remove(classic.id).withStarters(listOf(KnownGame.DOOM2))
        assertEquals(listOf("Modern"), after.forGame(KnownGame.DOOM2).map { it.name })
    }

    @Test
    fun startersKeepTheirOldSaveFoldersAndOthersGetTheirOwn() {
        val root = File("/b")
        val iwad = File("/b/iwads/doom2.wad")
        val starter = Profile(id = "aaaaaaaa-1", game = KnownGame.DOOM2, name = "Modern", engine = Engine.UZDOOM, starter = true)
        val mine = starter.copy(id = "bbbbbbbb-2", starter = false)
        assertEquals(File("/b/saves/uzdoom/doom2"), starter.saveFolder(root, iwad))
        assertEquals(File("/b/saves/uzdoom/doom2-bbbbbbbb"), mine.saveFolder(root, iwad))
    }

    @Test
    fun onlyModsThatAreOnPresentAndLoadableAreLoaded() {
        val dir = Files.createTempDirectory("mods").toFile()
        fun mod(name: String, uzdoomOnly: String? = null) = ModFile(name, File(dir, name), 1, uzdoomOnly, null)
        val available = listOf(mod("a.wad"), mod("b.pk3", "PK3 files need UZDoom"), mod("c.wad")).associateBy { it.path }
        val profile = Profile(
            game = KnownGame.DOOM2, name = "Test", engine = Engine.CHOCOLATE_DOOM,
            mods = listOf(ModRef("a.wad"), ModRef("b.pk3"), ModRef("c.wad", enabled = false), ModRef("gone.wad")),
        )
        assertEquals(listOf("a.wad"), profile.modsToLoad(available).map { it.path })
        assertEquals(listOf("a.wad", "b.pk3"), profile.copy(engine = Engine.UZDOOM).modsToLoad(available).map { it.path })
    }

    @Test
    fun profilesSurviveASaveAndLoad() {
        val folder = Files.createTempDirectory("boomdroid").toFile()
        val book = ProfileBook().withStarters(listOf(KnownGame.FREEDOOM2))
            .put(Profile(game = KnownGame.FREEDOOM2, name = "Brutal", engine = Engine.UZDOOM, mods = listOf(ModRef("brutalv21.pk3")), skill = 4))
        ProfileStore.save(folder, book)
        assertEquals(book, ProfileStore.load(folder))
    }

    @Test
    fun aBrokenFileIsKeptAsideNotLost() {
        val folder = Files.createTempDirectory("boomdroid").toFile()
        ProfileStore.file(folder).apply { parentFile?.mkdirs(); writeText("{ not json") }
        assertEquals(ProfileBook(), ProfileStore.load(folder))
        assertTrue(File(folder, "configs").listFiles().orEmpty().any { it.name.startsWith("profiles.broken-") })
    }
}
