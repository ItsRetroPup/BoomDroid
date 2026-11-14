package io.github.itsretropup.boomdroid.engine

import android.content.Context
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Storage
import java.io.File

/**
 * Everything the launcher must do before Chocolate Doom can start:
 *  1. put the game's IWAD somewhere the C code can open it,
 *  2. apply controller-friendly settings,
 *  3. build the command-line arguments.
 *
 * It's an `object` (a single shared instance) because it holds no state of its own:
 * it just works on files. Call its functions from a background thread: they touch files.
 */
object ChocolateDoom {

    /**
     * Copies a bundled IWAD (e.g. "freedoom1.wad") from the APK's assets into
     * [Storage.iwads] and returns where it is.
     *
     * Why copy? Assets live *inside* the APK zip. Kotlin can read them through Android's
     * AssetManager, but C code uses plain `fopen()`, which needs a real file on disk.
     *
     * This is slow (about 28 MB), so call it from a background thread.
     */
    fun installBundledIwad(context: Context, storage: Storage, fileName: String): File {
        val target = File(storage.iwads, fileName)

        // Only copy when the file is missing, or the app was updated since we copied it
        // (a new APK might bring a newer Freedoom).
        val appUpdatedAt = context.packageManager
            .getPackageInfo(context.packageName, 0).lastUpdateTime
        if (target.exists() && target.lastModified() >= appUpdatedAt) return target

        // Copy to a temporary name first and rename at the end. Renaming is instant, so if
        // the copy is interrupted (app killed, storage full) we never leave a half-written
        // WAD behind that would crash the engine next time.
        val partial = File(storage.iwads, "$fileName.partial")
        context.assets.open("freedoom/$fileName").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        if (!partial.renameTo(target)) error("Could not save $fileName")
        return target
    }

    /**
     * The arguments for the C `main()`. Chocolate Doom reads these exactly like on a PC
     * (the full list is built in [CommandLine.chocolateDoom]):
     *  -iwad         which game data file to play
     *  -file, -deh   the profile's mods, in load order
     *  -config       its main settings file (the original Doom settings)
     *  -extraconfig  its extended settings file (Chocolate Doom's own additions)
     *  -savedir      where to keep saved games.
     *
     * Saves get their own folder per profile (or per game, when playing without mods).
     * A save made with a mod can't be loaded without it, and vice versa, so mixing them in
     * one folder would fill your load menu with saves that crash or look wrong.
     */
    fun arguments(
        storage: Storage,
        iwad: File,
        game: KnownGame,
        mods: List<ModFile> = emptyList(),
        profileId: Long? = null,
    ): List<String> {
        val dir = File(storage.configs, "chocolate-doom").apply { mkdirs() }
        val mainConfig = File(dir, "default.cfg")
        val extraConfig = File(dir, "chocolate-doom.cfg")
        applyDefaults(dir, mainConfig, extraConfig)
        // Plain game: named after the game's usual IWAD name, the same folder Chocolate Doom
        // itself used in milestone 3, so those saves carry over. Profile: profile-<id>.
        val saveFolder = if (profileId == null) game.defaultFileName else "profile-$profileId"
        val saveDir = File(storage.saves, "chocolate-doom/$saveFolder").apply { mkdirs() }
        return CommandLine.chocolateDoom(
            iwad = iwad.absolutePath,
            mods = mods,
            mainConfig = mainConfig.absolutePath,
            extraConfig = extraConfig.absolutePath,
            saveDir = saveDir.absolutePath,
        )
    }

    /**
     * Bump this whenever the defaults below change. Players who already have config files
     * then get the new defaults once, on their next launch.
     *   1 = milestone 3 first version (A fires)
     *   2 = right trigger fires, left trigger runs
     */
    private const val DEFAULTS_VERSION = 2

