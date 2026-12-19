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

    /**
     * The game in [file], or null if it isn't an IWAD of a game BoomDroid plays. [name] is the
     * file's real name, for files that sit under a temporary name while they are being imported.
     */
    fun identify(file: File, name: String = file.name): KnownGame? {
        val (type, lumps) = read(file) ?: return null
        return if (type == "IWAD") identify(lumps, name) else null
    }

    /**
     * True for Doom's shareware doom1.wad: it has the first episode (E1M1) but not the second
     * (E2M1). Registered and Ultimate Doom have both. Only Doom is asked: the other IWADs
     * BoomDroid knows have no shareware version that looks like the full game.
     */
    fun isShareware(file: File, game: KnownGame): Boolean =
        game == KnownGame.DOOM && lumpNames(file)?.let { isDoomShareware(it) } == true

    /** [isShareware] from the lump names alone, for tests. */
    fun isDoomShareware(lumps: Set<String>): Boolean = "E1M1" in lumps && "E2M1" !in lumps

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
     * (Freedoom has E1M1 too, so it's checked before Doom; Heretic, Hexen and Strife are checked
     * before Doom II, which any MAP01 would otherwise match).
     *
     * Chex Quest is a Doom game with different art; it is told apart by a few of its own lumps,
     * and failing that by name: a Doom-style IWAD whose file name contains "chex".
     */
    fun identify(lumps: Set<String>, fileName: String = ""): KnownGame? {
        fun has(vararg names: String) = names.all { it in lumps }
        return when {
            has("FREEDOOM", "E1M1") -> KnownGame.FREEDOOM1
            has("FREEDOOM", "MAP01") -> KnownGame.FREEDOOM2
            has("TITLE", "MAP01", "WINNOWR") -> KnownGame.HEXEN
            has("TITLE", "E1M1", "MUS_E1M1") -> KnownGame.HERETIC
            // Strife: the same lumps UZDoom looks for (its iwadinfo): the original, and the Veteran Edition.
            has("MAP01", "ENDSTRF") || has("MAP35", "I_RELB") -> KnownGame.STRIFE
            // Chex Quest 1 and 3, by UZDoom's rules (checked before Doom, which also has E1M1).
            has("E1M1", "W94_1", "POSSH0M0") || has("E1M1", "CYCLA1", "FLMBA1") -> KnownGame.CHEX
            has("E1M1") && fileName.contains("chex", ignoreCase = true) -> KnownGame.CHEX
            // Hacx, by UZDoom's rules: HACX-R in 1.2, HACX-E in the 2.0 preview. Before Doom II (MAP01).
            has("MAP01", "HACX-R") || has("MAP01", "HACX-E") -> KnownGame.HACX
            has("MAP01", "REDTNT2") -> KnownGame.TNT
            has("MAP01", "CAMO1") -> KnownGame.PLUTONIA
            has("MAP01") -> KnownGame.DOOM2
            has("E1M1") -> KnownGame.DOOM   // shareware, registered and Ultimate Doom
            else -> null
        }
    }
}
