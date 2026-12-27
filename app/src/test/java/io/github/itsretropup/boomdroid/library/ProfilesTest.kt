package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesTest {

    @Test
    fun oldStarterProfilesAreRemovedOnceAndYourOwnStay() {
        val starter = Profile(id = "aaaaaaaa-1", game = KnownGame.DOOM2, name = "Modern", engine = Engine.UZDOOM, starter = true)
        val mine = Profile(id = "bbbbbbbb-2", game = KnownGame.DOOM2, name = "Brutal", engine = Engine.UZDOOM)
        val old = ProfileBook(version = 1, profiles = listOf(starter, mine))
        val now = old.migrated()
        assertEquals(listOf("Brutal"), now.profiles.map { it.name })
        assertEquals(ProfileBook.CURRENT_VERSION, now.version)
        assertEquals(now, now.migrated())
    }

    @Test
    fun reorderingKeepsHiddenProfilesWhereTheyWere() {
        fun p(id: String, game: KnownGame = KnownGame.DOOM2) = Profile(id = id, game = game, name = id, engine = Engine.UZDOOM)
        // b is hidden (say Freedoom): the visible ones a, c, d swap places around it.
        val book = ProfileBook(profiles = listOf(p("a"), p("b"), p("c"), p("d")))
        assertEquals(listOf("d", "b", "a", "c"), book.reordered(listOf("d", "a", "c")).profiles.map { it.id })
        // A list that doesn't match the profiles changes nothing.
        assertEquals(book, book.reordered(listOf("a", "zzz")))
        assertEquals(book, book.reordered(listOf("a", "a")))
    }

    @Test
    fun startersKeepTheirOldSaveFoldersAndOthersGetTheirOwn() {
        val root = File("/b")
        val iwad = File("/b/iwads/doom2.wad")
        val starter = Profile(id = "aaaaaaaa-1", game = KnownGame.DOOM2, name = "Modern", engine = Engine.UZDOOM, starter = true)
        val mine = starter.copy(id = "bbbbbbbb-2", starter = false)
        assertEquals(File("/b/saves/uzdoom/doom2"), starter.saveFolder(File(root, "saves"), iwad))
        assertEquals(File("/sync/saves/uzdoom/doom2-bbbbbbbb"), mine.saveFolder(File("/sync/saves"), iwad))
    }

    /** Every Wolfenstein game is found by a file called VSWAP, so its saves use the game's name. */
    @Test
    fun wolfensteinSavesAreNamedAfterTheGame() {
        val wolf = Profile(id = "1ad9abb4-1", game = KnownGame.WOLF3D_SHAREWARE, name = "Wolf", engine = Engine.ECWOLF)
        assertEquals(
            File("/b/saves/ecwolf/wolf3d-shareware-1ad9abb4"),
            wolf.saveFolder(File("/b/saves"), File("/b/iwads/Wolfenstein 3D shareware/VSWAP.WL1")),
        )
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
        val book = ProfileBook()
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

    @Test
    fun oneUnknownGameIsSetAsideAndTheRestStillLoad() {
        val dir = Files.createTempDirectory("profiles").toFile()
        val text = """
            {"version": 2, "profiles": [
              {"id": "a", "game": "DOOM2", "name": "Doom II", "engine": "UZDOOM"},
              {"id": "b", "game": "SOME_FUTURE_GAME", "name": "From a newer BoomDroid", "engine": "UZDOOM"}
            ]}
        """.trimIndent()
        ProfileStore.file(dir).apply { parentFile?.mkdirs(); writeText(text) }

        val book = ProfileStore.load(dir)
        assertEquals(listOf("a"), book.profiles.map { it.id })
        assertEquals(1, book.unreadable.size)
        // Nothing was renamed to profiles.broken-...
        assertTrue(ProfileStore.file(dir).exists())

        // Saving after a change keeps the unknown profile in the file, after the known ones.
        ProfileStore.save(dir, book.put(book.profiles[0].copy(name = "Renamed")))
        val again = ProfileStore.load(dir)
        assertEquals(listOf("Renamed"), again.profiles.map { it.name })
        assertTrue(ProfileStore.file(dir).readText().contains("SOME_FUTURE_GAME"))
        dir.deleteRecursively()
    }

    private fun games(vararg games: KnownGame) = games.toList()

    @Test
    fun aNewGameGetsOnePlainProfile() {
        val book = ProfileBook().withBaseProfiles(games(KnownGame.DOOM2, KnownGame.BLOOD))
        assertEquals(listOf("Doom II", "Blood"), book.profiles.map { it.name })
        assertEquals(listOf(Engine.UZDOOM, Engine.RAZE), book.profiles.map { it.engine })
        assertEquals(emptyList<ModRef>(), book.profiles.flatMap { it.mods })
        assertEquals(book, book.withBaseProfiles(games(KnownGame.DOOM2, KnownGame.BLOOD)))   // the next scan changes nothing
    }

    @Test
    fun aDeletedBaseProfileStaysDeletedUntilTheGameIsRemovedAndAddedAgain() {
        val doom2 = games(KnownGame.DOOM2)
        val first = ProfileBook().withBaseProfiles(doom2)
        val deleted = first.remove(first.profiles[0].id)
        assertEquals(0, deleted.withBaseProfiles(doom2).profiles.size)
        // The folder can't be read for a moment (an SD card taken out): still known afterwards.
        assertEquals(0, deleted.withBaseProfiles(emptyList()).withBaseProfiles(doom2).profiles.size)
        assertEquals(1, deleted.forgetGames(setOf(KnownGame.DOOM2)).withBaseProfiles(doom2).profiles.size)
    }

    @Test
    fun anUpdateAddsNothingForGamesYouAlreadyHave() {
        val brutal = Profile(game = KnownGame.DOOM, name = "Brutal", engine = Engine.UZDOOM)
        val old = ProfileBook(profiles = listOf(brutal)).withBaseProfiles(games(KnownGame.DOOM, KnownGame.DOOM2))
        assertEquals(listOf("Brutal"), old.profiles.map { it.name })
        assertEquals(listOf("Brutal", "Heretic"), old.withBaseProfiles(games(KnownGame.DOOM, KnownGame.HERETIC)).profiles.map { it.name })
    }

    @Test
    fun aGameThatAlreadyHasAProfileGetsNoSecondOneAndNamesStayUnique() {
        val mine = Profile(game = KnownGame.DOOM, name = "Heretic", engine = Engine.UZDOOM)
        val book = ProfileBook(profiles = listOf(mine), knownGames = emptyList()).withBaseProfiles(games(KnownGame.DOOM, KnownGame.HERETIC))
        assertEquals(listOf("Heretic", "Heretic 2"), book.profiles.map { it.name })
    }

    @Test
    fun knownGamesAreSavedAndOldFilesHaveNone() {
        val book = ProfileBook().withBaseProfiles(games(KnownGame.DOOM2))
        assertEquals(listOf("DOOM2"), ProfileStore.parse(ProfileStore.encode(book)).knownGames)
        assertEquals(null, ProfileStore.parse("""{"version":2,"profiles":[]}""").knownGames)
        assertEquals(listOf("DOOM_9"), ProfileStore.parse("""{"version":2,"profiles":[],"knownGames":["DOOM_9"]}""").knownGames)
    }
}
