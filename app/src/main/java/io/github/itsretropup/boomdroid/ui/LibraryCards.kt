package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Profile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Turns your profiles into the cards the home page shows.
 */

/** One card on the home page: a profile, or the "+ New profile" card at the end. */
data class GameCard(
    val title: String,
    /** Small line above the hero title, e.g. the game's subtitle. */
    val kicker: String,
    /** Line under the hero title. */
    val summary: String,
    /** Two colours for the placeholder cover and the hero glow, until real box art (milestone 6). */
    val artTop: Color,
    val artBottom: Color,
    /** The "+ New profile" card at the end of the row looks and behaves differently. */
    val isAddCard: Boolean = false,
    /** The profile this card starts (null for the "+ New profile" card). */
    val profile: Profile? = null,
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
        KnownGame.HERETIC -> Color(0xFF7A5A14) to Color(0xFF241906)
        KnownGame.HEXEN -> Color(0xFF2E4A5C) to Color(0xFF0C1620)
        KnownGame.STRIFE -> Color(0xFF6A3E22) to Color(0xFF21120A)
        KnownGame.CHEX -> Color(0xFF3F7A2E) to Color(0xFF0F2410)
        KnownGame.FREEDOOM1 -> Color(0xFF1F4466) to Color(0xFF0A1522)
        KnownGame.FREEDOOM2 -> Color(0xFF2B3A70) to Color(0xFF0D1126)
    }

    /**
     * One card per profile, then "+ New profile". A profile's cover is its own picture if it
     * has one, otherwise its game's art ([art]), otherwise a name card in the game's colours.
     */
    fun profiles(profiles: List<Profile>, art: Map<KnownGame, ArtSource>, root: java.io.File): List<GameCard> =
        profiles.map { profile ->
            val (top, bottom) = colours(profile.game)
            val mods = profile.mods.count { it.enabled }
            GameCard(
                title = profile.name,
                kicker = "${profile.game.title} · ${profile.engine.displayName}",
                summary = (if (mods == 0) "No mods" else plural(mods, "mod")) + " · played " + whenPlayed(profile.lastPlayed),
                artTop = top, artBottom = bottom,
                profile = profile,
                art = Art.forProfile(root, profile.id, art[profile.game]),
            )
        } + GameCard(
            "New profile", "Your library", "Pick a game, an engine, mods and box art",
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
