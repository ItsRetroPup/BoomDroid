package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Looks inside a file to find out which game it is, without trusting its name.
 *
 * A WAD ("Where's All the Data") file starts with a 12-byte header:
 *   bytes 0-3   "IWAD" (a whole game) or "PWAD" (a mod)
 *   bytes 4-7   how many lumps (entries) it holds        (little-endian 32-bit number)
 *   bytes 8-11  where the lump directory starts, in bytes (little-endian 32-bit number)
 * The directory is a list of 16-byte entries: position (4), size (4), name (8, padded with zeros).
 * A "lump" is one named piece of data: a level (E1M1, MAP01), a sound, a picture...
 *
 * To tell games apart we check which lump names exist: every game has a few no other game has
 * (only Plutonia has the texture CAMO1). These are the same rules GZDoom uses. It works for
 * every release of a game (the 1990s files, Steam, the 2024 re-release), which a fingerprint
 * of the whole file (SHA-1) wouldn't, and it only reads the directory, so it's fast.
 */
object WadInspector {

    /** The game in [file], or null if it isn't an IWAD of a game BoomDroid plays. */
    fun identify(file: File): KnownGame? {
        val (type, lumps) = read(file) ?: return null
        return if (type == "IWAD") identify(lumps) else null
    }

    /** The lump names in any WAD, a game (IWAD) or a mod (PWAD), or null if it isn't a WAD. */
    fun lumpNames(file: File): Set<String>? = read(file)?.second

    /** The WAD's type ("IWAD" or "PWAD") and its lump names, or null if it isn't a WAD. */
    private fun read(file: File): Pair<String, Set<String>>? {
        if (file.length() < 12) return null
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(12)
            raf.readFully(header)
            val type = String(header, 0, 4, Charsets.US_ASCII)
            if (type != "IWAD" && type != "PWAD") return null
            // WAD numbers are little-endian (lowest byte first), the PC's byte order in 1993.
            val numbers = ByteBuffer.wrap(header, 4, 8).order(ByteOrder.LITTLE_ENDIAN)
            val lumpCount = numbers.int
            val directoryOffset = numbers.int.toLong() and 0xFFFFFFFFL
            // A damaged file could claim billions of lumps; check before trusting the numbers.
            if (lumpCount < 0 || directoryOffset + lumpCount * 16L > raf.length()) return null
            return type to readLumpNames(raf, lumpCount, directoryOffset)
        }
    }

    private fun readLumpNames(raf: RandomAccessFile, count: Int, offset: Long): Set<String> {
        val directory = ByteArray(count * 16)
        raf.seek(offset)
        raf.readFully(directory)
        val names = HashSet<String>(count)
        for (i in 0 until count) {
            val start = i * 16 + 8   // skip position (4) and size (4)
            var end = start
            while (end < start + 8 && directory[end] != 0.toByte()) end++
            names += String(directory, start, end - start, Charsets.US_ASCII).uppercase()
        }
        return names
    }

    /**
     * Which game, from its lump names. Order matters: the most specific rules come first
     * (Freedoom has E1M1 too, so it's checked before Doom). Heretic and Hexen are recognised
     * only so they aren't mistaken for Doom; they come after v1, so for now they give null.
     */
    fun identify(lumps: Set<String>): KnownGame? {
        fun has(vararg names: String) = names.all { it in lumps }
        return when {
            has("FREEDOOM", "E1M1") -> KnownGame.FREEDOOM1
            has("FREEDOOM", "MAP01") -> KnownGame.FREEDOOM2
            has("TITLE", "MAP01", "WINNOWR") -> null   // Hexen
            has("TITLE", "E1M1", "MUS_E1M1") -> null   // Heretic
            has("MAP01", "REDTNT2") -> KnownGame.TNT
            has("MAP01", "CAMO1") -> KnownGame.PLUTONIA
            has("MAP01") -> KnownGame.DOOM2
            has("E1M1") -> KnownGame.DOOM   // shareware, registered and Ultimate Doom
            else -> null
        }
    }
}
