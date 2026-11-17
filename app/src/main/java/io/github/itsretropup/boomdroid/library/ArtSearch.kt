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
    KnownGame.REDNECK -> "Redneck Rampage"
    KnownGame.REDNECK_ROUTE66 -> "Redneck Rampage: Suckin' Grits on Route 66"
    KnownGame.REDNECK_RIDES_AGAIN -> "Redneck Rampage Rides Again"
    KnownGame.EXHUMED -> "PowerSlave"
    KnownGame.NAM -> "NAM"
    KnownGame.NAPALM -> "Napalm"
    KnownGame.WW2GI -> "World War II GI"
    KnownGame.PLATOON_LEADER -> "WWII GI: Platoon Leader"
}

/**
 * One SteamGridDB search for automatic artwork. [strict]: only accept a result whose name
 * contains [term], so that searching for an add-on ("Wanton Destruction") doesn't settle for
 * the main game (Shadow Warrior), which the search also returns, often first.
 */
data class ArtQuery(val term: String, val strict: Boolean)

/**
 * What to search for, in order, to find [game]'s artwork automatically. Several spellings,
 * because SteamGridDB names some games differently from the box ("WWII GI" or "World War II
 * GI"). An add-on tries its own names first, strictly, and then falls back to its main game's
 * art (better than no picture). The last search of a main game accepts SteamGridDB's best guess.
 */
fun artQueries(game: KnownGame): List<ArtQuery> {
    val own = when (game) {
        KnownGame.DUKE_DC -> listOf("Duke It Out in D.C.", "Duke It Out in DC")
        KnownGame.DUKE_CARIBBEAN -> listOf("Duke Caribbean: Life's a Beach", "Life's a Beach")
        KnownGame.DUKE_NUCLEAR_WINTER -> listOf("Duke: Nuclear Winter", "Nuclear Winter")
        KnownGame.BLOOD_CRYPTIC -> listOf("Blood: Cryptic Passage", "Cryptic Passage")
        KnownGame.SW_WANTON -> listOf("Shadow Warrior: Wanton Destruction", "Wanton Destruction")
        KnownGame.SW_TWIN_DRAGON -> listOf("Shadow Warrior: Twin Dragon", "Twin Dragon")
        KnownGame.REDNECK_ROUTE66 -> listOf("Redneck Rampage: Suckin' Grits on Route 66", "Suckin' Grits on Route 66", "Route 66")
        KnownGame.NAPALM -> listOf("Napalm")
        KnownGame.PLATOON_LEADER -> listOf("WWII GI: Platoon Leader", "Platoon Leader")
        KnownGame.WW2GI -> listOf("World War II GI", "WWII GI", "WW2 GI", "World War II GI")
        else -> listOf(searchName(game))
    }
    val main = mainGame(game)
    return if (main != null) {
        own.map { ArtQuery(it, strict = true) } + artQueries(main)
    } else {
        own.mapIndexed { i, term -> ArtQuery(term, strict = i < own.lastIndex) }
    }
}

/** The game an add-on needs (and borrows art from), or null for a main game. */
fun mainGame(game: KnownGame): KnownGame? = when (game) {
    KnownGame.DUKE_DC, KnownGame.DUKE_CARIBBEAN, KnownGame.DUKE_NUCLEAR_WINTER -> KnownGame.DUKE3D
    KnownGame.BLOOD_CRYPTIC -> KnownGame.BLOOD
    KnownGame.SW_WANTON, KnownGame.SW_TWIN_DRAGON -> KnownGame.SHADOW_WARRIOR
    KnownGame.REDNECK_ROUTE66 -> KnownGame.REDNECK
    KnownGame.NAPALM -> KnownGame.NAM
    KnownGame.PLATOON_LEADER -> KnownGame.WW2GI
    else -> null
}

/**
 * Picks the result of [query] to take artwork from: one whose name contains the search term
 * (verified by SteamGridDB's moderators first), or, for a non-strict search, the best other
 * result. Names are compared ignoring capitals, spaces and punctuation, so "WWII GI" matches
 * "WWII G.I.".
 */
fun pickMatch(matches: List<SteamGridDb.Game>, query: ArtQuery): SteamGridDb.Game? {
    val term = simplify(query.term)
    val named = matches.filter { simplify(it.name).contains(term) }
    return named.firstOrNull { it.verified } ?: named.firstOrNull()
        ?: if (query.strict) null else matches.firstOrNull { it.verified } ?: matches.firstOrNull()
}

private fun simplify(name: String) = name.lowercase().filter { it.isLetterOrDigit() }
