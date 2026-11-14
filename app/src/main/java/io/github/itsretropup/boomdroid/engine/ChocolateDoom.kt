package io.github.itsretropup.boomdroid.engine

import android.content.Context
import java.io.File

/**
 * Everything the launcher must do before Chocolate Doom can start:
 *  1. put the game's IWAD somewhere the C code can open it,
 *  2. write controller-friendly settings the first time,
 *  3. build the command-line arguments.
 *
 * It's an `object` (a single shared instance) because it holds no state of its own:
 * it just works on files.
 */
object ChocolateDoom {

    /**
     * Copies a bundled IWAD (e.g. "freedoom1.wad") from the APK's assets into the app's
     * private storage and returns where it is.
     *
     * Why copy? Assets live *inside* the APK zip. Kotlin can read them through Android's
     * AssetManager, but C code uses plain `fopen()`, which needs a real file on disk.
     *
     * This is slow (about 28 MB), so call it from a background thread.
     */
    fun installBundledIwad(context: Context, fileName: String): File {
        val dir = File(context.filesDir, "iwads").apply { mkdirs() }
        val target = File(dir, fileName)

        // Only copy when the file is missing, or the app was updated since we copied it
        // (a new APK might bring a newer Freedoom).
        val appUpdatedAt = context.packageManager
            .getPackageInfo(context.packageName, 0).lastUpdateTime
        if (target.exists() && target.lastModified() >= appUpdatedAt) return target

        // Copy to a temporary name first and rename at the end. Renaming is instant, so if
        // the copy is interrupted (app killed, storage full) we never leave a half-written
        // WAD behind that would crash the engine next time.
        val partial = File(dir, "$fileName.partial")
        context.assets.open("freedoom/$fileName").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        if (!partial.renameTo(target)) error("Could not save $fileName")
        return target
    }

    /** Folder for Chocolate Doom's settings files. */
    private fun configDir(context: Context) =
        File(context.filesDir, "chocolate-doom").apply { mkdirs() }

    /**
     * The arguments for the C `main()`. Chocolate Doom reads these exactly like on a PC:
     *  -iwad         which game data file to play
     *  -config       its main settings file (the original Doom settings)
     *  -extraconfig  its extended settings file (Chocolate Doom's own additions)
     */
    fun arguments(context: Context, iwad: File): List<String> {
        val dir = configDir(context)
        val mainConfig = File(dir, "default.cfg")
        val extraConfig = File(dir, "chocolate-doom.cfg")
        writeIfMissing(mainConfig, DEFAULT_CFG)
        writeIfMissing(extraConfig, CHOCOLATE_DOOM_CFG)
        return listOf(
            "-iwad", iwad.absolutePath,
            "-config", mainConfig.absolutePath,
            "-extraconfig", extraConfig.absolutePath,
        )
    }

    /**
     * Only writes our defaults the very first time. After that, Chocolate Doom saves its
     * own copy when you quit (including anything you changed in its Options menu), and we
     * must not overwrite the player's choices.
     */
    private fun writeIfMissing(file: File, text: String) {
        if (!file.exists()) file.writeText(text)
    }

    // --- Default settings --------------------------------------------------------------
    // Chocolate Doom's config format is one "name value" pair per line. Anything we leave
    // out keeps Chocolate Doom's own default.
    //
    // Controller buttons work in two steps:
    //   joyb_<action> N                 -> action uses "virtual button" N
    //   joystick_physical_buttonN B     -> virtual button N is physical SDL button B
    // SDL's button numbers (by position, Xbox-style names):
    //   0 A (bottom)  1 B (right)  2 X (left)  3 Y (top)  4 Select/Back  6 Start
    //   9 left shoulder  10 right shoulder
    // SDL's stick axes: 0 left X, 1 left Y, 2 right X, 3 right Y

    /** default.cfg: settings that existed in the original 1993 Doom. */
    private val DEFAULT_CFG = """
        use_mouse 0
        use_joystick 1
        joyb_fire 0
        joyb_use 1
        joyb_speed 2
        joyb_strafe -1
        screenblocks 10

    """.trimIndent()

    /** chocolate-doom.cfg: Chocolate Doom's own extra settings. */
    private val CHOCOLATE_DOOM_CFG = """
        fullscreen 1
        show_endoom 0
        use_gamepad 1
        joystick_guid "00000000000000000000000000000000"
        joystick_index 0
        use_analog 1
        joystick_x_axis 2
        joystick_x_invert 0
        joystick_y_axis 1
        joystick_y_invert 0
        joystick_strafe_axis 0
        joystick_strafe_invert 0
        joystick_look_axis -1
        joyb_menu_activate 3
        joyb_toggle_automap 4
        joyb_prevweapon 5
        joyb_nextweapon 6
        joyb_strafeleft -1
        joyb_straferight -1
        joystick_physical_button0 0
        joystick_physical_button1 1
        joystick_physical_button2 2
        joystick_physical_button3 6
        joystick_physical_button4 3
        joystick_physical_button5 9
        joystick_physical_button6 10

    """.trimIndent()
}
