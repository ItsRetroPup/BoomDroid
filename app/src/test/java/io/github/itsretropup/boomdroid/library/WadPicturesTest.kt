package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WadPicturesTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun le(vararg ints: Int, short: Boolean = false): ByteArray {
        val b = ByteBuffer.allocate(ints.size * (if (short) 2 else 4)).order(ByteOrder.LITTLE_ENDIAN)
        for (i in ints) if (short) b.putShort(i.toShort()) else b.putInt(i)
        return b.array()
    }

    /** A 2x3 picture: column 0 has pixels at rows 0-1 (colours 1, 2), column 1 one pixel at row 2 (colour 3). */
    private fun picture(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(le(2, 3, 0, 0, short = true))
        out.write(le(16, 23))                                    // where columns 0 and 1 start
        out.write(byteArrayOf(0, 2, 0, 1, 2, 0, 255.toByte()))  // column 0: post at row 0, 2 pixels
        out.write(byteArrayOf(2, 1, 0, 3, 0, 255.toByte()))     // column 1: post at row 2, 1 pixel
        return out.toByteArray()
    }

    private fun wad(kind: String, lumps: List<Pair<String, ByteArray>>): File {
        val data = ByteArrayOutputStream()
        val dir = ByteArrayOutputStream()
        var offset = 12
        for ((name, bytes) in lumps) {
            dir.write(le(offset, bytes.size)); dir.write(name.toByteArray().copyOf(8))
            data.write(bytes); offset += bytes.size
        }
        val file = tmp.newFile("$kind${lumps.size}${System.nanoTime()}.wad")
        file.writeBytes(kind.toByteArray() + le(lumps.size, offset) + data.toByteArray() + dir.toByteArray())
        return file
    }

    private val playpal = ByteArray(768) { (it / 3).toByte() }  // colour n is (n, n, n)

    @Test fun decodesPostsIntoPixels() {
        val pic = WadPictures(listOf(wad("IWAD", listOf("PLAYPAL" to playpal, "SHOTA0" to picture())))).picture("SHOTA0")!!
        assertEquals(2, pic.width); assertEquals(3, pic.height)
        fun grey(n: Int) = (0xFF shl 24) or (n shl 16) or (n shl 8) or n
        assertArrayEquals(intArrayOf(grey(1), 0, grey(2), 0, 0, grey(3)), pic.pixels)
    }

    @Test fun aModsPictureWinsAndTheFrontViewIsTheFallback() {
        val iwad = wad("IWAD", listOf("PLAYPAL" to playpal, "SHOTA0" to picture()))
        val mod = wad("PWAD", listOf("SHOTA0" to picture().also { it[0] = 1 }, "LAUNA1" to picture()))
        val pics = WadPictures(listOf(iwad, mod))
        assertEquals(1, pics.picture("SHOTA0")!!.width)
        assertEquals(2, pics.picture("LAUNA0")!!.width)
        assertNull(pics.picture("BFUGA0"))
    }

    @Test fun findsTheWadsOnTheCommandLine() {
        val a = wad("IWAD", emptyList()); val b = wad("PWAD", emptyList())
        val args = arrayOf("-iwad", a.path, "-config", "x.ini", "-file", b.path, "/nope/mod.pk3", "+set", "y", "1")
        assertEquals(listOf(a, b), WadPictures.filesFromArgs(args))
    }

    @Test fun thePistolIsDrawnAndOtherStartWeaponsShowTheirNumber() {
        val pics = WadPictures(listOf(wad("IWAD", listOf("PLAYPAL" to playpal))))
        val pistol = pics.weaponPicture("^PISGA0")!!
        assertEquals(20, pistol.width); assertEquals(11, pistol.height)
        assertEquals(0, pistol.pixels[0])                       // '.' is see-through
        assertEquals(0xFF242424.toInt(), pistol.pixels[4])      // 'X': grey 36, found in the palette
        assertNull(pics.weaponPicture("^PUNGA0"))
    }

    @Test fun aFirstPersonPictureIsCutDownToTheWeapon() {
        // 4x4: the "gun" is one pixel at (2, 0); the "hand" fills the bottom row.
        val p = IntArray(16); p[2] = 7; for (x in 0 until 4) p[12 + x] = 9
        val gun = WadPictures.trim(WadPictures.cropTop(WadPictures.Picture(4, 4, p), 0.55f))
        assertEquals(1, gun.width); assertEquals(1, gun.height); assertEquals(7, gun.pixels[0])
    }
}
