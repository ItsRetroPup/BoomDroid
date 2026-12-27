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
        KnownGame.HACX -> Color(0xFF1A4FA8) to Color(0xFF07152E)
        KnownGame.FREEDOOM1 -> Color(0xFF1F4466) to Color(0xFF0A1522)
        KnownGame.FREEDOOM2 -> Color(0xFF2B3A70) to Color(0xFF0D1126)
        // The Build games take their colours from the games: Duke's yellow-orange, Blood's crimson,
        // Shadow Warrior's red, and so on. An add-on is a shade of its main game.
        KnownGame.DUKE3D -> Color(0xFFB8690C) to Color(0xFF301A03)
        KnownGame.DUKE_DC -> Color(0xFF9A5A10) to Color(0xFF2A1805)
        KnownGame.DUKE_CARIBBEAN -> Color(0xFF1E6A7A) to Color(0xFF08222A)
        KnownGame.DUKE_NUCLEAR_WINTER -> Color(0xFF3E6A8C) to Color(0xFF0E1E2B)
        KnownGame.BLOOD -> Color(0xFF9A1226) to Color(0xFF2A0508)
        KnownGame.BLOOD_CRYPTIC -> Color(0xFF6E1236) to Color(0xFF200510)
        KnownGame.SHADOW_WARRIOR -> Color(0xFFA8302A) to Color(0xFF2B0A08)
        KnownGame.SW_WANTON -> Color(0xFF8A2E44) to Color(0xFF260A12)
        KnownGame.SW_TWIN_DRAGON -> Color(0xFF8A3A1E) to Color(0xFF260F08)
        KnownGame.REDNECK -> Color(0xFF8A5A2E) to Color(0xFF261A0C)
        KnownGame.REDNECK_RIDES_AGAIN -> Color(0xFF7A6228) to Color(0xFF241D0A)
        KnownGame.REDNECK_ROUTE66 -> Color(0xFF8A4A24) to Color(0xFF26140A)
        KnownGame.EXHUMED -> Color(0xFF9A7A30) to Color(0xFF2A210B)
        KnownGame.NAM -> Color(0xFF5A6830) to Color(0xFF181C0C)
        KnownGame.NAPALM -> Color(0xFF6A5A2E) to Color(0xFF201A0B)
        KnownGame.WW2GI -> Color(0xFF455238) to Color(0xFF131810)
        KnownGame.PLATOON_LEADER -> Color(0xFF55553E) to Color(0xFF1A1A10)
        // Wolfenstein (picked by Alex, Wolf plan Q2): steel blue like Wolf3D's stone walls, deep red
        // for Spear of Destiny and its missions, green for Noah's Ark.
        KnownGame.WOLF3D -> Color(0xFF2F5FA8) to Color(0xFF0B1A30)
        KnownGame.WOLF3D_SHAREWARE -> Color(0xFF2A5290) to Color(0xFF0A172A)
        KnownGame.SPEAR -> Color(0xFF9C1F1F) to Color(0xFF2A0707)
        KnownGame.SPEAR_RETURN -> Color(0xFF8A2430) to Color(0xFF26080C)
        KnownGame.SPEAR_ULTIMATE -> Color(0xFF7A1E3A) to Color(0xFF220810)
        KnownGame.SPEAR_DEMO -> Color(0xFF8A2A2A) to Color(0xFF260A0A)
        KnownGame.NOAH -> Color(0xFF4F8A3A) to Color(0xFF14260E)
        // Quake (Alex, Wolf/Quake plan Q2): rust brown, olive for Scourge, plum for Dissolution.
        KnownGame.QUAKE -> Color(0xFF7A4E2A) to Color(0xFF22150B)
        KnownGame.QUAKE_2021 -> Color(0xFF8A5630) to Color(0xFF26170C)
        KnownGame.QUAKE_SHAREWARE -> Color(0xFF6A4426) to Color(0xFF1E1309)
        KnownGame.LIBREQUAKE -> Color(0xFF3E5A6E) to Color(0xFF0F1820)
        KnownGame.QUAKE_SCOURGE -> Color(0xFF5D6B33) to Color(0xFF1A1E0E)
        KnownGame.QUAKE_DISSOLUTION -> Color(0xFF6B3F63) to Color(0xFF1E111B)
        KnownGame.QUAKE_DOPA -> Color(0xFF6E5A3A) to Color(0xFF1F1910)
        KnownGame.QUAKE_MG1 -> Color(0xFF4E5A66) to Color(0xFF15191D)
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
                // A Quake profile has at most one mod, a folder: show its name.
                summary = (if (profile.quakeMod.isNotEmpty()) "Mod: ${profile.quakeMod}" else if (mods == 0) "No mods" else plural(mods, "mod")) + " · played " + whenPlayed(profile.lastPlayed),
                artTop = top, artBottom = bottom,
                profile = profile,
                art = Art.forProfile(root, profile.id, art[profile.game]),
            )
        } + GameCard(
            "New profile", "Your library", "Pick a game, an engine, mods and box art",
            Color(0xFF2A2D33), Color(0xFF15171B), isAddCard = true,
        )

    /** "1 profile", "3 profiles". */
    fun plural(count: Int, word: String, many: String = "${word}s"): String = if (count == 1) "1 $word" else "$count $many"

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
