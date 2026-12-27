package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.ButtonMap
import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A profile: one way to play one game. "Brutal Doom" = Doom II + UZDoom + brutalv21.pk3.
 *
 * @Serializable asks the Kotlin serialization plugin to write the code that turns this class
 * into JSON text and back, so we never write that by hand. Each field becomes a JSON key.
 * Default values (= ...) are used when a key is missing, so profiles saved by an older
 * BoomDroid still load after we add a field.
 *
 * @param id a random unique id. Names can repeat or change; the id never does.
 * @param mods the load order: first loads first, and a later mod wins where two change the same thing.
 * @param skill 1 to 5 starts a new game straight away on that skill; 0 shows the title screen as usual.
 * @param extraArgs extra command-line words for experts, e.g. "-warp 7" or "+sv_cheats 1".
 * @param starter only in files from older versions, which made a Classic and a Modern profile for
 *   every game. [ProfileBook.migrated] removes them; the flag is kept so old files can be read.
 * @param lastPlayed when it was last started, in milliseconds since 1970 (0 = never).
 */
@Serializable
data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val game: KnownGame,
    val name: String,
    val engine: Engine,
    val mods: List<ModRef> = emptyList(),
    val skill: Int = 0,
    val extraArgs: String = "",
    /** Quake: the mod folder beside id1/ to play ("ad"), or "" for none. Only one at a time. */
    val quakeMod: String = "",
    /**
     * Build games: the user map to start on, as a path inside mods/ ("" = start at the title screen).
     * Quake: the map's name ("e1m1").
     */
    val startMap: String = "",
    /** Build games: 0 = Classic (chunky pixels, original palette), 1 = Smooth (filtered textures). */
    val look: Int = 0,
    /** Build games: run all the time. Off makes a click of the left stick run while held. */
    val alwaysRun: Boolean = true,
    /**
     * The controller buttons you changed in the Buttons step (F1): action name to button name,
     * "" for "no button", e.g. {"FIRE": "LT"}. Only changes are kept; everything else follows
     * BoomDroid's defaults (see engine/ButtonMap). Empty for a profile that uses the defaults.
     */
    val buttons: Map<String, String> = emptyMap(),
    val starter: Boolean = false,
    val lastPlayed: Long = 0,
) {
    /** The mods that will really load: switched on, still in the folder, and loadable by this engine. */
    fun modsToLoad(available: Map<String, ModFile>): List<ModFile> =
        mods.filter { it.enabled }.mapNotNull { available[it.path] }.filter { it.problemWith(engine) == null }

    /** The controller layout this profile plays with: BoomDroid's defaults plus your [buttons]. */
    fun layout(): Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.effective(engine, alwaysRun, buttons)

    /**
     * This profile's saves folder, inside [saves] (the saves folder: saves/ in the BoomDroid
     * folder, or your own one from Settings, see [CustomFolders]). Each profile has its own:
     * a save made with Brutal Doom won't load without it, so mixing them would fill the load
     * menu with saves that crash. Starter profiles keep the folder they always had.
     *
     * The folder is named after the game file (DOOM2-1ad9abb4). Wolfenstein games are the
     * exception: every one of them is recognised by a file called VSWAP, so they use the game's
     * own short name instead (wolf3d-shareware-1ad9abb4). So does Quake, where every game is a pak0.pak.
     */
    fun saveFolder(saves: File, iwad: File): File {
        val base = if (engine == Engine.ECWOLF || engine == Engine.VKQUAKE) game.folder else iwad.nameWithoutExtension
        val name = if (starter) base else "$base-${id.take(8)}"
        return File(saves, "${engine.folder}/$name")
    }

    /** A copy with a new id, for "Duplicate". Copies are never starters. */
    fun duplicate(): Profile = copy(id = UUID.randomUUID().toString(), name = "$name copy", starter = false, lastPlayed = 0)
}

/** A mod in a profile's load order, by its path inside mods/. [enabled] = false keeps its place but skips it. */
@Serializable
data class ModRef(val path: String, val enabled: Boolean = true)

