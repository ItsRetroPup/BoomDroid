package io.github.itsretropup.boomdroid.library

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Talks to SteamGridDB (steamgriddb.com), a community site of game artwork that frontends
 * like Daijishō and ES-DE use. It has art for Doom, Heretic and Hexen, and for many Doom mods
 * and megawads too (Brutal Doom, Sigil...), which is handy for pinned profiles.
 *
 * Each player uses their own free API key (an API key is a password for programs: it tells
 * the site who's asking). It's made on steamgriddb.com and typed into BoomDroid once, and it's
 * only ever sent to SteamGridDB (see SteamGridKey for where it's kept).
 *
 * The site answers in JSON, text like {"success": true, "data": [ ... ]}. The parse functions
 * below are separate from the network code, so SteamGridDbTest can check them with sample
 * answers, without the internet.
 *
 * All of these block while they wait for the network, so call them from Dispatchers.IO.
 */
class SteamGridDb(private val key: String) {

    /** A game (or mod) on SteamGridDB. */
    data class Game(val id: Long, val name: String, val year: Int?, val verified: Boolean)

    /** One picture: [thumb] is a small preview, [url] the full picture. */
    data class Picture(val id: Long, val url: String, val thumb: String, val width: Int, val height: Int, val author: String?)

    /**
     * The shapes of picture to ask for. SteamGridDB calls the box-art kind "grids" (named after
     * Steam's library grid) and wide banners "heroes".
     *  - WIDE: landscape grids, the best fit for BoomDroid's tiles.
     *  - TALL: portrait grids, like a game box.
     *  - BANNER: very wide pictures, usually without a logo.
     */
    enum class Kind(val label: String, val path: String, val query: String) {
        WIDE("Wide", "grids", "dimensions=460x215,920x430&"),
        TALL("Box", "grids", "dimensions=600x900,342x482,660x930&"),
        BANNER("Banner", "heroes", ""),
    }

    /** Games and mods whose names match [term]. */
    fun search(term: String): List<Game> {
        // Spaces and symbols can't go in a web address as they are, so they're "encoded":
        // "Doom II" becomes "Doom%20II".
        val encoded = URLEncoder.encode(term.trim(), "UTF-8").replace("+", "%20")
        return parseGames(get("/search/autocomplete/$encoded") ?: return emptyList())
    }

    /** Pictures of one [kind] for a game. Only still pictures (PNG and JPEG), and nothing marked adult or flashing. */
    fun pictures(gameId: Long, kind: Kind): List<Picture> {
        val filters = "${kind.query}mimes=image/png,image/jpeg&nsfw=false&epilepsy=false"
        return parsePictures(get("/${kind.path}/game/$gameId?$filters") ?: return emptyList())
    }

    /**
     * Sends a request and returns the answer's text, or null for "not found". Throws an
     * exception with a message for the player when something else goes wrong.
     */
    private fun get(path: String): String? {
        val connection = URL("$BASE$path").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            // "Bearer <key>" is the standard way to send an API key with a request.
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("User-Agent", "BoomDroid")
            return when (val code = connection.responseCode) {
                200 -> connection.inputStream.bufferedReader().use { it.readText() }
                404 -> null
                401, 403 -> throw IOException("SteamGridDB didn't accept your API key. Check it in Settings.")
                else -> throw IOException("SteamGridDB answered with error $code. Try again later.")
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://www.steamgriddb.com/api/v2"

        /** Where players make their key. */
        const val KEY_PAGE = "steamgriddb.com/profile/preferences/api"

        /** Downloads a picture (no key needed: pictures are public). */
        fun download(url: String): ByteArray {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("User-Agent", "BoomDroid")
                if (connection.responseCode != 200) throw IOException("Download failed (error ${connection.responseCode}).")
                return connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }

        /** The "data" list of an answer, or an exception with SteamGridDB's own error message. */
        private fun data(json: String) = JSONObject(json).let { answer ->
            if (!answer.optBoolean("success")) {
                val errors = answer.optJSONArray("errors")
                val message = if (errors != null && errors.length() > 0) errors.getString(0) else "unknown error"
                throw IOException("SteamGridDB: $message")
            }
            answer.optJSONArray("data")
        }

        fun parseGames(json: String): List<Game> {
            val list = data(json) ?: return emptyList()
            return (0 until list.length()).map { i ->
                val game = list.getJSONObject(i)
                // release_date is a Unix time: seconds since 1 January 1970. Divide by the
                // seconds in an average year (365.25 days) to get the year.
                val released = game.optLong("release_date", 0L)
                Game(
                    id = game.getLong("id"),
                    name = game.getString("name"),
                    year = if (released > 0) (1970 + released / 31_557_600L).toInt() else null,
                    verified = game.optBoolean("verified"),
                )
            }
        }

        fun parsePictures(json: String): List<Picture> {
            val list = data(json) ?: return emptyList()
            return (0 until list.length()).map { i ->
                val picture = list.getJSONObject(i)
                Picture(
                    id = picture.getLong("id"),
                    url = picture.getString("url"),
                    thumb = picture.optString("thumb", picture.getString("url")),
                    width = picture.optInt("width"),
                    height = picture.optInt("height"),
                    author = picture.optJSONObject("author")?.optString("name")?.takeIf { it.isNotBlank() },
                )
            }
        }
    }
}
