package io.github.itsretropup.boomdroid.engine

import android.graphics.Bitmap
import android.graphics.Color
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.WadPictures
import java.io.File

/**
 * WHY THIS FILE EXISTS (milestone S2)
 *
 * Alex wanted the bottom screen to feel like part of the game, not like BoomDroid: the "game
 * skin". For the Doom-engine games it takes two things from your own game files:
 *   - the border picture the game tiles around a small game window (Doom's FLOOR7_2, Doom II's
 *     GRNROCK, Heretic's FLAT513, Hexen's F_022), as the dashboard's background, darkened so
 *     the text stays easy to read;
 *   - an accent colour like the game's status bar: Doom's red numbers, Heretic's gold.
 * Settings > Second screen > Style switches back to BoomDroid's own dark look.
 *
 * Nothing from the games is in the app: if the picture isn't in your files, the dashboard just
 * keeps BoomDroid's style with the game's accent.
 */
class GameSkin(val background: Bitmap?, val accent: Int) {

    companion object {
        /** The border picture names to try, in order, for a game. */
        fun borderFlats(game: KnownGame?): List<String> = when (game) {
            KnownGame.DOOM, KnownGame.FREEDOOM1, KnownGame.CHEX -> listOf("FLOOR7_2")
            KnownGame.HERETIC -> listOf("FLAT513")
            KnownGame.HEXEN -> listOf("F_022")
            else -> listOf("GRNROCK", "FLOOR7_2")
        }

        /** The accent colour: the colour of the game's status bar numbers. */
        fun accent(game: KnownGame?): Int = when (game) {
            KnownGame.HERETIC -> Color.rgb(236, 188, 52)   // gold
            KnownGame.HEXEN -> Color.rgb(214, 170, 96)     // bronze
            KnownGame.HACX -> Color.rgb(64, 200, 230)      // cyan
            KnownGame.CHEX -> Color.rgb(96, 200, 72)       // green
            else -> Color.rgb(232, 36, 24)                 // Doom's red
        }

        /**
         * Reads the skin from the game's WAD files. Slow-ish (opens files), so call it off the
         * main thread. [wads]: the game's files, from its command line.
         */
        fun load(game: KnownGame?, wads: List<File>): GameSkin {
            val pictures = WadPictures(wads)
            val flat = borderFlats(game).firstNotNullOfOrNull { pictures.flat(it) }
            val bitmap = flat?.let { Bitmap.createBitmap(it.pixels, it.width, it.height, Bitmap.Config.ARGB_8888) }
            return GameSkin(bitmap, accent(game))
        }
    }
}
