package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * WHY THIS FILE EXISTS (milestone S2)
 *
 * The bottom screen's weapon buttons show each weapon's own picture, taken from your game files
 * (Alex's choice). Doom-engine games keep every picture inside their WAD files, in Doom's own
 * 1993 picture format, with the colours in a separate 256-colour palette (the PLAYPAL lump).
 * This file finds a picture by name and turns it into ordinary colour pixels Android can show.
 *
 * Plain Kotlin with no Android in it, so the unit tests can check it. The dashboard makes a
 * Bitmap from [Picture.pixels].
 *
 * How a WAD is laid out: a 12-byte header ("IWAD" or "PWAD", how many lumps, where the
 * directory is), the lumps' data, and the directory: 16 bytes per lump (where, how big, an
 * 8-letter name). A mod's WAD can replace a picture by having a lump of the same name, so the
 * last file given wins, just as in the game.
 */
class WadPictures(files: List<File>) {

    /** One picture: its size and its pixels, row by row, as ARGB colours (0 = see-through). */
    class Picture(val width: Int, val height: Int, val pixels: IntArray)

    private class Lump(val file: File, val offset: Long, val size: Int)

    /** Every lump by name. Later files overwrite earlier ones, so a mod's picture wins. */
    private val lumps = HashMap<String, Lump>()

    init {
        for (file in files) runCatching { readDirectory(file) }
    }