    /**
     * Writes our default settings into Chocolate Doom's two config files, but only when
     * they are new to this player: the first launch, or after [DEFAULTS_VERSION] goes up.
     *
     * Why not every launch? When you quit, Chocolate Doom saves its full settings back to
     * these files, including anything you changed in its Options menu. Rewriting them every
     * time would undo your choices.
     *
     * Why *merge* instead of replacing the file? A file that already exists holds every
     * setting Chocolate Doom knows about (screen size, volume...). We only change the lines
     * we have defaults for and keep the rest.
     */
    private fun applyDefaults(dir: File, mainConfig: File, extraConfig: File) {
        val versionFile = File(dir, "boomdroid-defaults-version")
        val applied = versionFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        if (applied >= DEFAULTS_VERSION) return

        mergeSettings(mainConfig, DEFAULT_CFG)
        mergeSettings(extraConfig, CHOCOLATE_DOOM_CFG)
        versionFile.writeText(DEFAULTS_VERSION.toString())
    }

    /** Sets each "name value" in [settings] inside [file], keeping its other lines. */
    private fun mergeSettings(file: File, settings: Map<String, String>) {
        // Each line is "name value"; the name is everything before the first space.
        val lines = if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
        val kept = lines.filter { line -> line.substringBefore(' ') !in settings }
        val ours = settings.map { (name, value) -> "$name $value" }
        file.writeText((kept + ours).joinToString("\n", postfix = "\n"))
    }

    // --- Default settings --------------------------------------------------------------
    // Chocolate Doom's config format is one "name value" pair per line. Anything we leave
    // out keeps Chocolate Doom's own default.
    //
    // Controller buttons work in two steps:
    //   joyb_<action> N                 -> action uses "virtual button" N
    //   joystick_physical_buttonN B     -> virtual button N is physical button B
    // Physical button numbers come from SDL (by position, Xbox-style names), plus two that
    // Chocolate Doom adds for the triggers:
    //   0 A (bottom)  1 B (right)  2 X (left)  3 Y (top)  4 Select/Back  6 Start
    //   9 left shoulder  10 right shoulder  21 left trigger  22 right trigger
    // SDL's stick axes: 0 left X, 1 left Y, 2 right X, 3 right Y

    /** default.cfg: settings that existed in the original 1993 Doom. */
    private val DEFAULT_CFG = linkedMapOf(
        "use_mouse" to "0",       // touches also count as a mouse on Android: off
        "use_joystick" to "1",
        "joyb_fire" to "0",       // virtual 0 -> right trigger
        "joyb_use" to "1",        // virtual 1 -> B
        "joyb_speed" to "2",      // virtual 2 -> left trigger (hold to run)
        "joyb_strafe" to "-1",    // -1 = not on any button
        "screenblocks" to "10",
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
        "use_analog" to "1",      // smooth stick turning
        "joystick_x_axis" to "2", // turn: right stick X
        "joystick_x_invert" to "0",
        "joystick_y_axis" to "1", // forward/back: left stick Y
        "joystick_y_invert" to "0",
        "joystick_strafe_axis" to "0", // strafe: left stick X
        "joystick_strafe_invert" to "0",
        "joystick_look_axis" to "-1",  // Doom has no looking up/down
        "joyb_menu_activate" to "3",
        "joyb_toggle_automap" to "4",
        "joyb_prevweapon" to "5",
        "joyb_nextweapon" to "6",
        "joyb_strafeleft" to "-1",
        "joyb_straferight" to "-1",
        "joystick_physical_button0" to "22", // fire      = right trigger (A too: see boomdroid_input.c)
        "joystick_physical_button1" to "1",  // use       = B
        "joystick_physical_button2" to "21", // run       = left trigger
        "joystick_physical_button3" to "6",  // menu      = Start
        "joystick_physical_button4" to "3",  // automap   = Y
        "joystick_physical_button5" to "9",  // prev weapon = left shoulder
        "joystick_physical_button6" to "10", // next weapon = right shoulder
    )
}
