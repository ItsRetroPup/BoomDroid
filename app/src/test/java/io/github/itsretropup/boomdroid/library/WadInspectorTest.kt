package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Unit tests run on your computer (or GitHub's), not on a phone, so they're fast.
 * Each test builds a tiny fake WAD with just the lump names we need, then checks
 * that WadInspector recognises it. Run them with:  ./gradlew testDebugUnitTest
 */
class WadInspectorTest {

    // A fresh temporary folder for each test, deleted afterwards.
    @get:Rule
    val temp = TemporaryFolder()

    /** Writes a WAD with the given magic ("IWAD"/"PWAD") and empty lumps with these names. */
    private fun fakeWad(magic: String, vararg lumps: String): File {
        val directoryOffset = 12
        val buffer = ByteBuffer.allocate(12 + lumps.size * 16).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(magic.toByteArray(Charsets.US_ASCII))
        buffer.putInt(lumps.size)
        buffer.putInt(directoryOffset)
        for (name in lumps) {
            buffer.putInt(0)  // position (empty lump)
            buffer.putInt(0)  // size
            buffer.put(name.toByteArray(Charsets.US_ASCII).copyOf(8)) // name, zero-padded to 8
        }
        return temp.newFile().apply { writeBytes(buffer.array()) }
    }

    private fun gameOf(vararg lumps: String) = WadInspector.inspect(fakeWad("IWAD", *lumps)).game

    @Test fun doom() = assertEquals(KnownGame.DOOM, gameOf("PLAYPAL", "E1M1", "E2M1"))
    @Test fun doom2() = assertEquals(KnownGame.DOOM2, gameOf("PLAYPAL", "MAP01"))
    @Test fun tnt() = assertEquals(KnownGame.TNT, gameOf("MAP01", "REDTNT2"))
    @Test fun plutonia() = assertEquals(KnownGame.PLUTONIA, gameOf("MAP01", "CAMO1"))
    @Test fun heretic() = assertEquals(KnownGame.HERETIC, gameOf("TITLE", "E1M1", "MUS_E1M1"))
    @Test fun hexen() = assertEquals(KnownGame.HEXEN, gameOf("TITLE", "MAP01", "WINNOWR"))
    @Test fun freedoom1() = assertEquals(KnownGame.FREEDOOM1, gameOf("FREEDOOM", "E1M1"))
    @Test fun freedoom2() = assertEquals(KnownGame.FREEDOOM2, gameOf("FREEDOOM", "MAP01"))

    @Test fun lowercaseLumpNamesStillMatch() = assertEquals(KnownGame.DOOM2, gameOf("map01"))

    @Test fun unknownIwad() {
        val info = WadInspector.inspect(fakeWad("IWAD", "SOMETHING"))
        assertEquals(WadInfo(FileKind.IWAD, null), info)
    }

    @Test fun pwadIsAMod() {
        val info = WadInspector.inspect(fakeWad("PWAD", "MAP01"))
        assertEquals(WadInfo(FileKind.PWAD), info)
    }

    @Test fun pk3IsRecognisedByItsZipHeader() {
        val file = temp.newFile("mod.pk3").apply {
            writeBytes(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4) + ByteArray(20))
        }
        assertEquals(FileKind.PK3, WadInspector.inspect(file).kind)
    }

    @Test fun dehackedGoesByName() {
        val file = temp.newFile("patch.deh").apply { writeText("Patch File for DeHackEd v3.0\n") }
        assertEquals(FileKind.DEH, WadInspector.inspect(file).kind)
    }

    @Test fun randomFileIsRefused() {
        val file = temp.newFile("photo.jpg").apply { writeBytes(ByteArray(100) { it.toByte() }) }
        assertEquals(FileKind.UNKNOWN, WadInspector.inspect(file).kind)
    }

    @Test fun damagedHeaderIsRefused() {
        // Claims a million lumps in a 12-byte file.
        val buffer = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("IWAD".toByteArray()).putInt(1_000_000).putInt(12)
        val file = temp.newFile().apply { writeBytes(buffer.array()) }
        assertEquals(FileKind.UNKNOWN, WadInspector.inspect(file).kind)
    }
}
