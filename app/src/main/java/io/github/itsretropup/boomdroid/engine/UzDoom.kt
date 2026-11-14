package io.github.itsretropup.boomdroid.engine

import android.content.Context
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Storage
import java.io.File

/**
 * Everything the launcher must do before UZDoom can start (the UZDoom twin of [ChocolateDoom]):
 *  1. copy UZDoom's own data files out of the APK,
 *  2. write our default settings and controller layout,
 *  3. build the command line and the environment variables.
 *
 * Call its functions from a background thread: they touch files.
 */
object UzDoom {

    /**
     * What [EngineActivity] needs to start UZDoom: the arguments for its `main()`, and
     * environment variables to set first (see [environment]).
     */
    data class Launch(val args: List<String>, val environment: Map<String, String>)

    fun prepare(
        context: Context,
        storage: Storage,
        iwad: File,
        game: KnownGame,
        mods: List<ModFile>,
        profileId: Long?,
    ): Launch {
        val engineDir = installEngineFiles(context)
        val configDir = File(storage.configs, "uzdoom").apply { mkdirs() }
        val config = File(configDir, "uzdoom.ini")
        mergeIni(config, "GlobalSettings", GLOBAL_SETTINGS)

        val saveFolder = if (profileId == null) game.defaultFileName else "profile-$profileId"
        val saveDir = File(storage.saves, "uzdoom/$saveFolder").apply { mkdirs() }

        val args = CommandLine.uzdoom(
            iwad = iwad.absolutePath,
            mods = mods,
            config = config.absolutePath,
            saveDir = saveDir.absolutePath,
            exec = controlsFile(configDir, game)?.absolutePath,
        )
        return Launch(args, environment(engineDir, configDir))
    }

    /**
     * Environment variables are name=value settings that C code reads with getenv(). UZDoom
     * was written for Linux PCs, where these are always set. Android sets none of them, so we
     * point each at a folder of ours:
     *  APPDIR           where UZDoom looks for uzdoom.pk3 and its music files. On Linux this is
     *                   set when UZDoom runs as an "AppImage", which also keeps everything in
     *                   one folder, like our copy.
     *  HOME             the user's home folder. UZDoom builds other paths from it, and stops
     *                   with an error if it can't create them.
     *  XDG_CONFIG_HOME,
     *  XDG_DATA_HOME,
     *  XDG_CACHE_HOME   the standard Linux places for settings, data and caches.
     */
    private fun environment(engineDir: File, configDir: File): Map<String, String> {
        val home = File(configDir, "home").apply { mkdirs() }
        return mapOf(
            "APPDIR" to engineDir.absolutePath,
            "HOME" to home.absolutePath,
            "XDG_CONFIG_HOME" to File(home, ".config").apply { mkdirs() }.absolutePath,
            "XDG_DATA_HOME" to File(home, ".local/share").apply { mkdirs() }.absolutePath,
            "XDG_CACHE_HOME" to File(home, ".cache").apply { mkdirs() }.absolutePath,
        )
    }

    /**
     * Copies the APK's assets/uzdoom/ folder (uzdoom.pk3, game_support.pk3 and friends, the
     * soundfont and the FM banks, about 20 MB) into the app's private storage, where C code can
     * open the files. Same reason and same "only when the app was updated" rule as
     * [ChocolateDoom.installBundledIwad].
     */
    private fun installEngineFiles(context: Context): File {
        val target = File(context.filesDir, "uzdoom")
        val stamp = File(target, ".installed")
        val appUpdatedAt = context.packageManager
            .getPackageInfo(context.packageName, 0).lastUpdateTime
        if (stamp.exists() && stamp.lastModified() >= appUpdatedAt) return target

        target.deleteRecursively()
        copyAssetFolder(context, "uzdoom", target)
        // Written last: if the copy is interrupted, there's no stamp, so it's redone next time.
        stamp.writeText("")
        return target
    }

