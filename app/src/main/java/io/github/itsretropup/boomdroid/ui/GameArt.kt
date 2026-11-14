package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.settings.AccentChoice
import io.github.itsretropup.boomdroid.ui.theme.baseAccent

/*
 * How each game looks in the launcher, until real box art arrives in phase 2: a colour, and a
 * short name for its tile.
 */

/** Each game's own colour, picked from its original look (Heretic's green, Hexen's purple...). */
fun gameColor(game: KnownGame): Color = when (game) {
    KnownGame.FREEDOOM1 -> Color(0xFF4F7DFF)   // Freedoom's blue
    KnownGame.FREEDOOM2 -> Color(0xFF3FC1E8)   // a lighter blue, to tell the two apart
    KnownGame.DOOM -> Color(0xFFE5342B)        // Doom red
    KnownGame.DOOM2 -> Color(0xFFFF6A1A)       // hellfire orange
    KnownGame.TNT -> Color(0xFFFFC22E)         // TNT yellow
    KnownGame.PLUTONIA -> Color(0xFF26C6B0)    // Plutonia teal
    KnownGame.HERETIC -> Color(0xFF6CCB3E)     // Heretic green
    KnownGame.HEXEN -> Color(0xFFA66CFF)       // Hexen purple
}

/**
 * The accent for something about [game] (or about no game, like Settings): the game's colour
 * when the player chose "Game colours", otherwise their one colour.
 */
fun accentFor(choice: AccentChoice, game: KnownGame?): Color =
    if (choice == AccentChoice.GAME && game != null) gameColor(game) else baseAccent(choice)

/** What to search SteamGridDB for, to find a game's artwork (Final Doom holds TNT and Plutonia). */
fun searchName(game: KnownGame): String = when (game) {
    KnownGame.FREEDOOM1, KnownGame.FREEDOOM2 -> "Freedoom"
    KnownGame.DOOM -> "Ultimate Doom"
    KnownGame.DOOM2 -> "Doom II"
    KnownGame.TNT, KnownGame.PLUTONIA -> "Final Doom"
    KnownGame.HERETIC -> "Heretic"
    KnownGame.HEXEN -> "Hexen"
}

/** A tile's big name and the smaller line above it: "Doom II", or "Final Doom" over "TNT". */
data class TileName(val name: String, val over: String? = null)

fun tileName(game: KnownGame): TileName = when (game) {
    KnownGame.FREEDOOM1 -> TileName("Phase 1", over = "Freedoom")
    KnownGame.FREEDOOM2 -> TileName("Phase 2", over = "Freedoom")
    KnownGame.DOOM -> TileName("Doom", over = "Ultimate")
    KnownGame.DOOM2 -> TileName("Doom II")
    KnownGame.TNT -> TileName("TNT", over = "Final Doom")
    KnownGame.PLUTONIA -> TileName("Plutonia", over = "Final Doom")
    KnownGame.HERETIC -> TileName("Heretic")
    KnownGame.HEXEN -> TileName("Hexen")
}
