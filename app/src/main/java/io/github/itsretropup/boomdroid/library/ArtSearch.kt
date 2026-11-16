package io.github.itsretropup.boomdroid.library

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
