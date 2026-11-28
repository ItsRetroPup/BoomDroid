package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.ProfileBook
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Turns the library scan (the games really found in your BoomDroid folder) and your profiles
 * into the covers the launcher shows.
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
    /** Which game this card opens (null for "Add game"). */
    val game: KnownGame? = null,
    /** Its box art (see library/Art.kt), or null for a name card. */
    val art: ArtSource? = null,
)

object LibraryCards {

    /** The placeholder art colours for each game, until real box art (milestone 6). */
    fun colours(game: KnownGame): Pair<Color, Color> = when (game) {
        KnownGame.DOOM -> Color(0xFF7A2410) to Color(0xFF2A0C06)
        KnownGame.DOOM2 -> Color(0xFF8A3A0C) to Color(0xFF2B0D05)
        KnownGame.TNT -> Color(0xFF4B2560) to Color(0xFF160B1C)
        KnownGame.PLUTONIA -> Color(0xFF24553A) to Color(0xFF0A1A10)
        KnownGame.FREEDOOM1 -> Color(0xFF1F4466) to Color(0xFF0A1522)
        KnownGame.FREEDOOM2 -> Color(0xFF2B3A70) to Color(0xFF0D1126)
    }

    /** One cover per game found, then the "Add game" card. */
    fun games(found: List<FoundGame>, book: ProfileBook, art: Map<KnownGame, ArtSource>): List<GameCard> =
        found.map { (game, file) ->
            val (top, bottom) = colours(game)
            val count = book.forGame(game).size
            GameCard(game.title, game.kicker, "${plural(count, "profile")} · ${file.name}", top, bottom, game = game, art = art[game])
        } + GameCard(
            "Add game", "Your library", "Import doom.wad, doom2.wad, tnt.wad or plutonia.wad from this device",
            Color(0xFF2A2D33), Color(0xFF15171B), isAddCard = true,
        )

    /** "1 profile", "3 profiles". */
    fun plural(count: Int, word: String): String = if (count == 1) "1 $word" else "$count ${word}s"

    /** "never", "today 14:02", "yesterday", "12 Nov": when a profile was last played. */
    fun whenPlayed(millis: Long, now: Long = System.currentTimeMillis()): String {
        if (millis <= 0) return "never"
        fun day(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
        val yesterday = now - 24 * 60 * 60 * 1000L
        return when (day(millis)) {
            day(now) -> "today " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
            day(yesterday) -> "yesterday"
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))
        }
    }
}
