package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What kind of file the player imported. */
enum class FileKind {
    /** "Internal WAD": a complete game (doom2.wad). Engines start with exactly one. */
    IWAD,
    /** "Patch WAD": a mod that adds to or replaces parts of an IWAD (new levels, monsters...). */
    PWAD,
    /** A zip-based mod package, used by GZDoom/UZDoom mods. */
    PK3,
    /** A DeHackEd patch: a text file that changes weapons, monsters and text. */
    DEH,
    /** A Build engine "group file" (.grp) that isn't a whole game: a mod for Duke, Shadow Warrior... */
    GRP,
    /** Anything else. We refuse these. */
    UNKNOWN,
}

/** The result of looking inside a file. [game] is only set for IWADs we recognise. */
data class WadInfo(val kind: FileKind, val game: KnownGame? = null)

/**
 * Looks inside a file to find out what it is, without trusting its name.
 *
 * A WAD file starts with a 12-byte header:
 *   bytes 0-3   "IWAD" or "PWAD"
 *   bytes 4-7   how many lumps (entries) it holds        (little-endian 32-bit number)
 *   bytes 8-11  where the lump directory starts, in bytes (little-endian 32-bit number)
 * The directory is a list of 16-byte entries: position (4), size (4), name (8, padded with zeros).
 * A "lump" is one named piece of data: a level (E1M1, MAP01), a sound, a picture...
 *
 * To tell games apart we check which lump names exist. Every game has a few that no other
 * game has, e.g. only Plutonia has the texture CAMO1. These are the same rules GZDoom uses.
 */
object WadInspector {

    /** [fileName] is the name to judge the file by (see [BuildGames.identify]). */
    fun inspect(file: File, fileName: String = file.name): WadInfo {
        // The Build games (Duke, Blood, Shadow Warrior...) have their own file formats; their
        // main files count as IWADs here, since they're what a game starts from.
        BuildGames.identify(file, fileName)?.let { return WadInfo(FileKind.IWAD, it) }

        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 12) return WadInfo(guessFromName(fileName))
            val header = ByteArray(12)
            raf.readFully(header)
            val magic = String(header, 0, 4, Charsets.US_ASCII)

            // Zip files (and so PK3 files) start with "PK" followed by bytes 3 and 4.
            if (header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte() &&
                header[2] == 3.toByte() && header[3] == 4.toByte()
            ) return WadInfo(FileKind.PK3)

            // A Build group file that isn't a game we know: a mod for a Build game.
            if (BuildGames.isGroupFile(header)) return WadInfo(FileKind.GRP)

            if (magic != "IWAD" && magic != "PWAD") return WadInfo(guessFromName(fileName))

            // WAD numbers are little-endian (lowest byte first), the PC's byte order in 1993.
            val numbers = ByteBuffer.wrap(header, 4, 8).order(ByteOrder.LITTLE_ENDIAN)
            val lumpCount = numbers.int
            val directoryOffset = numbers.int.toLong() and 0xFFFFFFFFL
            // A damaged file could claim billions of lumps; check before trusting the numbers.
            if (lumpCount < 0 || directoryOffset + lumpCount * 16L > raf.length()) {
                return WadInfo(FileKind.UNKNOWN)
            }
            val names = readLumpNames(raf, lumpCount, directoryOffset)

            // A PWAD that contains a whole game is still a mod as far as engines are concerned.
            if (magic == "PWAD") return WadInfo(FileKind.PWAD)
            return WadInfo(FileKind.IWAD, identify(names))
        }
    }

    private fun readLumpNames(raf: RandomAccessFile, count: Int, offset: Long): Set<String> {
        val directory = ByteArray(count * 16)
        raf.seek(offset)
        raf.readFully(directory)
        val names = HashSet<String>(count)
        for (i in 0 until count) {
            val start = i * 16 + 8                  // skip position (4) and size (4)
            var end = start
            while (end < start + 8 && directory[end] != 0.toByte()) end++
            names += String(directory, start, end - start, Charsets.US_ASCII).uppercase()
        }
        return names
    }

    /**
     * Which game an IWAD is, from its lump names. Order matters: the most specific rules come
     * first (Freedoom contains E1M1 too, so it must be checked before Doom).
     */
    fun identify(lumps: Set<String>): KnownGame? {
        fun has(vararg names: String) = names.all { it in lumps }
        return when {
            has("FREEDOOM", "E1M1") -> KnownGame.FREEDOOM1
            has("FREEDOOM", "MAP01") -> KnownGame.FREEDOOM2
            has("TITLE", "MAP01", "WINNOWR") -> KnownGame.HEXEN
            has("TITLE", "E1M1", "MUS_E1M1") -> KnownGame.HERETIC
            has("MAP01", "REDTNT2") -> KnownGame.TNT
            has("MAP01", "CAMO1") -> KnownGame.PLUTONIA
            has("MAP01") -> KnownGame.DOOM2
            has("E1M1") -> KnownGame.DOOM   // shareware, registered and Ultimate Doom
            else -> null
        }
    }

    /** Text files can't be recognised from their bytes; .deh/.bex patches go by name. */
    private fun guessFromName(name: String): FileKind {
        val extension = name.substringAfterLast('.', "").lowercase()
        return if (extension == "deh" || extension == "bex") FileKind.DEH else FileKind.UNKNOWN
    }
}
