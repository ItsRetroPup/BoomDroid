package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.util.zip.ZipFile

/**
 * One mod file found in the BoomDroid folder's mods/ (or a folder inside it).
 *
 * @param path where it is, relative to mods/ ("brutalv21.pk3", "maps/eviternity.wad").
 *   Profiles remember mods by this path, so the whole BoomDroid folder can move and they still match.
 * @param uzdoomOnly why Chocolate Doom can't load it ("PK3 files need UZDoom"), or null if it can.
 * @param games which games it is for, or null if it suits any (see [Mods.gamesFor]).
 */
data class ModFile(
    val path: String,
    val file: File,
    val sizeBytes: Long,
    val uzdoomOnly: String?,
    val games: Set<KnownGame>?,
) {
    val name: String get() = file.name
    val type: String get() = file.extension.uppercase()

    /** Is this a DeHackEd patch? Those load with -deh instead of -file. */
    val isPatch: Boolean get() = file.extension.lowercase() in Mods.PATCHES

    /** Why [engine] can't load this mod, or null if it can. */
    fun problemWith(engine: Engine): String? = if (engine == Engine.CHOCOLATE_DOOM) uzdoomOnly else null

    fun suits(game: KnownGame): Boolean = games == null || game in games
}

/**
 * Finds the mods in mods/ and works out two things about each, by looking inside it:
 *  - can Chocolate Doom load it, or does it need UZDoom?
 *  - which games is it for (a Doom II map pack won't work in Doom)?
 */
object Mods {

    /** File types BoomDroid treats as mods. */
    val EXTENSIONS = setOf("wad", "pk3", "pk7", "zip", "deh", "bex")

    /** DeHackEd patches (.deh, and .bex, Boom's extended kind). */
    val PATCHES = setOf("deh", "bex")

    /** Zip-style packages: only ZDoom-family engines like UZDoom understand them. */
    private val PACKAGES = setOf("pk3", "pk7", "zip")

    /**
     * Lumps that only ZDoom-family engines understand. A WAD with any of them uses features the
     * 1993 engine never had (new monsters and weapons, scripts, modern map format).
     */
    private val ZDOOM_LUMPS = listOf("DECORATE", "ZSCRIPT", "ZMAPINFO", "GLDEFS", "TEXTMAP", "SNDINFO", "KEYCONF", "LOCKDEFS")

    /** Every mod in [folder]/mods, sorted by name. Call from a background thread: it opens files. */
    fun scan(folder: File): List<ModFile> {
        val mods = File(folder, "mods")
        return mods.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in EXTENSIONS }
            .mapNotNull { file -> runCatching { inspect(file, file.relativeTo(mods).path) }.getOrNull() }
            .sortedBy { it.path.lowercase() }
            .toList()
    }

    fun inspect(file: File, path: String): ModFile {
        val ext = file.extension.lowercase()
        // The map names inside: from a WAD's lump list, or from a package's maps/ folder.
        val (uzdoomOnly, maps) = when (ext) {
            in PACKAGES -> "${ext.uppercase()} files need UZDoom" to packageMaps(file)
            "wad" -> {
                val lumps = WadInspector.lumpNames(file) ?: emptySet()
                val zdoom = ZDOOM_LUMPS.firstOrNull { it in lumps }
                (zdoom?.let { "Uses UZDoom features ($it)" }) to lumps
            }
            else -> null to emptySet()  // .deh patches: Chocolate Doom loads them fine
        }
        return ModFile(path, file, file.length(), uzdoomOnly, gamesFor(maps))
    }

    /**
     * Which games a mod's maps belong to, from the map names:
     *   MAP01...MAP32  Doom II-style: Doom II, TNT, Plutonia, Freedoom 2
     *   E1M1...E4M9    Doom-style:    Doom, Freedoom 1
     * A mod with no maps (a weapons mod, a music pack) or with both kinds suits every game: null.
     */
    fun gamesFor(names: Set<String>): Set<KnownGame>? {
        val mapStyle = names.any { MAP_XX.matches(it) }
        val episodeStyle = names.any { EXMY.matches(it) }
        return when {
            mapStyle && !episodeStyle -> setOf(KnownGame.DOOM2, KnownGame.TNT, KnownGame.PLUTONIA, KnownGame.FREEDOOM2)
            episodeStyle && !mapStyle -> setOf(KnownGame.DOOM, KnownGame.FREEDOOM1)
            else -> null
        }
    }

    private val MAP_XX = Regex("MAP\\d\\d")
    private val EXMY = Regex("E\\dM\\d")

    /**
     * Map names in a PK3 (a zip): each map is a file in its maps/ folder, like maps/MAP01.wad.
     * PK7 files are 7-Zip archives, which Java can't open, so for those we just don't know (any game).
     */
    private fun packageMaps(file: File): Set<String> {
        if (file.extension.lowercase() == "pk7") return emptySet()
        return ZipFile(file).use { zip ->
            zip.entries().asSequence()
                .map { it.name.replace('\\', '/') }
                .filter { it.startsWith("maps/", ignoreCase = true) }
                .map { it.substringAfterLast('/').substringBefore('.').uppercase() }
                .toSet()
        }
    }

    /**
     * A friendly profile name from a mod's file name: "brutalv21.pk3" -> "Brutal",
     * "DoomMetalVol5.wad" -> "Doom Metal Vol 5", "ancient_aliens.wad" -> "Ancient Aliens".
     * It drops version numbers on the end ("v21", "_v2.1") and splits words.
     */
    fun suggestName(fileName: String): String {
        val words = fileName.substringBeforeLast('.')
            .replace(Regex("[_\\-.]?v\\d+(\\.\\d+)*[a-z]?$", RegexOption.IGNORE_CASE), "")  // trailing version
            .replace(Regex("[_\\-.]+"), " ")
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")   // camelCase -> camel Case
            .replace(Regex("(?<=[A-Za-z])(?=\\d)"), " ")   // Vol5 -> Vol 5
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        return words.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }.ifEmpty { fileName }
    }
}
