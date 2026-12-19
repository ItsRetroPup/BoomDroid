package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * WHY THIS FILE EXISTS (game skins for Raze and ECWolf, after milestone S3)
 *
 * The bottom screen's game skin uses a picture from your own game files as its background (see
 * engine/GameSkin.kt). WadPictures reads the Doom games; this file reads the other two kinds:
 *
 * BUILD GAMES (Duke Nukem 3D, Blood, Shadow Warrior...). Pictures are "tiles", numbered, kept
 * in TILES000.ART, TILES001.ART... (256 tiles to a file). Each ART file: a 16-byte header
 * (version, tile count, first and last tile number), then every tile's width (2 bytes each),
 * height (2 bytes each) and animation info (4 bytes each), then the pixels of each tile in turn,
 * column by column, one palette number per pixel. The 256 colours are in PALETTE.DAT (BLOOD.PAL
 * in Blood), each colour 3 bytes from 0 to 63, which we multiply by 4. Duke and Shadow Warrior
 * pack all these files inside one GRP file: "KenSilverman", a file count, then 16 bytes per file
 * (12-letter name, size), then the files one after another. Blood keeps them loose.
 *
 * WOLFENSTEIN 3D. Walls are in VSWAP (VSWAP.WL6, .WL1, .SOD...): a count of "chunks", where the
 * sprites and sounds start, then each chunk's position (4 bytes) and length (2 bytes). The first
 * chunks are walls, 64 by 64, column by column. Wolfenstein's colours were inside the game's
 * program, not its data files, so they come from ECWolf's own ecwolf.pk3 (wolfpal.lmp).
 *
 * Plain Kotlin with no Android in it, so the unit tests can check it.
 */
object RetroArt {

    /** A file inside the game folder: loose on disk, or packed inside a GRP or RFF. */
    private class Entry(val file: File, val offset: Long, val size: Int, val rffCrypt: Boolean = false)

    /** Every file a Build game folder has, by upper-case name: loose files, then GRP contents. */
    private fun buildFiles(folder: File): Map<String, Entry> {
        val found = HashMap<String, Entry>()
        val all = folder.walkTopDown().maxDepth(3).filter { it.isFile }.toList()
        for (f in all) {
            if (f.extension.equals("grp", ignoreCase = true)) runCatching { readGrp(f, found) }
            if (f.extension.equals("rff", ignoreCase = true)) runCatching { readRff(f, found) }
        }
        // Loose files win over packed ones (Blood keeps its tiles loose; a mod's loose file overrides).
        for (f in all) found[f.name.uppercase()] = Entry(f, 0, f.length().toInt())
        return found
    }

