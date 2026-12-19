package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RetroArtTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun le(vararg ints: Int, short: Boolean = false): ByteArray {
        val b = ByteBuffer.allocate(ints.size * (if (short) 2 else 4)).order(ByteOrder.LITTLE_ENDIAN)
        for (i in ints) if (short) b.putShort(i.toShort()) else b.putInt(i)
        return b.array()
    }

    private fun grey(n: Int) = (0xFF shl 24) or (n shl 16) or (n shl 8) or n

    /** TILES000.ART with tiles 0..1: tile 0 is 1x1, tile 1 is 2x2 with columns (1,2) and (3,255). */
    private fun art(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(le(1, 2, 0, 1))
        out.write(le(1, 2, short = true)); out.write(le(1, 2, short = true)); out.write(le(0, 0))
        out.write(byteArrayOf(9, 1, 2, 3, 255.toByte()))
        return out.toByteArray()
    }

    @Test fun readsABuildTileFromInsideAGrp() {
        val palette = ByteArray(768) { (it / 3 % 64).toByte() }  // colour n is (n, n, n) in 0..63
        val files = listOf("PALETTE.DAT" to palette, "TILES000.ART" to art())
        val grp = ByteArrayOutputStream()
        grp.write("KenSilverman".toByteArray()); grp.write(le(files.size))
        for ((name, bytes) in files) { grp.write(name.toByteArray().copyOf(12)); grp.write(le(bytes.size)) }
        for ((_, bytes) in files) grp.write(bytes)
        val folder = tmp.newFolder("Duke3d")
        File(folder, "DUKE3D.GRP").writeBytes(grp.toByteArray())
        val tile = RetroArt.buildTile(folder, 1)!!
        assertEquals(2, tile.width)
        // Row by row: (col0 row0, col1 row0, col0 row1, col1 row1) = 1, 3, 2, 255 (see-through).
        assertEquals(listOf(grey(4), grey(12), grey(8), 0), tile.pixels.toList())
        assertNull(RetroArt.buildTile(folder, 300))
    }

    @Test fun readsAWolfensteinWallWithEcwolfsPalette() {
        val folder = tmp.newFolder("Wolf")
        val wall = ByteArray(4096) { (it / 64).toByte() }  // column x is all colour x
        File(folder, "VSWAP.WL1").writeBytes(le(1, 1, 1, short = true) + le(12) + le(4096, short = true) + wall)
        val pk3 = tmp.newFile("ecwolf.pk3")
        ZipOutputStream(pk3.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("wolfpal.lmp")); zip.write(ByteArray(768) { (it / 3).toByte() }); zip.closeEntry()
        }
        val pic = RetroArt.wolfWall(folder, pk3, "wolfpal.lmp")!!
        assertEquals(64, pic.width)
        assertEquals(grey(5), pic.pixels[5])        // row 0, column 5
        assertEquals(grey(5), pic.pixels[64 + 5])   // row 1, column 5
    }

    @Test fun readsBloodsPaletteFromItsScrambledRff() {
        // BLOOD.PAL inside BLOOD.RFF with its first 256 bytes scrambled (flag 0x10); loose tiles.
        val palette = ByteArray(768) { (it / 3 % 64).toByte() }
        val scrambledPal = palette.copyOf().also { RetroArt.unscramble(it, 0, 256) }  // XOR both ways
        val dirOffset = 16 + scrambledPal.size
        val entry = ByteArray(48)
        ByteBuffer.wrap(entry).order(ByteOrder.LITTLE_ENDIAN).putInt(16, 16).putInt(20, palette.size)
        entry[32] = 0x10
        "PAL".toByteArray().copyInto(entry, 33); "BLOOD".toByteArray().copyInto(entry, 36)
        RetroArt.unscramble(entry, dirOffset and 0xFF, entry.size)
        val folder = tmp.newFolder("Blood")
        File(folder, "BLOOD.RFF").writeBytes(byteArrayOf(0x52, 0x46, 0x46, 0x1A) + le(0x301, dirOffset, 1) + scrambledPal + entry)
        File(folder, "TILES000.ART").writeBytes(art())
        assertEquals(grey(12), RetroArt.buildTile(folder, 1)!!.pixels[1])
    }
}
