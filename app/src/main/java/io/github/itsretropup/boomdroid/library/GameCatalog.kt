package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.KnownGame.*
import java.io.File

/**
 * WHY THIS FILE EXISTS (milestone G1)
 *
 * The list behind the Games screen: every game BoomDroid can play, whether you have it or not,
 * and what state it's in. The screen itself (ui/GamesScreen.kt) only draws what this says.
 *
 * It's plain Kotlin with no Android code, so GameCatalogTest can check the rules on a computer.
 *
 * The rules Alex chose (2026-12-19):
 *  - Every compatible game is listed, under the Doom, Build, Wolfenstein and Quake headings.
 *    Y on the screen switches to "only my games" ([rows] with onlyMine = true).
 *  - A game and its shareware are two rows ("Doom" and "Doom shareware"). The shareware row
 *    hides once you have the full game, so the list doesn't offer you what you already have.
 *  - No store links: a missing game you have to buy shows only Import and the file to look for.
 */

/** Where a game comes from, which decides the buttons on its row. */
enum class GameSource {
    /** A game you buy (Doom II, Blood, Quake): Import only. */
    BUY,
    /** A free game (Freedoom, LibreQuake): Download (from G2) or Import. */
    FREE,
    /** An official shareware or demo episode: Download (from G2) or Import. */
    SHAREWARE,
}

/**
 * One row of the list.
 *
 * @param id unique per row: the game's name, plus "-shareware" for a shareware row.
 * @param game the game this row is about. A shareware row has the same [game] as the full
 *   game (doom1.wad plays as Doom), and [sharewareRow] tells them apart.
 * @param fileHint the file BoomDroid looks for, so you know what to find.
 */
data class CatalogEntry(
    val id: String,
    val game: KnownGame,
    val title: String,
    val detail: String,
    val source: GameSource,
    val fileHint: String,
    val sharewareRow: Boolean = false,
)

enum class GameStatus {
    /** Its files are in your BoomDroid folder: ready to make a profile with. */
    READY,
    /** Not found. */
    MISSING,
    /** An add-on whose main game is missing (Duke Caribbean without Duke Nukem 3D). */
    NEEDS_BASE,
}

/** A row as the screen shows it: the entry, its status, and the files found for it (when ready). */
data class CatalogRow(val entry: CatalogEntry, val status: GameStatus, val found: FoundGame?)

object GameCatalog {

    private val FREE_GAMES = setOf(FREEDOOM1, FREEDOOM2, LIBREQUAKE, HACX)

    /**
     * Shareware that BoomDroid already knows as a game of its own (its files differ from the
     * full game's), with the full game it stands in for. Their row hides once you have that.
     */
    private val SHAREWARE_GAMES = mapOf(WOLF3D_SHAREWARE to WOLF3D, SPEAR_DEMO to SPEAR, QUAKE_SHAREWARE to QUAKE)

    /**
     * Shareware that looks like the full game (doom1.wad is recognised as Doom), which gets an
     * extra row of its own right after the full game's: its title, detail and usual file.
     */
    private val SHAREWARE_ROWS = mapOf(
        DOOM to Triple("Doom shareware", "Episode 1 · Free to try", "doom1.wad"),
        DUKE3D to Triple("Duke Nukem 3D shareware", "Episode 1 · Free to try", "DUKE3D.GRP"),
        SHADOW_WARRIOR to Triple("Shadow Warrior shareware", "Free to try", "SW.GRP"),
    )

    /** Every row, in the order of the list: the KnownGame order, each shareware row after its game. */
    val entries: List<CatalogEntry> = KnownGame.entries.flatMap { game ->
        val source = when (game) {
            in FREE_GAMES -> GameSource.FREE
            in SHAREWARE_GAMES -> GameSource.SHAREWARE
            else -> GameSource.BUY
        }
        val own = CatalogEntry(game.name, game, game.title, game.kicker, source, game.fileName)
        val shareware = SHAREWARE_ROWS[game]?.let { (title, detail, file) ->
            CatalogEntry("${game.name}-shareware", game, title, detail, GameSource.SHAREWARE, file, sharewareRow = true)
        }
        listOfNotNull(own, shareware)
    }

    /**
     * True when a game comes as a whole folder (Build, Wolfenstein, Quake), so Import should
     * open Android's folder picker. Doom-family games are one WAD file: the file picker.
     */
    fun importsAsFolder(game: KnownGame): Boolean = game.family != GameFamily.DOOM

    /**
     * The rows to show, given the games the library [found]. With [onlyMine], only the games
     * you have (READY). Shareware rows whose full game you have are always left out.
     */
    fun rows(found: List<FoundGame>, onlyMine: Boolean = false): List<CatalogRow> {
        val byGame = found.associateBy { it.game }

        fun readyAsFull(game: KnownGame): Boolean = byGame[game]?.let { !it.shareware } == true

        fun status(entry: CatalogEntry): GameStatus {
            val hit = byGame[entry.game]
            val ready = if (entry.sharewareRow) hit?.shareware == true else hit != null && (!hit.shareware || entry.game !in SHAREWARE_ROWS)
            return when {
                ready -> GameStatus.READY
                entry.game.requires?.let { !readyAsFull(it) } == true -> GameStatus.NEEDS_BASE
                else -> GameStatus.MISSING
            }
        }

        return entries
            .filterNot { entry ->
                // You have the full game: its shareware is no use any more.
                (entry.sharewareRow && readyAsFull(entry.game)) ||
                    SHAREWARE_GAMES[entry.game]?.let { readyAsFull(it) } == true
            }
            .map { entry ->
                val status = status(entry)
                CatalogRow(entry, status, if (status == GameStatus.READY) byGame[entry.game] else null)
            }
            .filter { !onlyMine || it.status == GameStatus.READY }
    }

    /**
     * What "Remove" deletes for a game found at [file]: the item straight inside [iwads] that
     * holds it. A Doom WAD sits right in iwads/, so that's the file itself; a Build, Wolfenstein
     * or Quake game is a folder (iwads/Blood/), so it's that whole folder. Null if [file]
     * isn't inside [iwads] at all, which Remove then refuses.
     *
     * Why not just the one file? A Build game is dozens of files, and deleting only BLOOD.RFF
     * would leave 200 MB behind that no longer counts as a game.
     */
    fun removalTarget(iwads: File, file: File): File? {
        val root = iwads.canonicalFile
        var item = file.canonicalFile
        while (true) {
            val parent = item.parentFile ?: return null
            if (parent == root) return item
            item = parent
        }
    }

    /**
     * The other games that live inside [target] and would go with it (Duke Nukem 3D's folder
     * also holds its add-ons, Quake's holds the mission packs). Remove lists them before you
     * confirm, so nothing disappears by surprise.
     */
    fun alsoRemoved(target: File, game: KnownGame, found: List<FoundGame>): List<KnownGame> {
        val root = target.canonicalPath + File.separator
        return found.filter { it.game != game && (it.file.canonicalPath + File.separator).startsWith(root) }.map { it.game }
    }
}
