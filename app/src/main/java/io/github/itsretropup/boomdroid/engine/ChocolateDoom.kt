package io.github.itsretropup.boomdroid.engine

import android.content.Context
import java.io.File

/**
 * Everything the launcher does before Chocolate Doom can start:
 *  1. put the game's IWAD where the C code can open it,
 *  2. write controller-friendly settings the first time,
 *  3. build the command line.
 *
 * It's an `object` (one shared instance) because it keeps no state of its own; it only works
 * on files. Call it from a background thread, because copying a 28 MB WAD takes a moment.
 */
object ChocolateDoom {

    /**
     * Where BoomDroid keeps its files for now: the app's own folder on shared storage
     * (Android/data/io.github.itsretropup.boomdroid/files). It needs no permission, and you
     * can see it over USB. In milestone 4 the setup wizard lets you choose the real
     * BoomDroid folder, and this function is the one place that changes.
     */
    fun dataFolder(context: Context): File = context.getExternalFilesDir(null) ?: context.filesDir

    /**
     * Copies a bundled IWAD (e.g. "freedoom1.wad") out of the APK into iwads/ and returns it.
     *
     * Why copy? Assets live *inside* the APK, which is a zip file. Kotlin can read them through
     * Android's AssetManager, but the C engine uses plain `fopen()`, which needs a real file.
     */
    fun installBundledIwad(context: Context, fileName: String): File {
        val dir = File(dataFolder(context), "iwads").apply { mkdirs() }
        val target = File(dir, fileName)

        // Only copy when the file is missing, or the app was updated since we copied it
        // (a new APK might bring a newer Freedoom).
        val appUpdatedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (target.exists() && target.lastModified() >= appUpdatedAt) return target

        // Copy to a temporary name, then rename. Renaming is instant, so if the copy is cut
        // short (app killed, storage full) we never leave half a WAD behind for the engine.
        val partial = File(dir, "$fileName.partial")
        context.assets.open("freedoom/$fileName").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        if (!partial.renameTo(target)) error("Could not save $fileName")
        return target
    }

    /**
     * Prepares the settings and save folder and returns the command line for [iwad].
     * Saves get a folder per game for now (per profile in milestone 5): a save from one game
     * can't be loaded in another, so mixing them would fill the load menu with broken saves.
     */
    fun arguments(context: Context, iwad: File): List<String> {
        val root = dataFolder(context)
        val configDir = File(root, "config/chocolate-doom").apply { mkdirs() }
        val mainConfig = File(configDir, "default.cfg")
        val extraConfig = File(configDir, "chocolate-doom.cfg")
        applyDefaults(configDir, mainConfig, extraConfig)
        val saveDir = File(root, "saves/chocolate-doom/${iwad.nameWithoutExtension}").apply { mkdirs() }
        return CommandLine.chocolateDoom(
            iwad = iwad.absolutePath,
            mainConfig = mainConfig.absolutePath,
            extraConfig = extraConfig.absolutePath,
            saveDir = saveDir.absolutePath,
        )
    }

    /**
     * Bump this whenever the defaults below change: everyone then gets the new defaults once.
     *   1 = milestone 2 (the restart's first engine build)
     */
    private const val DEFAULTS_VERSION = 1

    /**
     * Writes our defaults into the two settings files, but only the first time (or after
     * [DEFAULTS_VERSION] goes up).
     *
     * Why not every launch? When you quit, Chocolate Doom writes its full settings back to
     * these files, including anything you changed in its Options menu. Rewriting them on every
     * launch would undo your choices.
     */
    private fun applyDefaults(dir: File, mainConfig: File, extraConfig: File) {
        val versionFile = File(dir, "boomdroid-defaults-version")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= DEFAULTS_VERSION) return

        for ((file, settings) in listOf(mainConfig to DEFAULT_CFG, extraConfig to CHOCOLATE_DOOM_CFG)) {
            val old = if (file.exists()) file.readText() else ""
            file.writeText(ConfigFile.merge(old, settings))
        }
        versionFile.writeText(DEFAULTS_VERSION.toString())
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
    private val DEFAULT_CFG = linkedMapOf(
        "use_mouse" to "0",       // touches also count as a mouse on Android: off
        "use_joystick" to "1",
        "joyb_fire" to "0",       // virtual 0 -> right trigger
        "joyb_use" to "1",        // virtual 1 -> B
        "joyb_speed" to "2",      // virtual 2 -> left trigger (hold to run)
        "joyb_strafe" to "-1",    // -1 = not on any button
        "screenblocks" to "10",   // full-width view with the status bar
    )

    /** chocolate-doom.cfg: Chocolate Doom's own extra settings. */
    private val CHOCOLATE_DOOM_CFG = linkedMapOf(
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
        "joystick_physical_button0" to "22", // fire        = right trigger (A too: see boomdroid_input.c)
        "joystick_physical_button1" to "1",  // use         = B
        "joystick_physical_button2" to "21", // run         = left trigger
        "joystick_physical_button3" to "6",  // menu        = Start
        "joystick_physical_button4" to "3",  // automap     = Y
        "joystick_physical_button5" to "9",  // prev weapon = left shoulder
        "joystick_physical_button6" to "10", // next weapon = right shoulder
    )
}
