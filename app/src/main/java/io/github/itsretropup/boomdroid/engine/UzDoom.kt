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
        val config = profileConfig(configDir, game.profileId)
        var text = Ini.merge(if (config.exists()) config.readText() else "", "GlobalSettings", GLOBAL_SETTINGS)
        text = withDefaults(versionFile(configDir, game.profileId), configDir, root, text)
        // The profile's buttons, at every launch: the Buttons step is where they're changed.
        if (game.layout.isNotEmpty()) {
            for (section in BINDING_SECTIONS) text = Ini.merge(text, section, ButtonMap.uzdoomBindings(game.layout))
        }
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

    // --- One settings file per profile (F1) --------------------------------------------------

    /**
     * Each profile has its own UZDoom settings file, configs/uzdoom/profiles/<id>.ini, so that
     * "Reset display settings" in one profile leaves the others alone (Alex, F1).
     *
     * Moving in: before F1 every profile shared configs/uzdoom/uzdoom.ini. The first time a
     * profile starts, it gets a COPY of that file, with everything you'd already changed, and
     * from then on its own copy. The shared file itself is never changed or deleted.
     */
    private fun profileConfig(configDir: File, profileId: String): File {
        val shared = File(configDir, "uzdoom.ini")
        if (profileId.isEmpty()) return shared
        val own = File(configDir, "profiles/$profileId.ini")
        if (!own.exists()) {
            own.parentFile?.mkdirs()
            if (shared.exists()) {
                shared.copyTo(own)
                // It also inherits which of our one-off defaults the shared file already had.
                val sharedVersion = File(configDir, "boomdroid-controls-Doom")
                if (sharedVersion.exists()) sharedVersion.copyTo(versionFile(configDir, profileId), overwrite = true)
            }
        }
        return own
    }

    /** Which of our one-off defaults a profile's settings file already has (see [withDefaults]). */
    private fun versionFile(configDir: File, profileId: String): File =
        if (profileId.isEmpty()) File(configDir, "boomdroid-controls-Doom") else File(configDir, "profiles/$profileId.version")

    /**
     * "Reset display settings" in the profile editor: puts BoomDroid's console text size and
     * main-menu scale back in this profile's settings file, even if they were changed in
     * UZDoom's own options. Only this profile's file. Returns false if the profile hasn't been
     * played yet (it has no file, and will start with the defaults anyway).
     */
    fun resetDisplay(root: File, profileId: String): Boolean {
        val file = File(root, "configs/uzdoom/profiles/$profileId.ini")
        if (!file.exists()) return false
        var text = file.readText()
        for (section in CONSOLE_TEXT_SECTIONS) text = Ini.merge(text, section, CONSOLE_TEXT)
        text = Ini.merge(text, "GlobalSettings", MENU_SCALE)
        file.writeText(text)
        return true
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
     * them. Only copied again after an app update.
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
     * Bump when a one-off default below changes, so every profile gets it once.
     *   1 = milestone 2 (written with an -exec file)
     *   2 = Select freed up for BoomDroid's in-game menu
     *   3 = written straight into uzdoom.ini instead
     *   4 = the same layout for Heretic, Hexen, Strife and Chex Quest
     *   5 = the backtick key bound to the console (see [CONSOLE_BINDING])
     *   6 = bigger console text (see [CONSOLE_TEXT])
     *   7 = a smaller main menu (see [MENU_SCALE])
     * Versions 1 to 4 were the controller layout. Since F1 the layout is the profile's own,
     * written at every launch (ButtonMap.uzdoomBindings), so those steps are gone.
     */
    private const val CONTROLS_VERSION = 8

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
     * 4 gave 2x). It's a matter of taste, so it's written once (version 6), and a change you
     * make in UZDoom's options afterwards stays (until "Reset display settings").
     *
     * UZDoom keeps console settings in two places: [GlobalSettings] and a "ConsoleVariables"
     * section per game, so we write both.
     */
    private val CONSOLE_TEXT = mapOf("con_scale" to "6")

    /**
     * A slightly smaller main menu (milestone F1). Alex found UZDoom's main menu (New Game,
     * Options...) a bit cut off on the Thor. By default UZDoom stretches the menu's 320 x 200
     * layout to fill the screen (about 4.5x on the Thor). m_cleanscale draws it at UZDoom's
     * "clean" scale instead, which is 3x at 1920 x 1080: about two thirds of the size, so the
     * whole menu fits. It's one setting for every game, kept in [GlobalSettings]. Written once
     * (version 7), so a change you make in UZDoom's options afterwards stays (until "Reset
     * display settings").
     */
    private val MENU_SCALE = mapOf("m_cleanscale" to "true")

    private val CONSOLE_TEXT_SECTIONS = listOf(
        "GlobalSettings", "Doom.ConsoleVariables", "Heretic.ConsoleVariables",
        "Hexen.ConsoleVariables", "Strife.ConsoleVariables", "Chex.ConsoleVariables", "Hacx.ConsoleVariables",
    )

    /**
     * UZDoom keeps one set of bindings per game, in its own section of the ini: "[Doom.Bindings]"
     * for Doom, Doom II, Final Doom and Freedoom, and a section each for the others. (Chex Quest
     * has its own, "Chex", not Doom's.)
     */
    private val BINDING_SECTIONS = listOf("Doom.Bindings", "Heretic.Bindings", "Hexen.Bindings", "Strife.Bindings", "Chex.Bindings", "Hacx.Bindings")

    /**
     * Puts our one-off defaults into the ini [text], once per [CONTROLS_VERSION], recorded in
     * [versionFile]. After that they're yours: UZDoom saves your own changes in this same file,
     * and we leave them alone.
     *
     * It also tidies two files a much earlier build left behind: an old -exec file, and the
     * controls.json of a short-lived remapping screen.
     */
    private fun withDefaults(versionFile: File, configDir: File, root: File, text: String): String {
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= CONTROLS_VERSION) return text

        var result = text
        if (applied < 3) {
            File(configDir, "boomdroid-controls.cfg").delete()
            File(root, "configs/controls.json").delete()
        }
        if (applied < 5) {
            for (section in BINDING_SECTIONS) result = Ini.merge(result, section, CONSOLE_BINDING)
        }
        if (applied < 6) {
            for (section in CONSOLE_TEXT_SECTIONS) result = Ini.merge(result, section, CONSOLE_TEXT)
        }
        if (applied < 7) result = Ini.merge(result, "GlobalSettings", MENU_SCALE)
        // Version 8 added Hacx, which UZDoom keeps in sections of its own. Only those new
        // sections get the defaults, so nothing you changed for the other games is touched.
        if (applied in 5..7) {
            result = Ini.merge(result, "Hacx.Bindings", CONSOLE_BINDING)
            result = Ini.merge(result, "Hacx.ConsoleVariables", CONSOLE_TEXT)
        }
        versionFile.parentFile?.mkdirs()
        versionFile.writeText(CONTROLS_VERSION.toString())
        return result
    }
}