    private fun readDirectory(file: File) {
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(12).also { raf.readFully(it) }
            val magic = String(header, 0, 4, Charsets.US_ASCII)
            if (magic != "IWAD" && magic != "PWAD") return
            val numbers = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val count = numbers.getInt(4)
            val dirOffset = numbers.getInt(8).toLong() and 0xFFFFFFFFL
            if (count <= 0 || count > 200_000) return
            val dir = ByteArray(count * 16)
            raf.seek(dirOffset)
            raf.readFully(dir)
            val entries = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val at = i * 16
                val offset = entries.getInt(at).toLong() and 0xFFFFFFFFL
                val size = entries.getInt(at + 4)
                var end = 0
                while (end < 8 && dir[at + 8 + end] != 0.toByte()) end++
                val name = String(dir, at + 8, end, Charsets.US_ASCII).uppercase()
                if (size > 0) lumps[name] = Lump(file, offset, size)
            }
        }
    }

    private fun read(name: String): ByteArray? {
        val lump = lumps[name.uppercase()] ?: return null
        return runCatching {
            RandomAccessFile(lump.file, "r").use { raf ->
                ByteArray(lump.size).also { raf.seek(lump.offset); raf.readFully(it) }
            }
        }.getOrNull()
    }

    /** The game's 256 colours (the first of PLAYPAL's 14 palettes), or null if there's none. */
    val palette: IntArray? by lazy {
        val bytes = read("PLAYPAL") ?: return@lazy null
        if (bytes.size < 768) return@lazy null
        IntArray(256) { i ->
            val r = bytes[i * 3].toInt() and 0xFF
            val g = bytes[i * 3 + 1].toInt() and 0xFF
            val b = bytes[i * 3 + 2].toInt() and 0xFF
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    /**
     * The picture called [name] (like "SHOTA0"), or null. Sprites seen from any side end in 0;
     * if there's no such lump, the front view (ending in 1) is tried instead.
     */
    fun picture(name: String): Picture? {
        if (name.isEmpty()) return null
        val colours = palette ?: return null
        val bytes = read(name) ?: (if (name.endsWith("0")) read(name.dropLast(1) + "1") else null) ?: return null
        return decode(bytes, colours)
    }

    /**
     * A "flat": a floor or ceiling picture, always 64 by 64, stored as plain palette numbers with
     * no header. The dashboard tiles the game's border flat as its background (the game skin).
     */
    fun flat(name: String): Picture? {
        val colours = palette ?: return null
        val bytes = read(name) ?: return null
        if (bytes.size < 4096) return null
        return Picture(64, 64, IntArray(4096) { colours[bytes[it].toInt() and 0xFF] })
    }

    /**
     * A weapon button's picture. Most names are the weapon lying on the floor ("SHOTA0"). A name
     * starting with "^" means the weapon has no floor picture, because you start with it.
     * Cutting its first-person picture didn't work (it's seen end-on, from behind your hand), so:
     * the pistol ("^PISG...") gets a small side-view pistol drawn here ([PISTOL]), shaded with
     * the game's own greys; anything else shows its number.
     */
    fun weaponPicture(name: String): Picture? = when {
        name.startsWith("^PISG") -> drawnPistol(palette)
        name.startsWith("^") -> null
        else -> picture(name)
    }

    companion object {
        /**
         * A small pistol seen from the side, barrel to the right, like the other weapons' floor
         * pictures. BoomDroid's own drawing (Doom's pistol has no such picture): X outline,
         * H light, M mid grey, '.' see-through.
         */
        val PISTOL = listOf(
            "....XXXXXXXXXXXXXXXX",
            "...XHHHHHHHHHHHHHHHX",
            "...XMMMMMMMMMMMMMMMX",
            "...XXXXXXXXXXXXXXXXX",
            "...XMMMMX.X.........",
            "...XMMMX..X.........",
            "...XMMMXXX..........",
            "..XMMMMX............",
            "..XMMMMX............",
            ".XMMMMX.............",
            ".XXXXXX.............",
        )

        /**
         * [PISTOL] as a picture. With the game's palette, its greys are the closest the game has,
         * so it matches the game's own pictures; without one, plain greys.
         */
        fun drawnPistol(palette: IntArray?): Picture {
            fun grey(level: Int): Int {
                val wanted = (0xFF shl 24) or (level shl 16) or (level shl 8) or level
                palette ?: return wanted
                return palette.minBy { c ->
                    val r = (c shr 16 and 0xFF) - level; val g = (c shr 8 and 0xFF) - level; val b = (c and 0xFF) - level
                    r * r + g * g + b * b
                }
            }
            val colours = mapOf('X' to grey(36), 'H' to grey(200), 'M' to grey(128))
            val w = PISTOL[0].length
            return Picture(w, PISTOL.size, IntArray(w * PISTOL.size) { i -> colours[PISTOL[i / w][i % w]] ?: 0 })
        }

        /** The top [share] of a picture's rows. */
        fun cropTop(pic: Picture, share: Float): Picture {
            val rows = (pic.height * share).toInt().coerceIn(1, pic.height)
            return Picture(pic.width, rows, pic.pixels.copyOf(pic.width * rows))
        }

        /** The picture with its see-through rows and columns around the edges taken off. */
        fun trim(pic: Picture): Picture {
            var left = pic.width; var right = -1; var top = pic.height; var bottom = -1
            for (y in 0 until pic.height) for (x in 0 until pic.width) {
                if (pic.pixels[y * pic.width + x] != 0) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
            if (right < 0) return pic  // nothing visible at all: leave it
            val w = right - left + 1
            val h = bottom - top + 1
            return Picture(w, h, IntArray(w * h) { i -> pic.pixels[(top + i / w) * pic.width + left + i % w] })
        }

        /**
         * Doom's picture format: width, height and two offsets (2 bytes each), then where each
         * column starts. A column is a list of "posts", runs of pixels down from a given row:
         * 1 byte top row (255 ends the column), 1 byte length, a spare byte, the pixels (one
         * palette number each), another spare byte. Rows with no post are see-through.
         */
        fun decode(bytes: ByteArray, palette: IntArray): Picture? {
            if (bytes.size < 8) return null
            val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val width = data.getShort(0).toInt()
            val height = data.getShort(2).toInt()
            if (width !in 1..1024 || height !in 1..1024 || bytes.size < 8 + width * 4) return null
            val pixels = IntArray(width * height)
            for (x in 0 until width) {
                var at = data.getInt(8 + x * 4)
                while (at in 0 until bytes.size) {
                    val top = bytes[at].toInt() and 0xFF
                    if (top == 255 || at + 1 >= bytes.size) break
                    val length = bytes[at + 1].toInt() and 0xFF
                    for (i in 0 until length) {
                        val y = top + i
                        val src = at + 3 + i
                        if (y < height && src < bytes.size) pixels[y * width + x] = palette[bytes[src].toInt() and 0xFF]
                    }
                    at += length + 4
                }
            }
            return Picture(width, height, pixels)
        }

        /**
         * The WAD files a game was started with: the one after -iwad and the ones after -file.
         * Folders, zips and pk3s are skipped (only plain WADs are read here).
         */
        fun filesFromArgs(args: Array<String>): List<File> {
            val files = mutableListOf<File>()
            var inFiles = false
            var i = 0
            while (i < args.size) {
                val arg = args[i]
                when {
                    arg == "-iwad" && i + 1 < args.size -> { files += File(args[i + 1]); i++; inFiles = false }
                    arg == "-file" -> inFiles = true
                    arg.startsWith("-") || arg.startsWith("+") -> inFiles = false
                    inFiles -> files += File(arg)
                }
                i++
            }
            return files.filter { it.isFile && it.extension.equals("wad", ignoreCase = true) }
        }
    }
}
