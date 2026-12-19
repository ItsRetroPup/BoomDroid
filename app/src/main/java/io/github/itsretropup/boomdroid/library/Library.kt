package io.github.itsretropup.boomdroid.library

import java.io.File

/** A game found in the BoomDroid folder: which game, and its file. */
/**
 * A game found in iwads/. [shareware] is true for the free first episode of a game that also
 * has a full version under the same name (Doom's doom1.wad, Duke Nukem 3D's shareware GRP):
 * they play the same way, but the Games screen lists them as two rows (Alex, 2026-12-19).
 */
data class FoundGame(val game: KnownGame, val file: File, val shareware: Boolean = false)

/**
 * The scan that finds your games: everything in iwads/ is opened and identified by
 * [WadInspector]. It only reads each file's small directory, so it's quick enough to run every
 * time BoomDroid comes back to the front (after you copy files over USB, say).
 *
 * Call it from a background thread: it reads files. BoomDroid ships no games of its own (not even
 * the free ones, Freedoom and LibreQuake), so a fresh install finds nothing until you add some.
 */
object Library {

    /**
     * One scan at a time: if BoomDroid comes back to the front while a scan is still running,
     * the second one waits for the first rather than reading the same folders alongside it.
     */
    fun scan(folder: File): List<FoundGame> = synchronized(this) { scanNow(folder) }

    private fun scanNow(folder: File): List<FoundGame> {
        val iwads = File(folder, "iwads").apply { mkdirs() }

        val found = iwads.listFiles().orEmpty()
            .filter { it.isFile && !it.name.endsWith(".partial") && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { file ->
                runCatching { WadInspector.identify(file) }.getOrNull()?.let { FoundGame(it, file, WadInspector.isShareware(file, it)) }
            }
        // One card per game: if you have two copies of doom2.wad, the first (by name) wins, and
        // a full game always wins over its shareware (doom.wad over doom1.wad). sortedBy keeps
        // the order of equal items, so the name order stays among the rest.
        return (found + findBuildGames(iwads) + findWolfGames(iwads) + findQuakeGames(iwads))
            .sortedBy { it.shareware }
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
                runCatching { BuildGames.match(file, crcOf = crcOf) }.getOrNull()?.let { Hit(depth, FoundGame(it.game, file, it.shareware), it.exact) }
            }
            .sortedWith(compareBy({ !it.exact }, { it.found.shareware }, { it.depth }))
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
}
