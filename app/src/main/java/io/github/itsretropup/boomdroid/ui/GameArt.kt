package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.settings.AccentChoice
import io.github.itsretropup.boomdroid.ui.theme.baseAccent

/*
 * How each game looks in the launcher, until real box art arrives in phase 2: a colour, and a
 * short name for its tile.
 */

/**
 * Each game's own colour, picked from its original look (Heretic's green, Hexen's purple...).
 * The Build games' colours start from the ones Raze itself uses for them (its grpinfo.txt),
 * brightened a little where needed to stand out on our dark background.
 */
fun gameColor(game: KnownGame): Color = when (game) {
    KnownGame.FREEDOOM1 -> Color(0xFF4F7DFF)   // Freedoom's blue
    KnownGame.FREEDOOM2 -> Color(0xFF3FC1E8)   // a lighter blue, to tell the two apart
    KnownGame.DOOM -> Color(0xFFE5342B)        // Doom red
    KnownGame.DOOM2 -> Color(0xFFFF6A1A)       // hellfire orange
    KnownGame.TNT -> Color(0xFFFFC22E)         // TNT yellow
    KnownGame.PLUTONIA -> Color(0xFF26C6B0)    // Plutonia teal
    KnownGame.HERETIC -> Color(0xFF6CCB3E)     // Heretic green
    KnownGame.HEXEN -> Color(0xFFA66CFF)       // Hexen purple
    KnownGame.DUKE3D -> Color(0xFFFFA000)      // Duke yellow-orange
    KnownGame.DUKE_DC -> Color(0xFFFF7A00)     // a deeper orange for the add-ons
    KnownGame.DUKE_CARIBBEAN -> Color(0xFF8F8FFF)      // Raze's Caribbean lilac-blue
    KnownGame.DUKE_NUCLEAR_WINTER -> Color(0xFFA9C7E8) // snowy blue-grey
    KnownGame.BLOOD -> Color(0xFFD0102E)       // Blood crimson
    KnownGame.BLOOD_CRYPTIC -> Color(0xFFB0185A)       // Cryptic Passage's darker red-purple
    KnownGame.SHADOW_WARRIOR -> Color(0xFFE53935)      // Shadow Warrior red
    KnownGame.SW_WANTON -> Color(0xFFFF6E5A)
    KnownGame.SW_TWIN_DRAGON -> Color(0xFFE8622A)
    KnownGame.REDNECK -> Color(0xFFC8875A)     // rusty brown
    KnownGame.REDNECK_RIDES_AGAIN -> Color(0xFFD9944A)
    KnownGame.REDNECK_ROUTE66 -> Color(0xFFE6B070)
    KnownGame.EXHUMED -> Color(0xFFFFD23F)     // PowerSlave's Egyptian gold
    KnownGame.NAM -> Color(0xFFADA332)         // olive drab
    KnownGame.NAPALM -> Color(0xFFC9B23A)
    KnownGame.WW2GI -> Color(0xFF8FA04A)
    KnownGame.PLATOON_LEADER -> Color(0xFF9DB06A)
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
    KnownGame.DUKE3D -> "Duke Nukem 3D"
    KnownGame.DUKE_DC -> "Duke It Out in D.C."
    KnownGame.DUKE_CARIBBEAN -> "Duke Caribbean: Life's a Beach"
    KnownGame.DUKE_NUCLEAR_WINTER -> "Duke: Nuclear Winter"
    KnownGame.BLOOD -> "Blood"
    KnownGame.BLOOD_CRYPTIC -> "Blood: Cryptic Passage"
    KnownGame.SHADOW_WARRIOR -> "Shadow Warrior"
    KnownGame.SW_WANTON -> "Shadow Warrior: Wanton Destruction"
    KnownGame.SW_TWIN_DRAGON -> "Shadow Warrior: Twin Dragon"
    KnownGame.REDNECK, KnownGame.REDNECK_ROUTE66 -> "Redneck Rampage"
    KnownGame.REDNECK_RIDES_AGAIN -> "Redneck Rampage Rides Again"
    KnownGame.EXHUMED -> "PowerSlave"
    KnownGame.NAM, KnownGame.NAPALM -> "NAM"
    KnownGame.WW2GI, KnownGame.PLATOON_LEADER -> "World War II GI"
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
    KnownGame.DUKE3D -> TileName("Duke 3D", over = "Duke Nukem")
    KnownGame.DUKE_DC -> TileName("D.C.", over = "Duke It Out in")
    KnownGame.DUKE_CARIBBEAN -> TileName("Caribbean", over = "Duke")
    KnownGame.DUKE_NUCLEAR_WINTER -> TileName("Nuclear Winter", over = "Duke")
    KnownGame.BLOOD -> TileName("Blood")
    KnownGame.BLOOD_CRYPTIC -> TileName("Cryptic Passage", over = "Blood")
    KnownGame.SHADOW_WARRIOR -> TileName("Shadow Warrior")
    KnownGame.SW_WANTON -> TileName("Wanton Destruction", over = "Shadow Warrior")
    KnownGame.SW_TWIN_DRAGON -> TileName("Twin Dragon", over = "Shadow Warrior")
    KnownGame.REDNECK -> TileName("Redneck Rampage")
    KnownGame.REDNECK_RIDES_AGAIN -> TileName("Rides Again", over = "Redneck Rampage")
    KnownGame.REDNECK_ROUTE66 -> TileName("Route 66", over = "Redneck Rampage")
    KnownGame.EXHUMED -> TileName("PowerSlave", over = "Exhumed")
    KnownGame.NAM -> TileName("NAM")
    KnownGame.NAPALM -> TileName("NAPALM")
    KnownGame.WW2GI -> TileName("WWII GI")
    KnownGame.PLATOON_LEADER -> TileName("Platoon Leader", over = "WWII GI")
}

/**
 * The hint on a game you don't have yet. Most games are one file you can import with the
 * file picker; Blood is a whole folder, which you copy into iwads/ instead.
 */
fun lockedHint(game: KnownGame): String =
    if (game.needsFolder) "Copy your ${game.title} folder into iwads/"
    else "Press A to import your ${game.defaultFileName}"
