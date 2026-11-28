package io.github.itsretropup.boomdroid.engine

import android.content.Context
import java.io.File

/**
 * Everything the launcher does before UZDoom can start (the UZDoom twin of [ChocolateDoom]):
 *  1. copy UZDoom's own data files out of the APK,
 *  2. write the settings it needs on Android, and the controller layout the first time,
 *  3. build the command line and the environment variables.
 *
 * Call it from a background thread: it touches files.
 */
object UzDoom {

    /** What [EngineActivity] needs: the words for `main()`, and environment variables to set first. */
    data class Launch(val args: List<String>, val environment: Map<String, String>)

    fun prepare(context: Context, game: Game): Launch {
        val engineDir = installEngineFiles(context)
        val root = ChocolateDoom.dataFolder(context)
        val configDir = File(root, "configs/uzdoom").apply { mkdirs() }
        val config = File(configDir, "uzdoom.ini")
        config.writeText(Ini.merge(if (config.exists()) config.readText() else "", "GlobalSettings", GLOBAL_SETTINGS))
        game.saveDir.mkdirs()

        val args = CommandLine.uzdoom(
            iwad = game.iwad.absolutePath,
            config = config.absolutePath,
            saveDir = game.saveDir.absolutePath,
            exec = controlsFile(root, configDir)?.absolutePath,
            content = game.content,
        )
        return Launch(args, environment(engineDir, configDir))
    }

    /**
     * Environment variables are name=value settings that C code reads with getenv(). UZDoom was
     * written for Linux PCs, where these are always set. Android sets none of them, so we point
     * each at a folder of ours:
     *  APPDIR           where UZDoom looks for uzdoom.pk3 and its music files (on Linux it's set
     *                   when UZDoom runs as an "AppImage", which keeps everything in one folder too)
     *  HOME             the home folder. UZDoom builds other paths from it, and stops with an
     *                   error if it can't create them.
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
     * soundfont and FM synth banks, about 20 MB) into the app's private storage, where C can open
     * them. Same reason, and same "only after an app update" rule, as the Freedoom copy.
     */
    private fun installEngineFiles(context: Context): File {
        val target = File(context.filesDir, "uzdoom")
        val stamp = File(target, ".installed")
        val appUpdatedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (stamp.exists() && stamp.lastModified() >= appUpdatedAt) return target

        target.deleteRecursively()
        copyAssetFolder(context, "uzdoom", target)
        // Written last: if the copy is cut short there's no stamp, so it's redone next time.
        stamp.writeText("")
        return target
    }

    /** Copies an assets folder and everything inside it. */
    private fun copyAssetFolder(context: Context, path: String, target: File) {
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

    /**
     * Set on every launch. Unlike the controls these aren't a matter of taste: without them
     * UZDoom doesn't work on Android, so we put them back even if they get changed.
     */
    private val GLOBAL_SETTINGS = linkedMapOf(
        "gl_es" to "true",              // ask for an OpenGL ES screen (desktop OpenGL doesn't exist on Android)
        "vid_preferbackend" to "2",     // 2 = the OpenGL ES renderer
        "vid_fullscreen" to "true",
        "queryiwad" to "false",         // never show UZDoom's own game picker: BoomDroid already chose
        "use_mouse" to "false",         // Android reports touches as a mouse; ignore them in game
        "use_joystick" to "true",
    )

    /**
     * Bump when [CONTROLS] changes, so everyone gets the new layout once.
     *   1 = milestone 2
     *   2 = Select freed up for BoomDroid's in-game menu (Select + Start)
     */
    private const val CONTROLS_VERSION = 2

    /**
     * The controller layout, as UZDoom console commands: `bind <button> <action>`. A `+` action
     * is held (fires while the button is down). Same layout as Chocolate Doom, plus jump on X:
     *   A and RT fire, LT runs, B uses, X jumps, Y automap, LB/RB weapons, Start menu.
     * Select is unbound: EngineActivity keeps it for BoomDroid's menu (Select + Start).
     * UZDoom's own defaults do the rest: left stick moves, right stick turns and looks.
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
        "unbind pad_back",   // UZDoom's default puts the automap here too; Y already has it
    )

    /**
     * The file of [CONTROLS] to run with -exec, or null once they've been applied.
     * Players can rebind buttons in UZDoom's menu and UZDoom saves that in its .ini, so running
     * our binds every launch would undo their changes. Like Chocolate Doom's defaults: once.
     */
    private fun controlsFile(root: File, configDir: File): File? {
        // A layout chosen in Settings is applied at every start (it replaces the once-only defaults).
        ControlStore.loadIfCustom(root)?.let { map ->
            return File(configDir, "boomdroid-controls.cfg").apply { writeText(map.uzdoomCommands().joinToString("\n", postfix = "\n")) }
        }
        val versionFile = File(configDir, "boomdroid-controls-Doom")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= CONTROLS_VERSION) return null

        versionFile.writeText(CONTROLS_VERSION.toString())
        return File(configDir, "boomdroid-controls.cfg").apply {
            writeText(CONTROLS.joinToString("\n", postfix = "\n"))
        }
    }
}
