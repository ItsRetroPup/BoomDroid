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
 * skin". It takes two things from your own game files (Doom games here; the Build games and
 * Wolfenstein came next, see [buildTile] and [load]):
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

        /**
         * The Build tile each game draws round a shrunken view, read by Raze's own code:
         * Duke's BIGHOLE (1141), Blood's back tile (253), Shadow Warrior's (51). Null: none known.
         */
        fun buildTile(game: KnownGame?): Int? = when (game) {
            KnownGame.DUKE3D, KnownGame.DUKE_DC, KnownGame.DUKE_CARIBBEAN, KnownGame.DUKE_NUCLEAR_WINTER -> 1141
            KnownGame.BLOOD, KnownGame.BLOOD_CRYPTIC -> 253
            KnownGame.SHADOW_WARRIOR, KnownGame.SW_WANTON, KnownGame.SW_TWIN_DRAGON -> 51
            else -> null
        }

        /** Which of ECWolf's palettes a Wolfenstein-engine game uses. */
        fun wolfPalette(game: KnownGame?): String = when (game) {
            KnownGame.SPEAR, KnownGame.SPEAR_DEMO, KnownGame.SPEAR_RETURN, KnownGame.SPEAR_ULTIMATE -> "spearpal.lmp"
            KnownGame.NOAH -> "noahpal.lmp"
            else -> "wolfpal.lmp"
        }

        /** The accent colour: the colour of the game's status bar numbers. */
        fun accent(game: KnownGame?): Int = when (game) {
            KnownGame.DUKE3D, KnownGame.DUKE_DC, KnownGame.DUKE_CARIBBEAN, KnownGame.DUKE_NUCLEAR_WINTER -> Color.rgb(255, 196, 0) // Duke's gold
            KnownGame.BLOOD, KnownGame.BLOOD_CRYPTIC -> Color.rgb(200, 20, 20)        // blood red
            KnownGame.SHADOW_WARRIOR, KnownGame.SW_WANTON, KnownGame.SW_TWIN_DRAGON -> Color.rgb(224, 56, 32)
            KnownGame.EXHUMED -> Color.rgb(222, 170, 60)                               // Egyptian gold
            KnownGame.REDNECK, KnownGame.REDNECK_RIDES_AGAIN, KnownGame.REDNECK_ROUTE66 -> Color.rgb(205, 140, 60)
            KnownGame.NAM, KnownGame.NAPALM, KnownGame.WW2GI, KnownGame.PLATOON_LEADER -> Color.rgb(160, 170, 90)
            KnownGame.WOLF3D, KnownGame.WOLF3D_SHAREWARE -> Color.rgb(252, 212, 0)    // the menus' yellow
            KnownGame.SPEAR, KnownGame.SPEAR_DEMO, KnownGame.SPEAR_RETURN, KnownGame.SPEAR_ULTIMATE -> Color.rgb(220, 40, 40)
            KnownGame.NOAH -> Color.rgb(90, 200, 80)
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
        fun load(game: KnownGame?, wads: List<File>, gameFolder: File? = null, ecwolfPk3: File? = null): GameSkin {
            val picture = when (game?.family) {
                io.github.itsretropup.boomdroid.library.GameFamily.BUILD ->
                    buildTile(game)?.let { tile -> gameFolder?.let { io.github.itsretropup.boomdroid.library.RetroArt.buildTile(it, tile) } }
                // Wolfenstein: its first wall, the grey stone every player remembers.
                io.github.itsretropup.boomdroid.library.GameFamily.WOLF ->
                    if (gameFolder != null && ecwolfPk3 != null) io.github.itsretropup.boomdroid.library.RetroArt.wolfWall(gameFolder, ecwolfPk3, wolfPalette(game)) else null
                else -> WadPictures(wads).let { pictures -> borderFlats(game).firstNotNullOfOrNull { pictures.flat(it) } }
            }
            val bitmap = picture?.let { Bitmap.createBitmap(it.pixels, it.width, it.height, Bitmap.Config.ARGB_8888) }
            return GameSkin(bitmap, accent(game))
        }
    }
}
