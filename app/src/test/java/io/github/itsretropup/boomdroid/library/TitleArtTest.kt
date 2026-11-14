package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reading title screens out of WADs (see TitleArt), with tiny WADs built in memory. */
class TitleArtTest {

    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()
    private val green = 0xFF00FF00.toInt()

    /** A palette where colour 1 is red and colour 2 is green (the rest black). */
    private fun playpal() = ByteArray(768).also {
        it[3] = 0xFF.toByte()      // colour 1: red
        it[7] = 0xFF.toByte()      // colour 2: green
    }

    /** Builds a WAD file in memory from (name, data) lumps. */
    private fun wad(vararg lumps: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        val entries = mutableListOf<Triple<Int, Int, String>>()
        for ((name, data) in lumps) {
            entries += Triple(12 + body.size(), data.size, name)
            body.write(data)
        }
        val directoryAt = 12 + body.size()
        val out = ByteBuffer.allocate(directoryAt + entries.size * 16).order(ByteOrder.LITTLE_ENDIAN)
        out.put("IWAD".toByteArray()).putInt(entries.size).putInt(directoryAt)
        out.put(body.toByteArray())
        for ((position, size, name) in entries) {
            out.putInt(position).putInt(size).put(name.toByteArray().copyOf(8))
        }
        return out.array()
    }

    private fun reader(bytes: ByteArray) = TitleArt.Reader { position, size ->
        bytes.copyOfRange(position.toInt(), position.toInt() + size)
    }

    /**
     * A 2 x 3 Doom picture: column 0 is red at rows 0-1, column 1 has one green pixel at
     * row 2. Everything else stays black.
     */
    private fun patch(): ByteArray {
        val col0 = byteArrayOf(0, 2, 0, 1, 1, 0, 0xFF.toByte())      // top 0, length 2, red red
        val col1 = byteArrayOf(2, 1, 0, 2, 0, 0xFF.toByte())         // top 2, length 1, green
        val header = ByteBuffer.allocate(8 + 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(2).putShort(3).putShort(0).putShort(0)
        header.putInt(16).putInt(16 + col0.size)
        return header.array() + col0 + col1
    }

    @Test fun doomTitlePicture() {
        val art = TitleArt.read(reader(wad("PLAYPAL" to playpal(), "TITLEPIC" to patch())))
        assertNotNull(art)
        assertEquals(2, art!!.width)
        assertEquals(3, art.height)
        // Row by row: (0,0) (1,0) / (0,1) (1,1) / (0,2) (1,2)
        assertEquals(listOf(red, black, red, black, black, green), art.pixels.toList())
    }

    @Test fun hereticRawTitle() {
        val raw = ByteArray(320 * 200).also { it[0] = 2 }            // first pixel green
        val art = TitleArt.read(reader(wad("PLAYPAL" to playpal(), "TITLE" to raw)))!!
        assertEquals(320, art.width)
        assertEquals(green, art.pixels[0])
        assertEquals(black, art.pixels[1])
    }

    @Test fun noTitleScreen() =
        assertNull(TitleArt.read(reader(wad("PLAYPAL" to playpal(), "MAP01" to ByteArray(4)))))

    @Test fun notAWad() = assertNull(TitleArt.read(reader("PK\u0003\u0004 not a wad".toByteArray())))

    @Test fun damagedPictureIsRefused() {
        val broken = patch().copyOf(18)                               // cut off mid-column
        assertNull(TitleArt.read(reader(wad("PLAYPAL" to playpal(), "TITLEPIC" to broken))))
    }
}
