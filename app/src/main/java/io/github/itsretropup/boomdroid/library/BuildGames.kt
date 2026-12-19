package io.github.itsretropup.boomdroid.library

import java.io.File
import java.util.zip.CRC32

/**
 * Recognises the Build engine games' main files (DUKE3D.GRP, BLOOD.RFF, SW.GRP...).
 * Plain Kotlin with no Android code, so BuildGamesTest can check it on a PC.
 *
 * Why not by name, like "anything called DUKE3D.GRP is Duke"? Two reasons:
 *  - Some names are shared: Redneck Rampage and Rides Again are *both* REDNECK.GRP.
 *  - Add-ons go by different names in different shops (Twin Dragon is TD.GRP or TWINDRAG.GRP).
 *
 * So we do what Raze does: look at each file's exact size, and if the size matches a game we
 * know, compute its CRC32. A CRC32 is a 32-bit "fingerprint" of the contents: change one byte
 * and it changes. Size first, because it's free (no reading); the CRC means reading the whole
 * file, so we only do it for files whose size already matches.
 *
 * The sizes and CRCs below are copied from Raze's own list (wadsrc/static/engine/grpinfo.txt),
 * so BoomDroid and Raze agree on what each file is. A main file we don't have in the list
 * (some other release) is still recognised by its usual name, see [byName].
 */
object BuildGames {

    /** One known release of a game: its main file's size in bytes and CRC32. */
    private data class Release(val size: Long, val crc: Long, val game: KnownGame, val shareware: Boolean = false)

    private val RELEASES = listOf(
        // Duke Nukem 3D: 1.3D, Korean, Atomic, World Tour (two), Plutonium Pak, then the
        // shareware and demo versions (Raze plays those too).
        Release(26524524, 0xBBC9CE44, KnownGame.DUKE3D),
        Release(26385383, 0xAA4F6A40, KnownGame.DUKE3D),
        Release(44356548, 0xFD3DCFF1, KnownGame.DUKE3D),
        Release(44356548, 0x982AFE4A, KnownGame.DUKE3D),
        Release(44486702, 0x89792E05, KnownGame.DUKE3D),
        Release(44348015, 0xF514A6AC, KnownGame.DUKE3D),
        Release(9690241, 0x02F18900, KnownGame.DUKE3D, shareware = true),
        Release(10429258, 0xA28AA589, KnownGame.DUKE3D, shareware = true),
        Release(10442980, 0x912E1E8D, KnownGame.DUKE3D, shareware = true),
        Release(11035779, 0x983AD923, KnownGame.DUKE3D, shareware = true),
        Release(10444391, 0xC5F71561, KnownGame.DUKE3D, shareware = true),
        Release(10628573, 0x73A15EE7, KnownGame.DUKE3D, shareware = true),
        // Duke It Out in D.C.
        Release(7926624, 0xA9242158, KnownGame.DUKE_DC),
        Release(8225517, 0xB79D997F, KnownGame.DUKE_DC),
        Release(8410183, 0xA8CF80DA, KnownGame.DUKE_DC),
        Release(8410187, 0x39A692BF, KnownGame.DUKE_DC),
        Release(8410183, 0x777C77B1, KnownGame.DUKE_DC),
        Release(8410149, 0xC63B6A8B, KnownGame.DUKE_DC),
        // Duke Caribbean: Life's a Beach
        Release(23559381, 0x4A2DBB62, KnownGame.DUKE_CARIBBEAN),
        Release(22551333, 0x2F4FCCEE, KnownGame.DUKE_CARIBBEAN),
        Release(22521880, 0xB62B42FD, KnownGame.DUKE_CARIBBEAN),
        Release(22213819, 0x18F01C5B, KnownGame.DUKE_CARIBBEAN),
        Release(22397273, 0x65B5F690, KnownGame.DUKE_CARIBBEAN),
        Release(22201375, 0xB28E883C, KnownGame.DUKE_CARIBBEAN),
        Release(22213795, 0x64CF2351, KnownGame.DUKE_CARIBBEAN),
        // Duke: Nuclear Winter
        Release(16169365, 0xF1CAE8E4, KnownGame.DUKE_NUCLEAR_WINTER),
        // Blood: 1.0, 1.1, One Unit Whole Blood, and a Cryptic Passage packed as one file.
        Release(8200353, 0xB291418F, KnownGame.BLOOD),
        Release(8231173, 0xC3A99936, KnownGame.BLOOD),
        Release(9570681, 0xA8FDDA84, KnownGame.BLOOD),
        Release(9753361, 0xC6DF85ED, KnownGame.BLOOD_CRYPTIC),
        // Shadow Warrior: US, Europe, UK, censored, shareware 1.0-1.2, Mac demo.
        Release(47536148, 0x7545319F, KnownGame.SHADOW_WARRIOR),
        Release(47536148, 0xD4A1E153, KnownGame.SHADOW_WARRIOR),
        Release(47536148, 0x3EE68767, KnownGame.SHADOW_WARRIOR),
        Release(47537951, 0x1A8776D2, KnownGame.SHADOW_WARRIOR),
        Release(25702245, 0xDAA6BECE, KnownGame.SHADOW_WARRIOR, shareware = true),
        Release(25833456, 0xF21A6B35, KnownGame.SHADOW_WARRIOR, shareware = true),
        Release(26056769, 0x08A7FA1F, KnownGame.SHADOW_WARRIOR, shareware = true),
        Release(26056769, 0x4227F535, KnownGame.SHADOW_WARRIOR, shareware = true),
        // Shadow Warrior add-ons
        Release(48698128, 0xA9AAA7B7, KnownGame.SW_WANTON),
        Release(48698128, 0x8B6E8011, KnownGame.SW_WANTON),
        Release(9562689, 0x39893EF4, KnownGame.SW_WANTON),
        Release(12499012, 0xA1A65BE8, KnownGame.SW_TWIN_DRAGON),
        Release(6236287, 0xB5B71277, KnownGame.SW_TWIN_DRAGON),
        Release(6235578, 0xACC8DCDE, KnownGame.SW_TWIN_DRAGON),
        // Redneck Rampage, and Rides Again (same file name, different game)
        Release(141174222, 0x19D9BC79, KnownGame.REDNECK),
        Release(191798609, 0x958018C6, KnownGame.REDNECK_RIDES_AGAIN),
        // PowerSlave (US) and Exhumed (Europe): the same game under two names
        Release(27020745, 0x303CBD89, KnownGame.EXHUMED),
        Release(27108170, 0xE3B172F1, KnownGame.EXHUMED),
        Release(27020745, 0x1D8C7645, KnownGame.EXHUMED),
        // NAM, NAPALM, WWII GI, Platoon Leader
        Release(43448927, 0x75C1F07B, KnownGame.NAM),
        Release(44365728, 0x3DE1589A, KnownGame.NAPALM),
        Release(77939508, 0x907B82BF, KnownGame.WW2GI),
        Release(37852572, 0xD1ED8C0C, KnownGame.PLATOON_LEADER),
    )

