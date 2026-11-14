package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The data folder's path rules (see FolderPaths). */
class FolderPathsTest {

    private val volumes = mapOf("primary" to "/storage/emulated/0", "1A2B-3C4D" to "/storage/1A2B-3C4D")

    @Test fun internalStorageFolder() = assertEquals(
        "/storage/emulated/0/Games/BoomDroid",
        FolderPaths.pathForTreeId("primary:Games/BoomDroid", volumes),
    )

    @Test fun sdCardFolder() = assertEquals(
        "/storage/1A2B-3C4D/BoomDroid",
        FolderPaths.pathForTreeId("1A2B-3C4D:BoomDroid", volumes),
    )

    @Test fun topOfAVolume() = assertEquals(
        "/storage/1A2B-3C4D",
        FolderPaths.pathForTreeId("1A2B-3C4D:", volumes),
    )

    /** A cloud drive's folder has no real path, so it can't be the data folder. */
    @Test fun unknownVolumeIsRefused() = assertNull(FolderPaths.pathForTreeId("drive:My Files", volumes))

    @Test fun rebaseKeepsTheLayout() = assertEquals(
        "/storage/1A2B-3C4D/BoomDroid/mods/maps.wad",
        FolderPaths.rebase("/storage/emulated/0/Android/data/app/files/mods/maps.wad",
            "/storage/emulated/0/Android/data/app/files", "/storage/1A2B-3C4D/BoomDroid"),
    )

    /** "/a/BoomDroid2/x" is not inside "/a/BoomDroid", even though the text starts the same. */
    @Test fun rebaseLeavesOtherFoldersAlone() = assertEquals(
        "/a/BoomDroid2/x.wad",
        FolderPaths.rebase("/a/BoomDroid2/x.wad", "/a/BoomDroid", "/b"),
    )

    @Test fun scanSkipsSavesConfigsAndHiddenFolders() {
        assertTrue(FolderPaths.isScannedFolder(""))
        assertTrue(FolderPaths.isScannedFolder("mods"))
        assertTrue(FolderPaths.isScannedFolder("doom wads/maps"))
        assertFalse(FolderPaths.isScannedFolder("saves"))
        assertFalse(FolderPaths.isScannedFolder("configs/uzdoom"))
        assertFalse(FolderPaths.isScannedFolder("mods/.thumbnails"))
    }

    @Test fun scanLooksAtGameFilesOnly() {
        assertTrue(FolderPaths.isScannedFile("DOOM2.WAD"))
        assertTrue(FolderPaths.isScannedFile("doom wads/brutal.pk3"))
        assertTrue(FolderPaths.isScannedFile("mods/fix.deh"))
        assertTrue(FolderPaths.isScannedFile("mods/some mod.zip"))
        assertFalse(FolderPaths.isScannedFile("photos.zip"))
        assertFalse(FolderPaths.isScannedFile("readme.txt"))
        assertFalse(FolderPaths.isScannedFile("iwads/doom2.wad.partial"))
    }

    @Test fun volumeRootOfAnAppFolder() {
        assertEquals(File("/storage/1A2B-3C4D"),
            FolderPaths.volumeRootOf(File("/storage/1A2B-3C4D/Android/data/io.github.itsretropup.boomdroid/files")))
        assertNull(FolderPaths.volumeRootOf(File("/data/user/0/app/files")))
    }
}