    private fun readGrp(grp: File, into: MutableMap<String, Entry>) {
        RandomAccessFile(grp, "r").use { raf ->
            val head = ByteArray(16).also { raf.readFully(it) }
            if (String(head, 0, 12, Charsets.US_ASCII) != "KenSilverman") return
            val count = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getInt(12)
            if (count !in 1..100_000) return
            val dir = ByteArray(count * 16).also { raf.readFully(it) }
            val numbers = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN)
            var offset = 16L + count * 16L
            for (i in 0 until count) {
                var end = 0
                while (end < 12 && dir[i * 16 + end] != 0.toByte()) end++
                val name = String(dir, i * 16, end, Charsets.US_ASCII).uppercase()
                val size = numbers.getInt(i * 16 + 12)
                into.putIfAbsent(name, Entry(grp, offset, size))
                offset += size
            }
        }
    }

    /**
     * Blood's own archive, RFF (BLOOD.RFF holds its palette, BLOOD.PAL). A 16-byte header ("RFF"
     * and character 26, version, where the directory is, how many files), then 48 bytes per file
     * in the directory: where (byte 16), size (20), flags (32), extension (33, 3 letters) and name
     * (36, 8 letters). The directory is lightly scrambled: each byte is XORed with a number that
     * starts at the directory's position and goes up by one every two bytes. A file with flag
     * 0x10 has its first 256 bytes scrambled the same way, starting from 0 (as Raze reads it).
     */
    private fun readRff(rff: File, into: MutableMap<String, Entry>) {
        RandomAccessFile(rff, "r").use { raf ->
            val head = ByteArray(16).also { raf.readFully(it) }
            if (head[0] != 'R'.code.toByte() || head[1] != 'F'.code.toByte() || head[2] != 'F'.code.toByte() || head[3] != 0x1A.toByte()) return
            val numbers = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
            val dirOffset = numbers.getInt(8)
            val count = numbers.getInt(12)
            if (count !in 1..100_000) return
            val dir = ByteArray(count * 48)
            raf.seek(dirOffset.toLong() and 0xFFFFFFFFL)
            raf.readFully(dir)
            unscramble(dir, dirOffset and 0xFF, dir.size)
            val entries = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val at = i * 48
                var end = 0
                while (end < 8 && dir[at + 36 + end] != 0.toByte()) end++
                val name = String(dir, at + 36, end, Charsets.US_ASCII) + "." + String(dir, at + 33, 3, Charsets.US_ASCII).trimEnd('\u0000')
                val crypt = (dir[at + 32].toInt() and 0x10) != 0
                into.putIfAbsent(name.uppercase(), Entry(rff, entries.getInt(at + 16).toLong() and 0xFFFFFFFFL, entries.getInt(at + 20), crypt))
            }
        }
    }

    /** Undoes Blood's scrambling (see [readRff]): byte i is XORed with (key + i / 2). */
    fun unscramble(data: ByteArray, key: Int, length: Int) {
        for (i in 0 until minOf(length, data.size)) data[i] = (data[i].toInt() xor ((key + (i shr 1)) and 0xFF)).toByte()
    }

    private fun read(entry: Entry, from: Long = 0, length: Int = entry.size): ByteArray {
        if (entry.rffCrypt) {
            // Scrambled from the file's start, so read it all from 0 and then cut out what's wanted.
            val whole = RandomAccessFile(entry.file, "r").use { raf -> ByteArray(entry.size).also { raf.seek(entry.offset); raf.readFully(it) } }
            unscramble(whole, 0, 256)
            return whole.copyOfRange(from.toInt(), from.toInt() + length)
        }
        return RandomAccessFile(entry.file, "r").use { raf ->
            ByteArray(length).also { raf.seek(entry.offset + from); raf.readFully(it) }
        }
    }

    /** A 6-bit palette (0..63 per channel, as in Build's PALETTE.DAT) as ARGB colours. */
    fun sixBitPalette(bytes: ByteArray): IntArray? {
        if (bytes.size < 768) return null
        return IntArray(256) { i ->
            fun c(k: Int) = ((bytes[i * 3 + k].toInt() and 0xFF) * 255 / 63).coerceAtMost(255)
            (0xFF shl 24) or (c(0) shl 16) or (c(1) shl 8) or c(2)
        }
    }

    /** An 8-bit palette (0..255 per channel, as in ECWolf's wolfpal.lmp) as ARGB colours. */
    fun eightBitPalette(bytes: ByteArray): IntArray? {
        if (bytes.size < 768) return null
        return IntArray(256) { i ->
            (0xFF shl 24) or ((bytes[i * 3].toInt() and 0xFF) shl 16) or ((bytes[i * 3 + 1].toInt() and 0xFF) shl 8) or (bytes[i * 3 + 2].toInt() and 0xFF)
        }
    }

    /**
     * Pixels stored column by column (Build tiles, Wolfenstein walls) turned row by row, as
     * colours. Build's colour 255 is see-through.
     */
    fun columnsToPicture(data: ByteArray, from: Int, width: Int, height: Int, palette: IntArray, clear255: Boolean): WadPictures.Picture =
        WadPictures.Picture(width, height, IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            val index = data[from + x * height + y].toInt() and 0xFF
            if (clear255 && index == 255) 0 else palette[index]
        })

    /** Build tile number [tile] from the game in [folder], or null if it isn't there. */
    fun buildTile(folder: File, tile: Int): WadPictures.Picture? = runCatching {
        val files = buildFiles(folder)
        val palette = (files["PALETTE.DAT"] ?: files["BLOOD.PAL"])?.let { sixBitPalette(read(it, 0, 768)) } ?: return null
        val art = files["TILES%03d.ART".format(tile / 256)] ?: return null
        val bytes = read(art)
        val head = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val first = head.getInt(8)
        val last = head.getInt(12)
        if (tile !in first..last) return null
        val count = last - first + 1
        val widths = IntArray(count) { head.getShort(16 + it * 2).toInt() and 0xFFFF }
        val heights = IntArray(count) { head.getShort(16 + count * 2 + it * 2).toInt() and 0xFFFF }
        var at = 16 + count * 8
        for (i in 0 until tile - first) at += widths[i] * heights[i]
        val k = tile - first
        if (widths[k] == 0 || heights[k] == 0 || at + widths[k] * heights[k] > bytes.size) return null
        columnsToPicture(bytes, at, widths[k], heights[k], palette, clear255 = true)
    }.getOrNull()

    /**
     * Wall number [wall] (0 = the first, grey stone in Wolfenstein 3D) from the VSWAP file in
     * [folder], coloured with the palette [paletteName] inside ECWolf's [pk3].
     */
    fun wolfWall(folder: File, pk3: File, paletteName: String, wall: Int = 0): WadPictures.Picture? = runCatching {
        val palette = ZipFile(pk3).use { zip ->
            val entry = zip.entries().asSequence().firstOrNull { it.name.substringAfterLast('/').equals(paletteName, ignoreCase = true) } ?: return null
            eightBitPalette(zip.getInputStream(entry).use { it.readBytes() })
        } ?: return null
        val vswap = folder.listFiles()?.firstOrNull { it.isFile && it.name.uppercase().startsWith("VSWAP.") } ?: return null
        RandomAccessFile(vswap, "r").use { raf ->
            val head = ByteArray(6).also { raf.readFully(it) }
            val chunks = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getShort(0).toInt() and 0xFFFF
            if (wall >= chunks) return null
            val offsets = ByteArray(chunks * 4).also { raf.readFully(it) }
            val offset = ByteBuffer.wrap(offsets).order(ByteOrder.LITTLE_ENDIAN).getInt(wall * 4).toLong() and 0xFFFFFFFFL
            val pixels = ByteArray(4096)
            raf.seek(offset)
            raf.readFully(pixels)
            columnsToPicture(pixels, 0, 64, 64, palette, clear255 = false)
        }
    }.getOrNull()
}
