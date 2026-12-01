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
        var text = Ini.merge(if (config.exists()) config.readText() else "", "GlobalSettings", GLOBAL_SETTINGS)
        text = withPadBindings(configDir, root, text)
        config.writeText(text)
        game.saveDir.mkdirs()

        val args = CommandLine.uzdoom(
            iwad = game.iwad.absolutePath,
            config = config.absolutePath,
            saveDir = game.saveDir.absolutePath,
            exec = null,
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
    internal fun copyAssetFolder(context: Context, path: String, target: File) {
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
        // UZDoom has a guard for handheld PCs: if a keyboard key and a pad button arrive at the
        // same moment, it turns the keyboard off and shows a message box. BoomDroid's on-screen
        // keyboard sends keyboard keys while you hold a pad, so the guard must stay off.
        "joykey_stop_conflict" to "0",
    )

    /**
     * Bump when [PAD_BINDINGS] changes, so everyone gets the new layout once.
     *   1 = milestone 2 (written with an -exec file)
     *   2 = Select freed up for BoomDroid's in-game menu (Select + Start)
     *   3 = written straight into uzdoom.ini instead (see [withPadBindings])
     *   4 = the same layout for Heretic, Hexen, Strife and Chex Quest
     *   5 = the backtick key bound to the console (see [CONSOLE_BINDING])
     *   6 = bigger console text (see [CONSOLE_TEXT])
     */
    private const val CONTROLS_VERSION = 6

    /**
     * The controller layout, as the lines UZDoom keeps in its ini file under [Doom.Bindings]:
     * key name = action. A + action is held (it acts while the button is down).
     *   A and RT fire, LT runs, B uses, X jumps, Y automap, LB/RB weapons, Start menu.
     * Select is left alone: EngineActivity keeps it for BoomDroid's menu (Select).
     * UZDoom's own defaults do the rest: left stick moves, right stick turns and looks, and the
     * D-pad works the inventory in Heretic, Hexen and Strife (left and right pick, down uses).
     */
    private val PAD_BINDINGS = linkedMapOf(
        "Pad_A" to "+attack",
        "RTrigger" to "+attack",
        "LTrigger" to "+speed",
        "Pad_B" to "+use",
        "Pad_X" to "+jump",
        "Pad_Y" to "togglemap",
        "LShoulder" to "weapprev",
        "RShoulder" to "weapnext",
        "Pad_Start" to "menu_main",
    )

    /**
     * The backtick key (left of 1 on a PC keyboard) opens and closes the console. It already
     * does by default, but BoomDroid's Console button relies on it, so we write it in for
     * anyone who unbound it. UZDoom names that key "`" in its ini file.
     */
    private val CONSOLE_BINDING = mapOf("`" to "toggleconsole")

    /**
     * Console text three times as big (milestone T4). By default UZDoom draws its console font
     * at 1x on the Thor's 1920 x 1080 screen, which Alex found very small. con_scale picks the
     * size: the engine turns a value v into a scale of (v + 1) / 2, and never more than fits
     * the screen, which is 3x on the Thor. So 6 means "3x" (measured on the Thor: 2 gave 1x,
     * 4 gave 2x). It's a matter of taste, so like the controls it's written once (version 6),
     * and a change you make in UZDoom's options afterwards stays.
     *
     * UZDoom keeps console settings in two places: [GlobalSettings] and a "ConsoleVariables"
     * section per game, so we write both.
     */
    private val CONSOLE_TEXT = mapOf("con_scale" to "6")
    private val CONSOLE_TEXT_SECTIONS = listOf(
        "GlobalSettings", "Doom.ConsoleVariables", "Heretic.ConsoleVariables",
        "Hexen.ConsoleVariables", "Strife.ConsoleVariables", "Chex.ConsoleVariables",
    )

    /**
     * UZDoom keeps one set of bindings per game, in its own section of the ini: "[Doom.Bindings]"
     * for Doom, Doom II, Final Doom and Freedoom, and a section each for the others. (Chex Quest
     * has its own, "Chex", not Doom's.)
     */
    private const val DOOM_SECTION = "Doom.Bindings"
    private val OTHER_SECTIONS = listOf("Heretic.Bindings", "Hexen.Bindings", "Strife.Bindings", "Chex.Bindings")

    /**
     * Puts [PAD_BINDINGS] into the ini [text], once per [CONTROLS_VERSION]. After that the
     * player's own choices in UZDoom's Options > Customize Controls are theirs: UZDoom saves them
     * in this same file, and we leave them alone.
     *
     * Version 4 only adds the sections of the new games: anyone who already had the Doom layout
     * keeps whatever they changed in it since.
     *
     * Why the ini file and not an -exec file of `bind` commands, as before? On Alex's Thor the
     * exec binds ran but the saved ini ended up with no pad bindings at all, so every button was
     * dead (only the sticks, which aren't bindings, worked). Writing the lines ourselves, where
     * UZDoom reads its bindings from when it starts, doesn't depend on that.
     *
     * It also tidies two files an earlier build left behind: the old -exec file, and the
     * controls.json of the short-lived remapping screen.
     */
    private fun withPadBindings(configDir: File, root: File, text: String): String {
        val versionFile = File(configDir, "boomdroid-controls-Doom")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= CONTROLS_VERSION) return text

        var result = text
        if (applied < 3) {
            File(configDir, "boomdroid-controls.cfg").delete()
            File(root, "configs/controls.json").delete()
            result = Ini.merge(result, DOOM_SECTION, PAD_BINDINGS)
        }
        if (applied < 4) {
            for (section in OTHER_SECTIONS) result = Ini.merge(result, section, PAD_BINDINGS)
        }
        // Version 5 only adds the console key, so it leaves your own pad changes alone.
        if (applied < 5) {
            for (section in listOf(DOOM_SECTION) + OTHER_SECTIONS) {
                result = Ini.merge(result, section, CONSOLE_BINDING)
            }
        }
        // Version 6 only makes the console text bigger.
        for (section in CONSOLE_TEXT_SECTIONS) result = Ini.merge(result, section, CONSOLE_TEXT)
        versionFile.writeText(CONTROLS_VERSION.toString())
        return result
    }
}
