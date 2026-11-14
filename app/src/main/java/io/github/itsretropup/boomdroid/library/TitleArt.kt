package io.github.itsretropup.boomdroid.library

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A decoded picture: [pixels] holds width x height colours, row by row, as 0xAARRGGBB. */
class ArtImage(val width: Int, val height: Int, val pixels: IntArray)

/**
 * Reads a game's own title screen out of its IWAD, to use as the game's artwork on its tile.
 *
 * Why not box art? Official box art belongs to its publishers, and BoomDroid is shared publicly
 * under the GPL, so we can't ship it. But every game file already contains its title screen,
 * and the player owns that file. So we read the picture straight from it: Doom II shows its
 * own title, Heretic its own, and Freedoom (free to share) its own. Nothing is copied into
 * the app.
 *
 * Plain Kotlin with no Android code, so TitleArtTest can check it on a PC.
 *
 * How pictures are stored in a WAD (see [WadInspector] for the WAD layout itself):
 *  - Colours: the PLAYPAL lump holds the palette, 256 colours of 3 bytes each (red, green,
 *    blue). Every picture stores one byte per pixel, a position in that palette.
 *  - Doom's title screen, TITLEPIC, is in Doom's "picture" (patch) format: a small header,
 *    then the picture as vertical *columns*, each made of "posts" (runs of pixels), which lets
 *    a picture have see-through gaps. Details in [decodePatch].
 *  - Heretic and Hexen's title screen, TITLE, is simpler: exactly 320 x 200 bytes, one per pixel,
 *    row by row (a "raw" picture).
 */
object TitleArt {

    /** Reads [size] bytes starting at byte [position] of the WAD. */
    fun interface Reader {
        fun read(position: Long, size: Int): ByteArray
    }

    /** The title screen of the WAD that [reader] reads, or null if it has none we understand. */
    fun read(reader: Reader): ArtImage? {
        val header = reader.read(0, 12)
        val magic = String(header, 0, 4, Charsets.US_ASCII)
        if (magic != "IWAD" && magic != "PWAD") return null
        val numbers = le(header, 4)
        val count = numbers.int
        val directoryAt = numbers.int.toLong() and 0xFFFFFFFFL
        if (count <= 0 || count > 100_000) return null

        // The directory: 16 bytes per lump (position, size, 8-character name).
        val directory = reader.read(directoryAt, count * 16)
        val lumps = HashMap<String, Pair<Long, Int>>()
        for (i in 0 until count) {
            val entry = le(directory, i * 16)
            val position = entry.int.toLong() and 0xFFFFFFFFL
            val size = entry.int
            var end = i * 16 + 8
            while (end < i * 16 + 16 && directory[end] != 0.toByte()) end++
            val name = String(directory, i * 16 + 8, end - (i * 16 + 8), Charsets.US_ASCII).uppercase()
            lumps.putIfAbsent(name, position to size)   // the first lump of a name wins
        }

        val (palettePosition, paletteSize) = lumps["PLAYPAL"] ?: return null
        if (paletteSize < 768) return null
        val palette = palette(reader.read(palettePosition, 768))

        val (position, size) = lumps["TITLEPIC"] ?: lumps["TITLE"] ?: return null
        val data = reader.read(position, size)
        // Exactly 64000 bytes is a raw 320 x 200 picture (Heretic, Hexen, and some Doom mods).
        return if (size == RAW_WIDTH * RAW_HEIGHT) decodeRaw(data, palette) else decodePatch(data, palette)
    }

    private const val RAW_WIDTH = 320
    private const val RAW_HEIGHT = 200

    /** The 256 palette colours as 0xFFRRGGBB (FF = fully opaque). */
    fun palette(bytes: ByteArray): IntArray = IntArray(256) { i ->
        val r = bytes[i * 3].toInt() and 0xFF      // `and 0xFF`: Kotlin bytes go from -128 to 127;
        val g = bytes[i * 3 + 1].toInt() and 0xFF  // this turns them into 0 to 255
        val b = bytes[i * 3 + 2].toInt() and 0xFF
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun decodeRaw(data: ByteArray, palette: IntArray): ArtImage =
        ArtImage(RAW_WIDTH, RAW_HEIGHT, IntArray(RAW_WIDTH * RAW_HEIGHT) { palette[data[it].toInt() and 0xFF] })

    /**
     * Doom's picture format:
     *   width, height, left offset, top offset     (2 bytes each)
     *   one 4-byte position per column, where that column's data starts
     * Each column is a list of posts:
     *   top row (1 byte; 255 means "end of this column")
     *   length (1 byte), an unused byte, `length` pixels, another unused byte
     * Rows no post covers stay black. Returns null if the data doesn't make sense.
     */
    fun decodePatch(data: ByteArray, palette: IntArray): ArtImage? {
        if (data.size < 8) return null
        val header = le(data, 0)
        val width = header.short.toInt() and 0xFFFF
        val height = header.short.toInt() and 0xFFFF
        if (width !in 1..2048 || height !in 1..2048 || data.size < 8 + width * 4) return null
        val pixels = IntArray(width * height) { 0xFF000000.toInt() }   // start all black
        val columns = le(data, 8)
        for (x in 0 until width) {
            var at = columns.int
            while (at in data.indices) {
                val top = data[at].toInt() and 0xFF
                if (top == 0xFF) break                                  // end of column
                if (at + 1 >= data.size) return null
                val length = data[at + 1].toInt() and 0xFF
                val first = at + 3                                      // skip top, length, unused
                if (first + length > data.size) return null
                for (i in 0 until length) {
                    val y = top + i
                    if (y < height) pixels[y * width + x] = palette[data[first + i].toInt() and 0xFF]
                }
                at = first + length + 1                                 // skip the unused byte after
            }
        }
        return ArtImage(width, height, pixels)
    }

    /** A little-endian view of [bytes] from [offset] (WAD numbers are lowest byte first). */
    private fun le(bytes: ByteArray, offset: Int): ByteBuffer =
        ByteBuffer.wrap(bytes, offset, bytes.size - offset).order(ByteOrder.LITTLE_ENDIAN)
}
