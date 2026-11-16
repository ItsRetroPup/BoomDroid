package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.db.GameFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

/**
 * Checks how the Build games' files are recognised. Real game files are 10 to 190 MB and
 * not ours to share, so each test makes an empty file of the right *size* (a "sparse" file
 * that takes no disk space) and gives [BuildGames.identify] a stand-in CRC.
 */
class BuildGamesTest {

    @get:Rule val temp = TemporaryFolder()

    private fun fileOfSize(name: String, size: Long, folder: File = temp.root): File =
        File(folder, name).also { RandomAccessFile(it, "rw").use { raf -> raf.setLength(size) } }

    @Test fun bothRedneckGamesAreToldApart() {
        val folderA = temp.newFolder("Redneck")
        val folderB = temp.newFolder("Rides Again")
        val rr = fileOfSize("REDNECK.GRP", 141174222, folderA)
        val rrra = fileOfSize("REDNECK.GRP", 191798609, folderB)
        assertEquals(KnownGame.REDNECK, BuildGames.identify(rr, crcOf = { 0x19D9BC79 }))
        assertEquals(KnownGame.REDNECK_RIDES_AGAIN, BuildGames.identify(rrra, crcOf = { 0x958018C6 }))
    }

    @Test fun anAddOnIsFoundWhateverItsName() {
        val file = fileOfSize("TWINDRAG.GRP", 12499012)
        assertEquals(KnownGame.SW_TWIN_DRAGON, BuildGames.identify(file, crcOf = { 0xA1A65BE8 }))
    }

    @Test fun anUnknownReleaseOfAMainGameGoesByName() {
        val file = fileOfSize("blood.rff", 1234)
        assertEquals(KnownGame.BLOOD, BuildGames.identify(file, crcOf = { error("size doesn't match, no CRC needed") }))
    }

    @Test fun aRightSizedFileWithTheWrongContentsIsNotAGame() {
        val file = fileOfSize("mymod.grp", 12499012)
        assertNull(BuildGames.identify(file, crcOf = { 0x12345678 }))
    }

    @Test fun otherFilesAreIgnored() {
        assertNull(BuildGames.identify(fileOfSize("readme.txt", 10)))
        assertNull(BuildGames.identify(fileOfSize("doom2.wad", 10)))
    }

    @Test fun crypticPassageNeedsBloodNextToIt() {
        val alone = temp.newFolder("alone")
        assertNull(BuildGames.identify(fileOfSize("CRYPTIC.INI", 10, alone)))

        val blood = temp.newFolder("Blood")
        fileOfSize("BLOOD.RFF", 10, blood)
        assertEquals(KnownGame.BLOOD_CRYPTIC, BuildGames.identify(fileOfSize("CRYPTIC.INI", 10, blood)))
    }

    /** During an import the file is a temporary copy; the name it had is passed separately. */
    @Test fun importsUseThePickedFilesName() {
        val file = fileOfSize("import.partial", 99)
        assertEquals(KnownGame.SHADOW_WARRIOR, BuildGames.identify(file, fileName = "SW.GRP"))
        assertEquals(KnownGame.SHADOW_WARRIOR, WadInspector.inspect(file, "SW.GRP").game)
    }

    @Test fun aGroupFileThatIsNoGameIsABuildMod() {
        val file = File(temp.root, "hires.grp")
        file.writeBytes("KenSilverman".toByteArray(Charsets.US_ASCII) + ByteArray(4))
        assertEquals(FileKind.GRP, WadInspector.inspect(file).kind)
    }

    @Test fun realCrcIsComputed() {
        val file = File(temp.root, "x.grp").apply { writeText("123456789") }
        // The standard CRC32 check value for the text "123456789".
        assertEquals(0xCBF43926, BuildGames.crc32(file))
    }

    @Test fun lockedAddOnsAreHiddenButMainGamesShow() {
        val games = buildLibrary(emptyList()).map { it.game }
        assertTrue(KnownGame.DUKE3D in games)
        assertTrue(KnownGame.BLOOD in games)
        assertFalse(KnownGame.DUKE_DC in games)

        val dc = GameFile(
            displayName = "DUKEDC.GRP", path = "/x/DUKEDC.GRP", kind = FileKind.IWAD,
            game = KnownGame.DUKE_DC, sizeBytes = 1, sha1 = "a", importedAt = 1,
        )
        assertTrue(KnownGame.DUKE_DC in buildLibrary(listOf(dc)).map { it.game })
    }

    @Test fun buildFilesAreScannedAndGrpModsOnlyInMods() {
        assertTrue(FolderPaths.isScannedFile("iwads/Duke Nukem 3D/DUKE3D.GRP"))
        assertTrue(FolderPaths.isScannedFile("iwads/Blood/BLOOD.RFF"))
        assertTrue(FolderPaths.isScannedFile("iwads/PowerSlave/STUFF.DAT"))
        assertFalse(FolderPaths.isScannedFile("iwads/Blood/TILES000.ART"))
        assertTrue(FolderPaths.isBuildModPlace("mods/duke/hrp.grp"))
        assertFalse(FolderPaths.isBuildModPlace("iwads/Blood/BLOOD.GRP"))
    }
}