/** Everything in profiles.json. */
@Serializable
data class ProfileBook(
    val version: Int = CURRENT_VERSION,
    val profiles: List<Profile> = emptyList(),
    /**
     * The games that have already had their base profile, by name (see [withBaseProfiles]).
     * Without this list, a base profile you delete would come back on the next scan. null = the
     * file is from a version that didn't keep it. They're kept as text, not as [KnownGame], so a
     * game only a newer BoomDroid knows can't make the file unreadable.
     */
    val knownGames: List<String>? = null,
    /**
     * Profiles this BoomDroid couldn't read, exactly as they were in the file. Usually a game
     * added by a newer version (or a typo made by hand). @Transient keeps them out of the
     * normal JSON conversion: [ProfileStore] puts them back into the file on every save, so
     * going back to the newer BoomDroid finds them again. They never show as cards.
     */
    @Transient val unreadable: List<JsonElement> = emptyList(),
) {
    /** Replaces the profile with the same id, or adds it at the end if it's new. */
    fun put(profile: Profile): ProfileBook =
        if (profiles.any { it.id == profile.id }) copy(profiles = profiles.map { if (it.id == profile.id) profile else it })
        else copy(profiles = profiles + profile)

    /**
     * Puts the profiles named in [ids] in that order. The ones not named
     * stay exactly where they were: the named ones just take the named slots among
     * themselves, in the new order.
     */
    fun reordered(ids: List<String>): ProfileBook {
        val named = ids.toSet()
        val slots = profiles.indices.filter { profiles[it].id in named }
        val inOrder = ids.mapNotNull { id -> profiles.firstOrNull { it.id == id } }
        if (inOrder.size != slots.size) return this  // an unknown or repeated id: change nothing
        val result = profiles.toMutableList()
        slots.zip(inOrder).forEach { (slot, profile) -> result[slot] = profile }
        return copy(profiles = result)
    }

    fun remove(id: String): ProfileBook = copy(profiles = profiles.filterNot { it.id == id })

    /**
     * Gives every newly added game a base profile: the plain game, no mods, BoomDroid's normal
     * settings. So a game you add is on the home page, ready to play, without the wizard.
     *
     * [found] is every game in the BoomDroid folder. A game counts as new only if it isn't in
     * [knownGames] yet, so each gets one chance: delete the profile and it stays deleted. A new
     * game that already has a profile (you removed it and imported it again) gets no second one.
     *
     * The first time an older profiles.json is opened, the games you already have count as known:
     * an update shouldn't put cards on your home page. With no profiles at all, there's nothing
     * to disturb, so there every game gets one.
     */
    fun withBaseProfiles(found: List<KnownGame>): ProfileBook {
        val names = found.map { it.name }
        val known = knownGames ?: if (profiles.isEmpty() && unreadable.isEmpty()) emptyList() else names
        val new = found.distinct().filter { game -> game.name !in known && profiles.none { it.game == game } }
        val withNew = new.fold(this) { book, game ->
            book.put(Profile(game = game, name = book.freeName(game.title), engine = game.defaultEngine))
        }
        return withNew.copy(knownGames = (known + names).distinct())
    }

    /** After [games] are removed on the Games screen: adding one again counts as new. */
    fun forgetGames(games: Set<KnownGame>): ProfileBook =
        copy(knownGames = knownGames?.filterNot { name -> games.any { it.name == name } })

    /** [name], or "name 2", "name 3"... if another profile has it. The profile with the id [except] doesn't count. */
    fun freeName(name: String, except: String? = null): String {
        val taken = profiles.filter { it.id != except }.map { it.name }
        if (name !in taken) return name
        var n = 2
        while ("$name $n" in taken) n++
        return "$name $n"
    }

    /** After a mod moves from [from] to [to] (paths inside mods/), points every profile using it at the new place: in its load order and as its start map. */
    fun renameMod(from: String, to: String): ProfileBook =
        copy(
            profiles = profiles.map { p ->
                p.copy(
                    // distinctBy: a profile must never list the same mod twice.
                    mods = p.mods.map { if (it.path == from) it.copy(path = to) else it }.distinctBy { it.path },
                    startMap = if (p.startMap == from) to else p.startMap,
                )
            },
        )

    fun update(id: String, change: (Profile) -> Profile): ProfileBook =
        copy(profiles = profiles.map { if (it.id == id) change(it) else it })

    /**
     * Brings a book saved by an older BoomDroid up to date. Version 2 dropped the Classic and
     * Modern starter profiles (every game used to get two): the home page now shows only the
     * profiles you made (and, since 0.3.2, one base profile per new game). Their saves stay on disk, just no longer reachable from a card.
     */
    fun migrated(): ProfileBook =
        if (version >= CURRENT_VERSION) this
        else copy(version = CURRENT_VERSION, profiles = profiles.filterNot { it.starter })

    companion object {
        const val CURRENT_VERSION = 2
    }
}

