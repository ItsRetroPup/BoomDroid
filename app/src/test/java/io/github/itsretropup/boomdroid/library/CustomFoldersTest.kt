package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.CustomFolders.Kind
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CustomFoldersTest {

    @Test
    fun withNoChoiceBothFoldersAreInsideTheBoomDroidFolder() {
        val root = File("/b")
        assertEquals(File("/b/saves"), CustomFolders.saves(root))
        assertEquals(File("/b/shortcuts"), CustomFolders.shortcuts(root))
    }

    @Test
    fun savesMustStayClearOfTheirOldFolderAndBoomDroidsOwnFolders() {
        val top = Files.createTempDirectory("folders").toFile()
        val root = File(top, "BoomDroid")
        val saves = File(root, "saves")
        assertNotNull(CustomFolders.problem(Kind.SAVES, saves, File(root, "saves/./"), root))   // same folder
        assertNotNull(CustomFolders.problem(Kind.SAVES, saves, File(saves, "inner"), root))     // inside it
        assertNotNull(CustomFolders.problem(Kind.SAVES, saves, root, root))                     // the BoomDroid folder
        assertNotNull(CustomFolders.problem(Kind.SAVES, saves, File(root, "configs"), root))    // would mix with settings
        assertNotNull(CustomFolders.problem(Kind.SAVES, saves, top, root))                      // holds the saves
        assertNull(CustomFolders.problem(Kind.SAVES, saves, File(top, "Sync/BoomDroid Saves"), root))
    }

    @Test
    fun shortcutsCanGoAnywhereButWhereTheyAlreadyAre() {
        val top = Files.createTempDirectory("folders").toFile()
        val root = File(top, "BoomDroid")
        val shortcuts = File(root, "shortcuts")
        assertNotNull(CustomFolders.problem(Kind.SHORTCUTS, shortcuts, shortcuts, root))
        assertNull(CustomFolders.problem(Kind.SHORTCUTS, shortcuts, File(top, "ROMs/boomdroid"), root))
        assertNull(CustomFolders.problem(Kind.SHORTCUTS, shortcuts, root, root))
    }
}
