package io.github.itsretropup.boomdroid.library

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
        val rr = fileOfSize("REDNECK.GRP", 141174222, temp.newFolder("Redneck"))
        val rrra = fileOfSize("REDNECK.GRP", 191798609, temp.newFolder("Rides Again"))
        assertEquals(KnownGame.REDNECK, BuildGames.identify(rr, crcOf = { 0x19D9BC79 }))
        assertEquals(KnownGame.REDNECK_RIDES_AGAIN, BuildGames.identify(rrra, crcOf = { 0x958018C6 }))
    }

    @Test fun anAddOnIsFoundWhateverItsName() {
        val file = fileOfSize("TWINDRAG.GRP", 12499012)
        assertEquals(KnownGame.SW_TWIN_DRAGON, BuildGames.identify(file, crcOf = { 0xA1A65BE8 }))
    }

    @Test fun anUnknownReleaseOfAMainGameGoesByName() {
        val file = fileOfSize("blood.rff", 12_340_000)
        assertEquals(KnownGame.BLOOD, BuildGames.identify(file, crcOf = { error("size doesn't match, no CRC needed") }))
    }

    @Test fun aTinyFileWithAGameNameIsNotAGame() {
        // Steam's Shadow Warrior folder has an 840 KB stuff.dat that is not PowerSlave's.
        assertNull(BuildGames.identify(fileOfSize("stuff.dat", 840_000)))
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
        // Raze also takes the add-on zipped, which is how it sits in some Blood folders.
        assertEquals(KnownGame.BLOOD_CRYPTIC, BuildGames.identify(fileOfSize("cryptic.zip", 10, blood)))
    }

    @Test fun realCrcIsComputed() {
        val file = File(temp.root, "x.grp").apply { writeText("123456789") }
        // The standard CRC32 check value for the text "123456789".
        assertEquals(0xCBF43926, BuildGames.crc32(file))
    }

    @Test fun mainFileNamesAreTheGamesNotTheirAddOns() {
        assertTrue(BuildGames.isMainFileName("duke3d.grp"))
        assertTrue(BuildGames.isMainFileName("STUFF.DAT"))
        assertFalse(BuildGames.isMainFileName("dukedc.grp"))
        assertFalse(BuildGames.isMainFileName("pnp.grp"))
    }

    @Test fun everyBuildGameRunsOnRazeAndFamiliesAreRight() {
        for (game in KnownGame.entries) {
            assertEquals(game.name, game.engines.contains(io.github.itsretropup.boomdroid.engine.Engine.RAZE), game.family == GameFamily.BUILD)
        }
        assertEquals(GameFamily.DOOM, KnownGame.DOOM2.family)
        assertEquals(KnownGame.DUKE3D, KnownGame.DUKE_DC.requires)
        assertNull(KnownGame.DUKE3D.requires)
        assertNull(KnownGame.NAPALM.requires)   // stand-alone, by Raze's own list
    }
}
