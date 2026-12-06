package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Fetches box art from SteamGridDB (steamgriddb.com), a community site of game covers.
 * You make a free account and copy an API key from your preferences page; BoomDroid stores it
 * (in Settings) and asks the site two questions per game:
 *   1. "which game is called Doom II?"      GET /search/autocomplete/{name}    -> the first match's id
 *   2. "what covers does it have?"          GET /grids/game/{id}?dimensions=600x900 -> picture addresses
 * then downloads the first cover into art/steamgriddb/. The key goes in an "Authorization:
 * Bearer ..." header, which is how the site knows who is asking.
 *
 * Plain HttpURLConnection (built into Android) instead of an HTTP library: we make a handful of
 * small requests, so a library would be more code than it saves. Call from a background thread.
 */
object SteamGridDb {

    private const val BASE = "https://www.steamgriddb.com/api/v2"

    /** What to search for each game. The shop-style names find the right entry better than "TNT". */
    fun searchTerm(game: KnownGame): String = when (game) {
        KnownGame.DOOM -> "DOOM (1993)"
        KnownGame.DOOM2 -> "DOOM II"
        KnownGame.TNT -> "Final DOOM"
        KnownGame.PLUTONIA -> "Final DOOM"
        KnownGame.HEXEN -> "Hexen: Beyond Heretic"
        KnownGame.BLOOD -> "Blood (1997)"
        KnownGame.EXHUMED -> "PowerSlave"
        KnownGame.SHADOW_WARRIOR -> "Shadow Warrior Classic"
        KnownGame.SW_TWIN_DRAGON -> "Shadow Warrior Classic: Twin Dragon"
        KnownGame.SW_WANTON -> "Shadow Warrior Classic: Wanton Destruction"
        KnownGame.WOLF3D, KnownGame.WOLF3D_SHAREWARE -> "Wolfenstein 3D"
        KnownGame.QUAKE, KnownGame.QUAKE_SHAREWARE, KnownGame.QUAKE_2021 -> "Quake"
        KnownGame.QUAKE_SCOURGE -> "Quake Mission Pack 1: Scourge of Armagon"
        KnownGame.QUAKE_DISSOLUTION -> "Quake Mission Pack 2: Dissolution of Eternity"
        KnownGame.SPEAR_DEMO -> "Spear of Destiny"
        else -> game.title
    }

    /** What went wrong, in words for the screen. */
    class Failure(message: String) : Exception(message)

    /**
     * Downloads a cover for [game] into [target]. Throws [Failure] with a readable reason.
     * The file is written to a temporary name and renamed when complete, so a dropped
     * connection never leaves half a picture that would show as broken art.
     */
    fun fetch(key: String, game: KnownGame, target: File) {
        val search = get(key, "$BASE/search/autocomplete/${URLEncoder.encode(searchTerm(game), "UTF-8").replace("+", "%20")}")
        val id = firstGameId(search) ?: throw Failure("SteamGridDB doesn't know ${game.title}")
        val grids = get(key, "$BASE/grids/game/$id?dimensions=600x900&types=static&nsfw=false&humor=false")
        val url = firstGridUrl(grids) ?: throw Failure("SteamGridDB has no cover for ${game.title}")

        download(url, target)
    }

    /**
     * Downloads the picture at [url] into [target] (through a temporary name, see [fetch]).
     * Picture addresses need no key: only questions to the site itself do.
     */
    fun download(url: String, target: File) {
        target.parentFile?.mkdirs()
        val partial = File(target.parentFile, "${target.name}.partial")
        val connection = open(url, key = null)
        try {
            connection.inputStream.use { input -> partial.outputStream().use { input.copyTo(it) } }
        } catch (e: Exception) {
            partial.delete()
            throw Failure("Couldn't download the cover (${e.message})")
        } finally {
            connection.disconnect()
        }
        // A cover is at least a few kilobytes. Anything tiny is an error page, not a picture.
        if (partial.length() < 2_000) { partial.delete(); throw Failure("SteamGridDB sent something that isn't a picture") }
        if (!partial.renameTo(target)) { partial.delete(); throw Failure("Couldn't save the cover") }
    }

    /** A game on the site, as the search lists it. */
    data class GameHit(val id: Int, val name: String)

    /** One cover to choose from: [url] is the full picture, [thumb] a small preview of it. */
    data class CoverChoice(val url: String, val thumb: String)