    /** Copies an assets folder and everything inside it. (Raze uses it too.) */
    fun copyAssetFolder(context: Context, path: String, target: File) {
        // assets.list() gives the names inside a folder; for a file it gives an empty list.
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            target.mkdirs()
            for (child in children) copyAssetFolder(context, "$path/$child", File(target, child))
        }
    }

    // --- Settings ----------------------------------------------------------------------------
    // UZDoom keeps its settings in an .ini file: [Section] lines, then name=value lines.
    // Settings shared by every game live in [GlobalSettings].

    /**
     * Settings we set on every launch. Unlike the controls, these aren't a matter of taste:
     * without them UZDoom doesn't work on Android, so we put them back even if they get changed.
     */
    private val GLOBAL_SETTINGS = linkedMapOf(
        "gl_es" to "true",              // ask Android for an OpenGL ES screen (desktop OpenGL doesn't exist here)
        "vid_preferbackend" to "2",     // 2 = the OpenGL ES renderer
        "vid_fullscreen" to "true",
        "queryiwad" to "false",         // never show UZDoom's own game picker: BoomDroid already chose
        "use_mouse" to "false",         // Android reports touches as a mouse; ignore them in game
        "use_joystick" to "true",
    )

    /** Sets each name=value in [values] inside [section] of [file], keeping everything else. */
    private fun mergeIni(file: File, section: String, values: Map<String, String>) {
        val text = if (file.exists()) file.readText() else ""
        file.writeText(Ini.merge(text, section, values))
    }

    /**
     * Bump this when [CONTROLS] changes, so every game picks up the new layout once.
     *   1 = milestone 6 first version
     */
    private const val CONTROLS_VERSION = 1

    /**
     * The controller layout, as UZDoom console commands. `bind <button> <action>`; a `+`
     * action is held (fires while the button is down). The layout matches Chocolate Doom's:
     *   A and RT fire, LT runs, B uses, Y automap, LB/RB weapons, Start menu.
     * UZDoom's own defaults handle the rest: the left stick moves, the right stick turns and
     * looks, the D-pad picks inventory items (Heretic and Hexen have an inventory).
     */
    private val CONTROLS = listOf(
        "bind pad_a +attack",
        "bind rtrigger +attack",
        "bind ltrigger +speed",
        "bind pad_b +use",
        "bind pad_x +jump",
        "bind pad_y togglemap",
        "bind lshoulder weapprev",
        "bind rshoulder weapnext",
        "bind pad_start menu_main",
        "bind pad_back togglemap",
    )

    /**
     * Returns the file of [CONTROLS] commands to run with -exec, or null if this game already
     * has them.
     *
     * Why not every launch? Players can change bindings in UZDoom's menu, and UZDoom saves them
     * in its .ini. Running our binds every time would undo that. So, like Chocolate Doom's
     * defaults, they're applied once (and again only when [CONTROLS_VERSION] goes up).
     *
     * Why per game? UZDoom keeps separate bindings for Doom, Heretic and Hexen ([Doom.Bindings],
     * [Heretic.Bindings]...), so each needs the commands run once while it's the game playing.
     */
    private fun controlsFile(configDir: File, game: KnownGame): File? {
        val section = bindingsSection(game)
        val versionFile = File(configDir, "boomdroid-controls-$section")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= CONTROLS_VERSION) return null

        versionFile.writeText(CONTROLS_VERSION.toString())
        return File(configDir, "boomdroid-controls.cfg").apply {
            writeText(CONTROLS.joinToString("\n", postfix = "\n"))
        }
    }

    /** The name UZDoom uses for a game's own settings: Freedoom and all the Dooms share "Doom". */
    private fun bindingsSection(game: KnownGame): String = when (game) {
        KnownGame.HERETIC -> "Heretic"
        KnownGame.HEXEN -> "Hexen"
        else -> "Doom"
    }
}