    /** The sizes in [RELEASES], to rule out most files without reading them. */
    private val SIZES = RELEASES.map { it.size }.toSet()

    /**
     * Main files of games we may not have the exact release of, by name (upper case).
     * Raze still checks them itself when the game starts.
     */
    private val byName = mapOf(
        "DUKE3D.GRP" to KnownGame.DUKE3D,
        "BLOOD.RFF" to KnownGame.BLOOD,
        "SW.GRP" to KnownGame.SHADOW_WARRIOR,
        "REDNECK.GRP" to KnownGame.REDNECK,
        "STUFF.DAT" to KnownGame.EXHUMED,
        "NAM.GRP" to KnownGame.NAM,
        "WW2GI.GRP" to KnownGame.WW2GI,
    )

    /**
     * Add-ons by their usual file name, used only when a file's size and CRC aren't in the table
     * (a release we don't have listed). Never used to pick where to copy a folder from: an
     * add-on alone is not a game folder.
     */
    private val addOnsByName = mapOf(
        "DUKEDC.GRP" to KnownGame.DUKE_DC,
        "VACATION.GRP" to KnownGame.DUKE_CARIBBEAN,
        "NWINTER.GRP" to KnownGame.DUKE_NUCLEAR_WINTER,
        "TD.GRP" to KnownGame.SW_TWIN_DRAGON,
        "WT.GRP" to KnownGame.SW_WANTON,
        "NAPALM.GRP" to KnownGame.NAPALM,
    )

