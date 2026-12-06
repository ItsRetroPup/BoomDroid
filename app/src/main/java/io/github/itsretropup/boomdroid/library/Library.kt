package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File

/** A game found in the BoomDroid folder: which game, and its file. */
data class FoundGame(val game: KnownGame, val file: File)

/**
 * The scan that finds your games: everything in iwads/ is opened and identified by
 * [WadInspector]. It only reads each file's small directory, so it's quick enough to run every
 * time BoomDroid comes back to the front (after you copy files over USB, say).
 *
 * Call it from a background thread: it reads files, and the first time it copies Freedoom.
 */
object Library {

    /**
     * One scan at a time. A scan that copies LibreQuake takes a while; if BoomDroid resumes
     * meanwhile, a second scan used to start copying the same files at the same time, the two
     * tripped over each other's .partial files, and Home stayed on "Getting your library
     * ready" (Q5 test). Now the second one waits, then finds everything already in place.
     */
    fun scan(context: Context, folder: File): List<FoundGame> = synchronized(this) { scanNow(context, folder) }

    private fun scanNow(context: Context, folder: File): List<FoundGame> {
        val iwads = File(folder, "iwads").apply { mkdirs() }
        for (game in KnownGame.entries.filter { it.bundled && it.family == GameFamily.DOOM }) installBundled(context, iwads, game.fileName)
        installLibreQuake(context, iwads)

        val found = iwads.listFiles().orEmpty()
            .filter { it.isFile && !it.name.endsWith(".partial") && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { file -> runCatching { WadInspector.identify(file) }.getOrNull()?.let { FoundGame(it, file) } }
        // One card per game: if you have two copies of doom2.wad, the first (by name) wins.
        return (found + findBuildGames(iwads) + findWolfGames(iwads) + findQuakeGames(iwads))
            .distinctBy { it.game }.sortedBy { it.game.ordinal }
    }

    /** How deep inside iwads/ we look for Build games: iwads/Game/gameroot/classic/SW.GRP is 3 down. */
    private const val BUILD_DEPTH = 4

    /**
     * The Build games in [iwads]. Unlike a Doom game (one WAD file), a Build game is a whole
     * folder, so we look inside the folders too, a few levels down (Steam keeps Shadow Warrior's
     * files in a "gameroot" folder). [crcOf] works out a file's CRC32; the default remembers
     * the answers, because the scan runs every time BoomDroid comes back to the front and
     * reading a 45 MB GRP each time would be slow.
     *
     * When the same game turns up twice (Steam's Shadow Warrior has SW.GRP twice), a file Raze will
     * recognise beats one that only has the right name, and then the copy nearest the top wins. An add-on whose main game isn't there is left out (see
     * [KnownGame.requires]).
     *
     * Plain Kotlin with no Android code, so LibraryTest can run it on a computer.
     */
    fun findBuildGames(iwads: File, crcOf: (File) -> Long = BuildGames::cachedCrc32): List<FoundGame> {
        val files = mutableListOf<Pair<Int, File>>()   // depth, file
        fun walk(dir: File, depth: Int) {
            for (entry in dir.listFiles().orEmpty().sortedBy { it.name.lowercase() }) {
                when {
                    entry.name.startsWith(".") -> Unit
                    entry.isDirectory -> if (depth < BUILD_DEPTH) walk(entry, depth + 1)
                    entry.isFile && BuildGames.isCandidateName(entry.name) -> files += depth to entry
                }
            }
        }
        walk(iwads, 0)

        // Exact matches first, then the nearest the top: Steam's Shadow Warrior has a top-level SW.GRP that
        // Raze doesn't know and the real one in classic/, and Raze needs the real one.
        class Hit(val depth: Int, val found: FoundGame, val exact: Boolean)
        val found = files
            .mapNotNull { (depth, file) ->
                runCatching { BuildGames.match(file, crcOf = crcOf) }.getOrNull()?.let { Hit(depth, FoundGame(it.game, file), it.exact) }
            }
            .sortedWith(compareBy({ !it.exact }, { it.depth }))
            .map { it.found }
            .distinctBy { it.game }
        val have = found.map { it.game }.toSet()
        return found.filter { it.game.requires.let { base -> base == null || base in have } }
    }

    /**
     * The Wolfenstein games in [iwads] (see [WolfGames]). Like a Build game, each is a folder,
     * so we look a few levels down (Steam keeps Wolfenstein 3D in a "base" folder). The copy
     * nearest the top wins. A Spear mission pack is only listed when Spear of Destiny itself
     * is in the same folder, because ECWolf takes the rest of the game from there.
     *
     * Plain Kotlin with no Android code, so WolfGamesTest can run it on a computer.
     */
    fun findWolfGames(iwads: File): List<FoundGame> {
        val found = mutableListOf<Pair<Int, FoundGame>>()   // depth, game
        fun walk(dir: File, depth: Int) {
            for (entry in dir.listFiles().orEmpty().sortedBy { it.name.lowercase() }) {
                when {
                    entry.name.startsWith(".") -> Unit
                    entry.isDirectory -> if (depth < BUILD_DEPTH) walk(entry, depth + 1)
                    entry.isFile -> WolfGames.identify(entry)?.let { found += depth to FoundGame(it, entry) }
                }
            }
        }
        walk(iwads, 0)
        val games = found.sortedBy { it.first }.map { it.second }.distinctBy { it.game }
        return games.filter { item ->
            val base = item.game.requires ?: return@filter true
            File(item.file.parentFile, base.fileName).let { sibling ->
                item.file.parentFile?.list().orEmpty().any { it.equals(sibling.name, ignoreCase = true) }
            }
        }
    }

    /**
     * The Quake games in [iwads], found by their pak0.pak (see [QuakeGames]), a few levels down
     * (Steam's 2021 edition is iwads/Quake/rerelease/id1/pak0.pak, 3 down). The copy nearest the
     * top wins, so the original Quake beats a second copy elsewhere.
     *
     * Plain Kotlin with no Android code, so QuakeGamesTest can run it on a computer.
     */
    fun findQuakeGames(iwads: File): List<FoundGame> {
        val found = mutableListOf<Pair<Int, FoundGame>>()   // depth, game
        fun walk(dir: File, depth: Int) {
            for (entry in dir.listFiles().orEmpty().sortedBy { it.name.lowercase() }) {
                when {
                    entry.name.startsWith(".") -> Unit
                    entry.isDirectory -> if (depth < BUILD_DEPTH) walk(entry, depth + 1)
                    entry.isFile && QuakeGames.isMarkerName(entry.name) ->
                        QuakeGames.identify(entry)?.let { found += depth to FoundGame(it, entry) }
                }
            }
        }
        walk(iwads, 0)
        return found.sortedBy { it.first }.map { it.second }.distinctBy { it.game }
    }

    /** The Freedoom release inside the APK. Must match freedoomVersion in app/build.gradle.kts. */
    private const val FREEDOOM_VERSION = "0.13.0"

    /**
     * Copies a bundled Freedoom WAD out of the APK into iwads/.
     *
     * Why copy? Assets live *inside* the APK, which is a zip file. Kotlin can read them through
     * Android's AssetManager, but the C engines use plain `fopen()`, which needs a real file.
     *
     * Only copied when missing, or when the APK carries a different Freedoom release. A small
     * stamp file (.freedoom1.wad.version) remembers which release was copied. This used to
     * recopy after every app update, which made the first launch after an update sit on a
     * blank screen for half a minute while 57 MB copied (seen on the Thor).
     */
    private fun installBundled(context: Context, iwads: File, fileName: String) {
        val target = File(iwads, fileName)
        val stamp = File(iwads, ".$fileName.version")
        if (target.exists() && stamp.exists() && stamp.readText().trim() == FREEDOOM_VERSION) return
        // A copy from before the stamp existed is kept if it's complete (same size as the APK's).
        if (target.exists() && !stamp.exists() && target.length() == assetLength(context, fileName)) {
            stamp.writeText(FREEDOOM_VERSION)
            return
        }

        // Copy to a temporary name, then rename. Renaming is instant, so if the copy is cut
        // short (app killed, storage full) we never leave half a WAD behind for the engine.
        val partial = File(iwads, "$fileName.partial")
        context.assets.open("freedoom/$fileName").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        target.delete()
        if (!partial.renameTo(target)) error("Could not save $fileName")
        stamp.writeText(FREEDOOM_VERSION)
    }

    /** The LibreQuake release inside the APK. Must match libreQuakeVersion in app/build.gradle.kts. */
    private const val LIBREQUAKE_VERSION = "0.09-beta+sounds"  // +sounds: our five fixes, so older copies get them

    /**
     * Copies the bundled LibreQuake (assets/librequake/id1/...) into iwads/LibreQuake/, the same
     * way as Freedoom: only when missing or a different release, each file through a .partial
     * name. The stamp file is also how [QuakeGames] tells LibreQuake from Quake, since both have
     * id1/pak0.pak and pak1.pak.
     */
    private fun installLibreQuake(context: Context, iwads: File) {
        val root = File(iwads, "LibreQuake")
        val stamp = File(root, QuakeGames.LIBREQUAKE_STAMP)
        if (stamp.exists() && stamp.readText().trim() == LIBREQUAKE_VERSION) return
        if (context.assets.list("librequake").isNullOrEmpty()) return
        fun copy(asset: String, target: File) {
            val children = context.assets.list(asset).orEmpty()
            if (children.isNotEmpty()) {
                target.mkdirs()
                for (child in children) copy("$asset/$child", File(target, child))
                return
            }
            val partial = File(target.parentFile, target.name + ".partial")
            context.assets.open(asset).use { input -> partial.outputStream().use { input.copyTo(it) } }
            target.delete()
            if (!partial.renameTo(target)) error("Could not save ${target.name}")
        }
        copy("librequake", root)
        stamp.writeText(LIBREQUAKE_VERSION)
    }

    /** The size of a bundled WAD inside the APK, by reading it through (only done once). */
    private fun assetLength(context: Context, fileName: String): Long =
        context.assets.open("freedoom/$fileName").use { input ->
            val buffer = ByteArray(1 shl 16)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
            }
            total
        }
}
