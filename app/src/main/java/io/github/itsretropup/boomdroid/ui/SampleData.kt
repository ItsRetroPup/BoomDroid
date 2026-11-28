package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color

/**
 * Pretend data for milestone 1, so the screens have something to show.
 *
 * In milestone 4 the library scan replaces these lists with the games really found in your
 * BoomDroid folder, and in milestone 5 the pinned profiles come from the profiles you make.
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
    /**
     * Milestone 2 only: the bundled game file this pin can really start ("freedoom1.wad"),
     * or null if it's still pretend. Real profiles (milestone 5) know their own files.
     */
    val bundledIwad: String? = null,
) {
    /** "UZDoom · 2 mods", "Chocolate Doom" (no mods: nothing to say). */
    val details: String
        get() = when (modCount) {
            0 -> engine
            1 -> "$engine · 1 mod"
            else -> "$engine · $modCount mods"
        }
}

object SampleData {
    val games = listOf(
        GameCard("Doom", "Knee-deep in the dead", "2 profiles · never played", Color(0xFF7A2410), Color(0xFF2A0C06)),
        GameCard("Doom II", "Hell on Earth", "3 profiles · last played today", Color(0xFF8A3A0C), Color(0xFF2B0D05)),
        GameCard("TNT: Evilution", "Final Doom", "2 profiles · never played", Color(0xFF4B2560), Color(0xFF160B1C)),
        GameCard("Plutonia", "Final Doom", "2 profiles · never played", Color(0xFF24553A), Color(0xFF0A1A10)),
        GameCard("Freedoom 1", "Free · bundled", "2 profiles · never played", Color(0xFF1F4466), Color(0xFF0A1522)),
        GameCard("Freedoom 2", "Free · bundled", "2 profiles · never played", Color(0xFF2B3A70), Color(0xFF0D1126)),
        GameCard(
            "Add game", "Your library", "Copy game files into the BoomDroid folder, or pick them here",
            Color(0xFF2A2D33), Color(0xFF15171B), isAddCard = true,
        ),
    )

    val pins = listOf(
        PinnedProfile("Classic", "Freedoom 1", "Chocolate Doom", 0, "never", Color(0xFF1F4466), Color(0xFF0A1522), bundledIwad = "freedoom1.wad"),
        PinnedProfile("Classic", "Freedoom 2", "Chocolate Doom", 0, "never", Color(0xFF2B3A70), Color(0xFF0D1126), bundledIwad = "freedoom2.wad"),
        PinnedProfile("Modern", "Freedoom 1", "UZDoom", 0, "never", Color(0xFF1F4466), Color(0xFF0A1522), bundledIwad = "freedoom1.wad"),
        PinnedProfile("Modern", "Freedoom 2", "UZDoom", 0, "never", Color(0xFF2B3A70), Color(0xFF0D1126), bundledIwad = "freedoom2.wad"),
        PinnedProfile("Brutal Doom", "Doom II", "UZDoom", 2, "today at 14:02", Color(0xFFA3360C), Color(0xFF3A1005)),
        PinnedProfile("Classic", "Doom", "Chocolate Doom", 0, "3 days ago", Color(0xFF7A2410), Color(0xFF2A0C06)),
        PinnedProfile("Sigil", "Doom", "UZDoom", 1, "last week", Color(0xFF6A1020), Color(0xFF22060C)),
    )
}
