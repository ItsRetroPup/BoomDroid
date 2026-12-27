package io.github.itsretropup.boomdroid.engine

import android.content.Context
import io.github.itsretropup.boomdroid.library.DataFolder
import java.io.File

/**
 * Everything the launcher does before Chocolate Doom can start:
 *  1. write controller-friendly settings the first time,
 *  2. pick the save folder,
 *  3. build the command line.
 *
 * It's an `object` (one shared instance) because it keeps no state of its own; it only works
 * on files. Call it from a background thread.
 */
object ChocolateDoom {

    /**
     * The BoomDroid folder the setup wizard chose (see DataFolder). The app's own folder is only
     * a fallback that the launcher never actually reaches: it runs the wizard first.
     */
    fun dataFolder(context: Context): File =
        DataFolder.get(context) ?: context.getExternalFilesDir(null) ?: context.filesDir

    /**
     * Prepares the settings and the save folder, and returns the command line for [game].
     * The profile chose the save folder and the mods (see [Game]).
     */
    fun arguments(context: Context, game: Game): List<String> =
        prepare(dataFolder(context), Engine.CHOCOLATE_DOOM, game, DEFAULTS_VERSION, DEFAULT_CFG, CHOCOLATE_DOOM_CFG)

    /**
     * The work behind [arguments], shared with [CrispyDoom]: Crispy Doom is built on Chocolate
     * Doom and keeps its settings in the same two-file format, so only the folder and the
     * default settings differ. No Android code here, so CrispyDoomTest can run it.
     *
     * @param defaultsVersion bump it when an engine's defaults change (see [applyDefaults]).
     */
    internal fun prepare(
        root: File,
        engine: Engine,
        game: Game,
        defaultsVersion: Int,
        mainDefaults: Map<String, String>,
        extraDefaults: Map<String, String>,
    ): List<String> {
        val configDir = File(root, "configs/${engine.folder}").apply { mkdirs() }
        val mainConfig = File(configDir, "default.cfg")
        val extraConfig = File(configDir, "${engine.folder}.cfg")
        applyDefaults(configDir, defaultsVersion, mapOf(mainConfig to mainDefaults, extraConfig to extraDefaults))
        applyButtons(engine, mainConfig, extraConfig, game)
        game.saveDir.mkdirs()
        return CommandLine.chocolateDoom(
            iwad = game.iwad.absolutePath,
            mainConfig = mainConfig.absolutePath,
            extraConfig = extraConfig.absolutePath,
            saveDir = game.saveDir.absolutePath,
            content = game.content,
        )
    }

    /**
     * The profile's controller layout (its Buttons step, F1), written at every launch, unlike
     * the defaults: the Buttons step is where buttons are changed, so a change made in Chocolate
     * Doom's own setup is replaced. (BoomDroid's layout is in ButtonMap.defaults.)
     */
    private fun applyButtons(engine: Engine, mainConfig: File, extraConfig: File, game: Game) {
        val layout = game.layout.ifEmpty { ButtonMap.effective(engine, true, emptyMap()) }
        val (main, extra) = ButtonMap.chocolateSettings(layout)
        for ((file, settings) in listOf(mainConfig to main, extraConfig to extra)) {
            file.writeText(ConfigFile.merge(if (file.exists()) file.readText() else "", settings))
        }
    }

    /**
     * Bump this whenever the defaults below change: everyone then gets the new defaults once.
     *   1 = milestone 2 (the restart's first engine build)
     */
    private const val DEFAULTS_VERSION = 1

    /**
     * Writes our defaults into the two settings files, but only the first time (or after
     * [version] goes up).
     *
     * Why not every launch? When you quit, Chocolate Doom writes its full settings back to
     * these files, including anything you changed in its Options menu. Rewriting them on every
     * launch would undo your choices.
     */
    private fun applyDefaults(dir: File, version: Int, defaults: Map<File, Map<String, String>>) {
        val versionFile = File(dir, "boomdroid-defaults-version")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= version) return

        for ((file, settings) in defaults) {
            val old = if (file.exists()) file.readText() else ""
            file.writeText(ConfigFile.merge(old, settings))
        }
        versionFile.writeText(version.toString())
    }

    // --- Default settings --------------------------------------------------------------
    // Anything we leave out keeps Chocolate Doom's own default.
    //
    // Controller buttons work in two steps:
    //   joyb_<action> N                 -> the action uses "virtual button" N
    //   joystick_physical_buttonN B     -> virtual button N is physical button B
    // Physical button numbers come from SDL (Xbox-style positions), plus two that Chocolate
    // Doom adds for the triggers:
    //   0 A (bottom)  1 B (right)  2 X (left)  3 Y (top)  4 Select  6 Start
    //   9 left shoulder  10 right shoulder  21 left trigger  22 right trigger
    // SDL's stick axes: 0 left X, 1 left Y, 2 right X, 3 right Y
    // This gives the layout from the old build: A or RT fire, LT (hold) runs, B uses,
    // Y automap, LB / RB weapons, Start menu.

    /** default.cfg: settings that existed in the original 1993 Doom. */
    internal val DEFAULT_CFG = linkedMapOf(
        "use_mouse" to "0",       // touches also count as a mouse on Android: off
        "use_joystick" to "1",
        "joyb_fire" to "0",       // virtual 0 -> right trigger
        "joyb_use" to "1",        // virtual 1 -> B
        "joyb_speed" to "2",      // virtual 2 -> left trigger (hold to run)
        "joyb_strafe" to "-1",    // -1 = not on any button
        "screenblocks" to "10",   // full-width view with the status bar
    )

    /** chocolate-doom.cfg: Chocolate Doom's own extra settings. */
    internal val CHOCOLATE_DOOM_CFG = linkedMapOf(
        "fullscreen" to "1",
        "show_endoom" to "0",     // skip the DOS text screen after quitting
        "use_gamepad" to "1",
        // Must not be empty, or Chocolate Doom never looks for a controller. This dummy ID
        // matches nothing, so it picks the first one (the built-in pad) and saves its real ID.
        "joystick_guid" to "\"00000000000000000000000000000000\"",
        "joystick_index" to "0",
        "use_analog" to "1",           // smooth stick turning
        "joystick_x_axis" to "2",      // turn: right stick X
        "joystick_x_invert" to "0",
        "joystick_y_axis" to "1",      // forward/back: left stick Y
        "joystick_y_invert" to "0",
        "joystick_strafe_axis" to "0", // strafe: left stick X
        "joystick_strafe_invert" to "0",
        "joystick_look_axis" to "-1",  // classic Doom can't look up or down
        "joyb_menu_activate" to "3",
        "joyb_toggle_automap" to "4",
        "joyb_prevweapon" to "5",
        "joyb_nextweapon" to "6",
        "joyb_strafeleft" to "-1",
        "joyb_straferight" to "-1",
        "joystick_physical_button0" to "22", // fire        = right trigger (the profile's layout replaces these: applyButtons)
        "joystick_physical_button1" to "1",  // use         = B
        "joystick_physical_button2" to "21", // run         = left trigger
        "joystick_physical_button3" to "6",  // menu        = Start
        "joystick_physical_button4" to "3",  // automap     = Y
        "joystick_physical_button5" to "9",  // prev weapon = left shoulder
        "joystick_physical_button6" to "10", // next weapon = right shoulder
    )
}
