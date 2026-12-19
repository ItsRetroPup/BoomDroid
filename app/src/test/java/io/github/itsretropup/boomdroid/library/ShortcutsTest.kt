package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ShortcutsTest {
    private fun p(id: String, name: String) = Profile(id = id, game = KnownGame.DOOM2, name = name, engine = Engine.UZDOOM)

    @Test
    fun fileNamesAreSafeAndUnique() {
        val names = Shortcuts.fileNames(listOf(p("1", "Brutal Doom"), p("2", "brutal doom"), p("3", "Ep 1: Hangar?"), p("4", "???")))
        assertEquals("Brutal Doom.boomdroid", names["1"])
        assertEquals("brutal doom (2).boomdroid", names["2"])
        assertEquals("Ep 1  Hangar.boomdroid", names["3"])
        assertEquals("Profile.boomdroid", names["4"])
    }

    @Test
    fun resolveFindsByIdThenNameThenShortcutFileName() {
        val list = listOf(p("abc-1", "Brutal Doom"), p("def-2", "Strife"))
        assertEquals("abc-1", Shortcuts.resolve(list, "abc-1")?.id)
        assertEquals("def-2", Shortcuts.resolve(list, "  strife ")?.id)
        assertEquals("abc-1", Shortcuts.resolve(list, "/storage/emulated/0/BoomDroid/shortcuts/Brutal Doom.boomdroid")?.id)
        assertNull(Shortcuts.resolve(list, "Hexen"))
        assertNull(Shortcuts.resolve(list, ""))
    }

    @Test
    fun syncWritesOneFilePerProfileAndRemovesStaleOnes() {
        val dir = File(Files.createTempDirectory("bd").toFile(), "shortcuts")
        Shortcuts.sync(dir, listOf(p("id-1", "A"), p("id-2", "B")))
        assertEquals(listOf("A.boomdroid", "B.boomdroid"), dir.list()!!.sorted())
        assertEquals("id-1", File(dir, "A.boomdroid").readText().trim())
        File(dir, "notes.txt").writeText("mine")
        Shortcuts.sync(dir, listOf(p("id-2", "B2")))
        assertEquals(listOf("B2.boomdroid", "notes.txt"), dir.list()!!.sorted())
    }

    @Test
    fun clearRemovesOnlyShortcutsAndThenTheEmptyFolder() {
        val parent = Files.createTempDirectory("bd").toFile()
        val mine = File(parent, "mine").apply { mkdirs() }
        Shortcuts.sync(mine, listOf(p("id-1", "A")))
        File(mine, "notes.txt").writeText("mine")
        Shortcuts.clear(mine)
        assertEquals(listOf("notes.txt"), mine.list()!!.toList())   // the user's file (and so the folder) stays

        val ours = File(parent, "shortcuts")
        Shortcuts.sync(ours, listOf(p("id-1", "A")))
        Shortcuts.clear(ours)
        assertFalse(ours.exists())
    }
}