/**
 * Reads and writes profiles.json, kept in the BoomDroid folder's configs/.
 *
 * Why a JSON file and not a database (the plan said Room)? Profiles are a short list, and a
 * plain file in the BoomDroid folder travels with everything else: back the folder up, or
 * move it to an SD card, and your profiles come too. You can even open it in a text editor.
 */
object ProfileStore {

    private val json = Json {
        prettyPrint = true          // one key per line, readable in a text editor
        ignoreUnknownKeys = true    // a file from a newer BoomDroid still loads
        encodeDefaults = true       // write every field, even ones left at their default
    }

    fun file(folder: File) = File(folder, "configs/profiles.json")

    /** The saved profiles, or an empty book if there's no file yet (or it can't be read). */
    fun load(folder: File): ProfileBook {
        val file = file(folder)
        if (!file.exists()) return ProfileBook()
        return runCatching { parse(file.readText()) }.getOrElse {
            // A broken file (cut short, edited by hand) is kept aside rather than overwritten,
            // so nothing is lost; BoomDroid then starts with no profiles.
            file.renameTo(File(file.parentFile, "profiles.broken-${System.currentTimeMillis()}.json"))
            ProfileBook()
        }
    }

    /**
     * Turns the file's text into a book, one profile at a time.
     *
     * Why not decode the whole book in one go? Then a single profile BoomDroid can't read
     * (say a game added in a newer version) made the whole file fail, and every profile
     * vanished. Reading each profile on its own means a bad one is simply set aside in
     * [ProfileBook.unreadable] and the rest load as normal. Only a file that isn't JSON at
     * all still throws, which [load] handles.
     */
    fun parse(text: String): ProfileBook {
        val root = json.parseToJsonElement(text).jsonObject
        val version = root["version"]?.jsonPrimitive?.int ?: ProfileBook.CURRENT_VERSION
        val good = mutableListOf<Profile>()
        val bad = mutableListOf<JsonElement>()
        root["profiles"]?.jsonArray?.forEach { entry ->
            runCatching { json.decodeFromJsonElement(Profile.serializer(), entry) }
                .onSuccess { good += it }
                .onFailure { bad += entry }
        }
        // "as?" gives null when the key is missing or isn't a list, which means "not kept yet".
        val knownGames = (root["knownGames"] as? JsonArray)?.map { it.jsonPrimitive.content }
        return ProfileBook(version = version, profiles = good, knownGames = knownGames, unreadable = bad)
    }

    /** The text written to profiles.json: the readable profiles, then the unreadable ones as they were. */
    fun encode(book: ProfileBook): String {
        val known = json.encodeToJsonElement(ProfileBook.serializer(), book).jsonObject
        val all = JsonArray(known["profiles"]!!.jsonArray + book.unreadable)
        return json.encodeToString(JsonElement.serializer(), JsonObject(known + ("profiles" to all)))
    }

    /** Writes [book]. Written to a temporary file first and then renamed, so a crash can't leave half a file. */
    fun save(folder: File, book: ProfileBook) {
        val file = file(folder)
        file.parentFile?.mkdirs()
        val partial = File(file.parentFile, "profiles.json.partial")
        partial.writeText(encode(book))
        if (!partial.renameTo(file)) {
            file.delete()
            partial.renameTo(file)
        }
        // Keep the launch shortcuts for other apps in step (see Shortcuts). A failure here
        // must never stop profiles from saving, so it's only attempted, not required.
        runCatching { Shortcuts.sync(CustomFolders.shortcuts(folder), book.profiles) }
    }
}
