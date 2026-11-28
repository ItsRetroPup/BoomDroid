package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import io.github.itsretropup.boomdroid.engine.Engine
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.KnownGame
import java.io.File

/**
 * Turns the library scan (the games really found in your BoomDroid folder) into the cards the
 * two tabs show.
 *
 * Until profiles arrive in milestone 5, Home shows a stand-in: a Classic (Chocolate Doom) and
 * a Modern (UZDoom) pin for every game found, the two profiles every hub will start with.
 * Keeping the shapes (GameCard, PinnedProfile) the same means the screens won't need to change.
 */

/** One base game on the Games tab. */
data class GameCard(
    val title: String,
    /** Small line above the hero title, e.g. the game's subtitle. */
    val kicker: String,
    /** Line under the hero title. */
    val summary: String,
    /** Two colours for the placeholder cover and the hero glow, until real box art (milestone 6). */
    val artTop: Color,
    val artBottom: Color,
    /** The "+ Add game" card at the end of the row looks and behaves differently. */
    val isAddCard: Boolean = false,
)

/** One pinned profile on the Home tab. */
data class PinnedProfile(
    val name: String,
    val game: String,
    val engine: String,
    val modCount: Int,
    val lastPlayed: String,
    val artTop: Color,
    val artBottom: Color,
    /** The game file this pin starts. */
    val iwad: File? = null,
) {
    /** "UZDoom · 2 mods", "Chocolate Doom" (no mods: nothing to say). */
    val details: String
        get() = when (modCount) {
            0 -> engine
            1 -> "$engine · 1 mod"
            else -> "$engine · $modCount mods"
        }
}

object LibraryCards {

    /** The placeholder art colours for each game, until real box art (milestone 6). */
    private fun colours(game: KnownGame): Pair<Color, Color> = when (game) {
        KnownGame.DOOM -> Color(0xFF7A2410) to Color(0xFF2A0C06)
        KnownGame.DOOM2 -> Color(0xFF8A3A0C) to Color(0xFF2B0D05)
        KnownGame.TNT -> Color(0xFF4B2560) to Color(0xFF160B1C)
        KnownGame.PLUTONIA -> Color(0xFF24553A) to Color(0xFF0A1A10)
        KnownGame.FREEDOOM1 -> Color(0xFF1F4466) to Color(0xFF0A1522)
        KnownGame.FREEDOOM2 -> Color(0xFF2B3A70) to Color(0xFF0D1126)
    }

    /** One cover per game found, then the "Add game" card, which tells you where files go. */
    fun games(found: List<FoundGame>, folder: File): List<GameCard> =
        found.map { (game, file) ->
            val (top, bottom) = colours(game)
            GameCard(game.title, game.kicker, "Classic and Modern profiles · ${file.name}", top, bottom)
        } + GameCard(
            "Add game", "Your library", "Copy doom.wad, doom2.wad, tnt.wad or plutonia.wad into ${folder.name}/iwads",
            Color(0xFF2A2D33), Color(0xFF15171B), isAddCard = true,
        )

    /** The stand-in pins: Classic and Modern for every game found. */
    fun pins(found: List<FoundGame>): List<PinnedProfile> =
        found.flatMap { (game, file) ->
            val (top, bottom) = colours(game)
            listOf(
                PinnedProfile("Classic", game.title, Engine.CHOCOLATE_DOOM.displayName, 0, "never", top, bottom, file),
                PinnedProfile("Modern", game.title, Engine.UZDOOM.displayName, 0, "never", top, bottom, file),
            )
        }
}
