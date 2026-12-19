package io.github.itsretropup.boomdroid.library

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderMoverTest {

    private fun tempDir(): File = Files.createTempDirectory("mover").toFile()

    @Test
    fun movesOurFoldersAndLeavesEverythingElse() {
        val root = tempDir()
        val old = File(root, "old").apply { mkdirs() }
        val new = File(root, "new")
        File(old, "iwads").mkdirs(); File(old, "iwads/doom2.wad").writeText("doom")
        File(old, "saves/uzdoom/doom2").mkdirs(); File(old, "saves/uzdoom/doom2/save1.zds").writeText("save")
        File(old, "notes.txt").writeText("mine")   // not one of BoomDroid's folders

        val result = FolderMover.move(old, new) { _, _ -> }

        assertEquals(FolderMover.Result(moved = 2, skipped = 0), result)
        assertEquals("doom", File(new, "iwads/doom2.wad").readText())
        assertEquals("save", File(new, "saves/uzdoom/doom2/save1.zds").readText())
        assertFalse(File(old, "iwads").exists())          // emptied folders are tidied away
        assertTrue(File(old, "notes.txt").exists())        // the user's own file stays put
    }

    @Test
    fun neverOverwritesAFileInTheNewFolder() {
        val root = tempDir()
        val old = File(root, "old"); File(old, "iwads").mkdirs(); File(old, "iwads/doom.wad").writeText("old")
        val new = File(root, "new"); File(new, "iwads").mkdirs(); File(new, "iwads/doom.wad").writeText("new")

        val result = FolderMover.move(old, new) { _, _ -> }

        assertEquals(1, result.skipped)
        assertEquals("new", File(new, "iwads/doom.wad").readText())
        assertEquals("old", File(old, "iwads/doom.wad").readText())
    }

    @Test
    fun refusesTheSameOrANestedFolder() {
        val root = tempDir()
        val folder = File(root, "BoomDroid")
        assertNotNull(FolderMover.problem(folder, File(root, "BoomDroid/./")))
        assertNotNull(FolderMover.problem(folder, File(folder, "inside")))
        assertNotNull(FolderMover.problem(folder, root))
        assertNull(FolderMover.problem(folder, File(root, "BoomDroid2")))  // a similar name is fine
    }

    @Test
    fun movingTheBoomDroidFolderRemovesTheOldShortcuts() {
        val root = tempDir()
        val old = File(root, "old"); File(old, "shortcuts").mkdirs(); File(old, "shortcuts/Doom.boomdroid").writeText("id")
        FolderMover.move(old, File(root, "new")) { _, _ -> }
        assertFalse(old.exists())   // nothing of ours left, so the old folder is gone too
    }

    @Test
    fun movingSavesTakesOnlyTheEngineFolders() {
        val root = tempDir()
        val old = File(root, "saves"); File(old, "uzdoom/doom2").mkdirs(); File(old, "uzdoom/doom2/save1.zds").writeText("save")
        File(old, "photos").mkdirs(); File(old, "photos/cat.jpg").writeText("cat")   // someone else's files in a sync folder
        val new = File(root, "Sync/BoomDroid Saves")

        val result = FolderMover.moveSaves(old, new) { _, _ -> }

        assertEquals(FolderMover.Result(moved = 1, skipped = 0), result)
        assertEquals("save", File(new, "uzdoom/doom2/save1.zds").readText())
        assertFalse(File(old, "uzdoom").exists())
        assertTrue(File(old, "photos/cat.jpg").exists())
    }
}
