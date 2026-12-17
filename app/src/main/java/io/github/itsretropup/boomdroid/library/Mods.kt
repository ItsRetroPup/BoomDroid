package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.util.zip.ZipFile

/**
 * One mod found in the BoomDroid folder.
 *
 * @param path where it is, relative to mods/ ("doom2/brutalv21.pk3"). Profiles remember mods by
 *   this path, so the whole BoomDroid folder can move and they still match.
 * @param game the game whose folder it's in (mods/doom2/ is Doom II's), or null for a "loose"
 *   mod sitting straight in mods/, which no hub shows until you move it into a game's folder.
 * @param uzdoomOnly why Chocolate Doom can't load it ("PK3 files need UZDoom"), or null if it can.
 * @param wrapped for a ZIP that only holds other mod files (Brutal Doom's download is a ZIP with
 *   the real brutal22test6.pk3 inside), their names. No engine can load such a ZIP: see [Mods.wrappedMods].
 */
data class ModFile(
    val path: String,
    val file: File,
    val sizeBytes: Long,
    val uzdoomOnly: String?,
    val game: KnownGame?,
    val wrapped: List<String> = emptyList(),
) {
    val name: String get() = file.name
    val type: String get() = if (file.isDirectory) "Folder" else file.extension.uppercase()

    /** Is this a user level (.map) for a Build game? Those are offered as "Start on this map", not as mods. */
    val isMap: Boolean get() = file.isFile && file.extension.equals("map", ignoreCase = true)

    /** Is this a DeHackEd patch? Those load with -deh instead of -file. */
    val isPatch: Boolean get() = file.isFile && file.extension.lowercase() in Mods.PATCHES

    /** Why [engine] can't load this mod, or null if it can. */
    fun problemWith(engine: Engine): String? = when {
        wrapped.isNotEmpty() -> "The real mod (${wrapped.joinToString(", ") { it.substringAfterLast('/') }}) is packed inside this ZIP. Import the ZIP again to unpack it"
        engine == Engine.CHOCOLATE_DOOM -> uzdoomOnly
        else -> null
    }
}

/**
 * Finds the mods. Each game has its own folder inside mods/, named after the game
 * (mods/doom, mods/doom2, mods/tnt, mods/plutonia, mods/freedoom1, mods/freedoom2), and a
 * game's hub shows exactly what's in its folder. Alex chose this over BoomDroid guessing from
 * the files, which put every weapons mod in every hub.
 *
 * For each mod it also works out whether Chocolate Doom can load it, or whether it needs UZDoom.
 */
object Mods {

    /** File types BoomDroid treats as mods. */
    val EXTENSIONS = setOf("wad", "pk3", "pk7", "zip", "deh", "bex")

    /** DeHackEd patches (.deh, and .bex, Boom's extended kind). */
    val PATCHES = setOf("deh", "bex")

    /** What Raze loads: packs, game scripts, definition files, and single user levels (shown as "Start on this map"). */
    val BUILD_EXTENSIONS = setOf("grp", "zip", "pk3", "pk7", "con", "def", "map")

    /** The file types a mod for [family] can have. */
    /** What ECWolf loads: the same packs and WADs as UZDoom, but no DeHackEd patches (those are Doom-only). */
    val WOLF_EXTENSIONS = EXTENSIONS - PATCHES

    fun extensionsFor(family: GameFamily): Set<String> = when (family) {
        GameFamily.BUILD -> BUILD_EXTENSIONS
        GameFamily.WOLF -> WOLF_EXTENSIONS
        else -> EXTENSIONS
    }

    /** Zip-style packages: only ZDoom-family engines like UZDoom understand them. */
    private val PACKAGES = setOf("pk3", "pk7", "zip")

    /**
     * Lumps that only ZDoom-family engines understand. A WAD with any of them uses features the
     * 1993 engine never had (new monsters and weapons, scripts, modern map format).
     */
    private val ZDOOM_LUMPS = listOf("DECORATE", "ZSCRIPT", "ZMAPINFO", "GLDEFS", "TEXTMAP", "SNDINFO", "KEYCONF", "LOCKDEFS")

    /** A game's own mods folder. */
    fun folderFor(root: File, game: KnownGame) = File(root, "mods/${game.folder}")

    /**
     * Every mod: those in each game's folder, then the loose ones straight in mods/.
     * Call from a background thread: it opens files.
     */
    fun scan(root: File): List<ModFile> {
        val mods = File(root, "mods")
        val gameFolders = KnownGame.entries.map { it.folder }.toSet()
        val perGame = KnownGame.entries.flatMap { game ->
            entries(folderFor(root, game), extensionsFor(game.family)).mapNotNull { inspectOrNull(it, it.relativeTo(mods).path, game) }
        }
        val loose = entries(mods, EXTENSIONS + BUILD_EXTENSIONS)
            .filterNot { it.isDirectory && it.name in gameFolders }  // the game folders themselves
            .mapNotNull { inspectOrNull(it, it.relativeTo(mods).path, null) }
        return (perGame + loose).sortedBy { it.path.lowercase() }
    }