    /** Every game in a search answer, best match first. */
    fun parseGames(body: String): List<GameHit> = runCatching {
        json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty().mapNotNull {
            val o = it.jsonObject
            val id = o["id"]?.jsonPrimitive?.int ?: return@mapNotNull null
            GameHit(id, o["name"]?.jsonPrimitive?.content ?: "Game $id")
        }
    }.getOrDefault(emptyList())

    /** Every cover in a grids answer. A missing thumbnail falls back to the full picture. */
    fun parseCovers(body: String): List<CoverChoice> = runCatching {
        json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty().mapNotNull {
            val o = it.jsonObject
            val url = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
            CoverChoice(url, o["thumb"]?.jsonPrimitive?.content ?: url)
        }
    }.getOrDefault(emptyList())

    /** Games on the site matching [term]. For the cover picker's search box. */
    fun searchGames(key: String, term: String): List<GameHit> =
        parseGames(get(key, "$BASE/search/autocomplete/${URLEncoder.encode(term, "UTF-8").replace("+", "%20")}"))

    /**
     * When a hit's name is exactly the search words, keeps only those hits, so "Quake" gives
     * Quake's covers and not Quake II's. Otherwise keeps every hit, so "plutonia" still finds all.
     */
    fun exactFirst(hits: List<GameHit>, term: String): List<GameHit> {
        val exact = hits.filter { it.name.trim().equals(term.trim(), ignoreCase = true) }
        return exact.ifEmpty { hits }
    }

    /** The portrait covers of one game on the site (at most one page: about 50). */
    fun covers(key: String, gameId: Int): List<CoverChoice> =
        parseCovers(get(key, "$BASE/grids/game/$gameId?dimensions=600x900&types=static&nsfw=false&humor=false"))

    /** A small preview picture for the picker's grid, or null if it can't be loaded. */
    fun thumbnail(url: String): android.graphics.Bitmap? = runCatching {
        val connection = open(url, key = null)
        try {
            connection.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private val json = Json { ignoreUnknownKeys = true }

    /** The id of the first game in a search answer: {"success":true,"data":[{"id":123,"name":"..."}, ...]}. */
    fun firstGameId(body: String): Int? = runCatching {
        json.parseToJsonElement(body).jsonObject["data"]?.jsonArray?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.int
    }.getOrNull()

    /** The address of the first cover in a grids answer: {"data":[{"url":"https://...","width":600,...}, ...]}. */
    fun firstGridUrl(body: String): String? = runCatching {
        val data: JsonArray = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return@runCatching null
        data.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content
    }.getOrNull()

    private fun get(key: String, address: String): String {
        val connection = open(address, key)
        try {
            when (val code = connection.responseCode) {
                200 -> return connection.inputStream.bufferedReader().use { it.readText() }
                401, 403 -> throw Failure("SteamGridDB didn't accept your key")
                429 -> throw Failure("SteamGridDB says slow down: try again in a minute")
                else -> throw Failure("SteamGridDB answered with error $code")
            }
        } catch (e: Failure) {
            throw e
        } catch (e: java.io.IOException) {
            throw Failure("No connection to SteamGridDB")
        } finally {
            connection.disconnect()
        }
    }

    private fun open(address: String, key: String?): HttpURLConnection =
        (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 15_000
            if (key != null) setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("User-Agent", "BoomDroid")
        }

    // --- The key, and fetching every game that needs a cover --------------------------------

    private const val PREFS = "boomdroid"
    private const val KEY = "steamgriddb_key"

    fun savedKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun saveKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, key.trim()).apply()
    }

    /** What [fetchMissing] did: covers it saved, and the first thing that went wrong (if anything). */
    data class Report(val saved: Int, val problem: String?)

    /**
     * Fetches a cover for every game in [games] that has none yet. Stops at the first problem
     * that would hit every game too (a wrong key, no connection), but carries on past "this
     * game isn't on the site". Call from a background thread.
     */
    fun fetchMissing(key: String, root: File, games: List<KnownGame>): Report {
        var saved = 0
        var problem: String? = null
        for (game in games.filter { Art.wantsDownload(root, it) }) {
            try {
                fetch(key, game, Art.fetchedFile(root, game))
                saved++
            } catch (e: Failure) {
                if (problem == null) problem = e.message
                if (e.message?.contains("key") == true || e.message?.contains("connection") == true || e.message?.contains("slow") == true) break
            }
        }
        return Report(saved, problem)
    }
}