    /**
     * Two add-ons aren't one file, but extra files *inside the main game's folder*. We
     * recognise them by one file that only they have, when the main game sits next to it.
     */
    private val markers = mapOf(
        "CRYPTIC.INI" to ("BLOOD.RFF" to KnownGame.BLOOD_CRYPTIC),
        // Raze also finds Cryptic Passage zipped, as cryptic.zip beside the game.
        "CRYPTIC.ZIP" to ("BLOOD.RFF" to KnownGame.BLOOD_CRYPTIC),
        "GAME66.CON" to ("REDNECK.GRP" to KnownGame.REDNECK_ROUTE66),
    )

    /** Whether [name] is the usual name of a game's main file (DUKE3D.GRP, BLOOD.RFF...), not an add-on or a mod. */
    fun isMainFileName(name: String): Boolean = name.uppercase() in byName

    /** File names worth a look (upper case): everything in the tables above. */
    fun isCandidateName(name: String): Boolean {
        val upper = name.uppercase()
        val ext = upper.substringAfterLast('.', "")
        return ext == "GRP" || ext == "RFF" || upper in byName || upper in markers ||
            upper == KnownGame.PLATOON_LEADER.fileName
    }

    /** A game [file] was recognised as, whether that is certain ([exact]: its size and CRC32 match a known release, or it is a marker add-on), and whether it is a shareware or demo release. */
    data class Match(val game: KnownGame, val exact: Boolean, val shareware: Boolean = false)

    /**
     * Which Build game [file] is the main file of, or null. [fileName] is the name to judge it
     * by: the file's own name, except during an import, when the file is still a temporary
     * copy and the name is the one it had where you picked it. [crcOf] works out a file's
     * CRC32; tests can pass a stand-in so they don't need 40 MB test files.
     */
    fun identify(file: File, fileName: String = file.name, crcOf: (File) -> Long = ::crc32): KnownGame? =
        match(file, fileName, crcOf)?.game

    /**
     * Like [identify], but also says how sure it is. A file with a known size and CRC is exact;
     * one that only has a game's usual name is a guess. Raze itself only accepts the exact
     * ones, so when a folder holds both (Steam's Shadow Warrior has a top-level SW.GRP Raze
     * doesn't know, and the real one in classic/), the library prefers the exact one.
     */
    fun match(file: File, fileName: String = file.name, crcOf: (File) -> Long = ::crc32): Match? {
        val name = fileName.uppercase()
        markers[name]?.let { (mainFile, game) ->
            // The game's own folder, or the one above: Raze also takes the add-on in a
            // subfolder called "cryptic" next to BLOOD.RFF.
            val siblings = (file.parentFile?.list()?.toList().orEmpty() + file.parentFile?.parentFile?.list()?.toList().orEmpty())
                .map { it.uppercase() }
            return if (mainFile in siblings) Match(game, exact = true) else null
        }
        if (!isCandidateName(name)) return null
        val size = file.length()
        if (size in SIZES) {
            val crc = crcOf(file)
            RELEASES.firstOrNull { it.size == size && it.crc == crc }?.let { return Match(it.game, exact = true, shareware = it.shareware) }
        }
        // A name-only guess needs a plausible size: Steam's Shadow Warrior folder has an 840 KB
        // stuff.dat that is not PowerSlave's 27 MB one. Real main files are all over 1 MB.
        if (size < 1_000_000) return null
        // REDNECK.GRP of a size we don't know: could be either game, so say the first one.
        return (byName[name] ?: addOnsByName[name])?.let { Match(it, exact = false) }
    }

    private val crcCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * [crc32], remembering the answer for a file of the same path, size and "last changed" time.
     * Nothing in the file changed if none of those did, so the 45 MB isn't read again.
     */
    fun cachedCrc32(file: File): Long =
        crcCache.getOrPut("${file.absolutePath}|${file.length()}|${file.lastModified()}") { crc32(file) }

    /** The file's CRC32, reading it in 64 KB pieces. */
    fun crc32(file: File): Long {
        val crc = CRC32()
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                crc.update(buffer, 0, count)
            }
        }
        return crc.value
    }

    /** Whether [header] (a file's first bytes) is a Build "group file" (.grp): it starts with "KenSilverman". */
    fun isGroupFile(header: ByteArray): Boolean =
        header.size >= 12 && String(header, 0, 12, Charsets.US_ASCII) == "KenSilverman"
}
