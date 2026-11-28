package io.github.itsretropup.boomdroid.library

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WadInspectorTest {

    @Test
    fun gamesAreToldApartByTheirLumps() {
        assertEquals(KnownGame.FREEDOOM2, WadInspector.identify(setOf("FREEDOOM", "MAP01")))
        assertEquals(KnownGame.PLUTONIA, WadInspector.identify(setOf("MAP01", "CAMO1")))
        assertEquals(KnownGame.TNT, WadInspector.identify(setOf("MAP01", "REDTNT2")))
        assertEquals(KnownGame.DOOM2, WadInspector.identify(setOf("MAP01")))
        assertEquals(KnownGame.DOOM, WadInspector.identify(setOf("E1M1")))
    }

    /** Heretic has an E1M1 too; it must not be offered as Doom. */
    @Test
    fun hereticIsNotDoom() = assertNull(WadInspector.identify(setOf("TITLE", "E1M1", "MUS_E1M1")))

    @Test
    fun readsARealWadFile() {
        val file = File.createTempFile("test", ".wad")
        file.writeBytes(wad("IWAD", "MAP01", "CAMO1"))
        assertEquals(KnownGame.PLUTONIA, WadInspector.identify(file))
        file.writeBytes(wad("PWAD", "MAP01"))   // a mod, not a game
        assertNull(WadInspector.identify(file))
        file.writeBytes(byteArrayOf(1, 2, 3))   // too short to be anything
        assertNull(WadInspector.identify(file))
        file.delete()
    }

    /** Builds a tiny WAD: the header, then a directory of empty lumps with these names. */
    private fun wad(magic: String, vararg lumps: String): ByteArray {
        val buffer = ByteBuffer.allocate(12 + lumps.size * 16).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(magic.toByteArray()).putInt(lumps.size).putInt(12)
        for (name in lumps) buffer.putInt(0).putInt(0).put(name.padEnd(8, '\u0000').toByteArray())
        return buffer.array()
    }
}