    /**
     * The mods directly inside [dir]: each mod file, and each folder, which counts as ONE mod.
     *
     * Why not every file at any depth? Some mods come unzipped, as a folder holding zscript,
     * maps/ and so on (KYIV is one). UZDoom loads such a folder like a PK3. Counting the files
     * inside it as separate mods made one mod show up as fourteen (Alex spotted it on the Thor).
     */
    fun entries(dir: File, extensions: Set<String> = EXTENSIONS): List<File> =
        dir.listFiles().orEmpty().filter {
            !it.name.startsWith(".") && !it.name.equals("voices.wad", ignoreCase = true) &&
                (it.isDirectory || it.extension.lowercase() in extensions)
        }

    private fun inspectOrNull(file: File, path: String, game: KnownGame?): ModFile? =
        runCatching { inspect(file, path, game) }.getOrNull()

    fun inspect(file: File, path: String, game: KnownGame?): ModFile {
        // Raze loads whatever Build mod it is given: the "needs UZDoom" checks are about Doom.
        if (game?.family == GameFamily.BUILD) {
            val size = if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()
            return ModFile(path, file, size, null, game)
        }
        if (file.isDirectory) {
            // A folder mod: like an unzipped PK3, so only UZDoom loads it.
            val size = file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            return ModFile(path, file, size, "Folder mods need UZDoom", game)
        }
        val ext = file.extension.lowercase()
        val uzdoomOnly = when (ext) {
            in PACKAGES -> "${ext.uppercase()} files need UZDoom"
            "wad" -> {
                val lumps = WadInspector.lumpNames(file) ?: emptySet()
                ZDOOM_LUMPS.firstOrNull { it in lumps }?.let { "Uses UZDoom features ($it)" }
            }
            else -> null  // .deh patches: Chocolate Doom loads them fine
        }
        val wrapped = if (ext == "zip") wrappedMods(file) else emptyList()
        return ModFile(path, file, file.length(), uzdoomOnly, game, wrapped)
    }

    /** Files that only explain or show off a mod: a ZIP can hold these beside the mod itself. */
    private val EXTRAS = setOf("txt", "md", "nfo", "pdf", "rtf", "htm", "html", "doc", "docx", "url", "png", "jpg", "jpeg", "gif", "bmp")

    /**
     * The mod files packed inside [zip], if that's all it holds; otherwise an empty list.
     *
     * Why this matters: many mods are downloaded as a ZIP with the real mod inside it (Brutal
     * Doom's brutal22test6.zip holds brutal22test6.pk3). UZDoom reads a ZIP as a mod itself, so
     * it only sees what's directly in it. A .pk3 inside a ZIP is just a file it doesn't
     * understand, and the game starts as if there were no mod at all (Alex hit this on the Thor).
     *
     * So a ZIP counts as a "wrapper" when it holds at least one .pk3 or .pk7, and everything
     * else in it is a readme or a picture. A ZIP with anything else (maps/, a ZSCRIPT, a .wad,
     * which UZDoom does open inside a ZIP) is a real mod and is left alone.
     */
    fun wrappedMods(zip: File): List<String> = runCatching {
        ZipFile(zip).use { archive ->
            val files = archive.entries().asSequence().filter { !it.isDirectory }.map { it.name }.toList()
            val mods = files.filter { it.substringAfterLast('.', "").lowercase() in setOf("pk3", "pk7") }
            val rest = files - mods.toSet()
            if (mods.isNotEmpty() && rest.all { it.substringAfterLast('.', "").lowercase() in EXTRAS }) mods else emptyList()
        }
    }.getOrDefault(emptyList())

    /**
     * Takes the mod files out of a wrapper [zip] (see [wrappedMods]) and puts them in [dir],
     * each under its own name (never overwriting). Returns the files it made.
     */
    fun unwrap(zip: File, dir: File): List<File> {
        val inside = wrappedMods(zip)
        if (inside.isEmpty()) return emptyList()
        dir.mkdirs()
        return ZipFile(zip).use { archive ->
            inside.map { name ->
                val target = Importer.freeName(dir, name.substringAfterLast('/'))
                archive.getInputStream(archive.getEntry(name)).use { input -> target.outputStream().use { input.copyTo(it) } }
                target
            }
        }
    }

    /**
     * Moves a loose mod (straight in mods/) into [game]'s folder. Returns its new path inside
     * mods/, or null if it couldn't be moved. Never overwrites: a clash gets "name (2).pk3".
     * Moving within one folder tree is a rename, so it's instant even for a big mod.
     */
    fun moveInto(root: File, mod: ModFile, game: KnownGame): String? {
        val dir = folderFor(root, game).apply { mkdirs() }
        val target = Importer.freeName(dir, mod.name)
        return if (mod.file.renameTo(target)) target.relativeTo(File(root, "mods")).path else null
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
