package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import java.io.File

/**
 * Everything the launcher must do before Raze can start (the Raze twin of [UzDoom]):
 *  1. copy Raze's own data files (raze.pk3 and its soundfont) out of the APK,
 *  2. write our settings: where to find the games, Raze's files, and the controller layout,
 *  3. build the command line and the environment variables.
 *
 * Call its functions from a background thread: they touch files.
 */
object Raze {

    /**
     * Gets everything ready to play the game whose main file is [gameFile] (BLOOD.RFF,
     * DUKE3D.GRP...), and returns the Intent that opens the game screen.
     *
     * [gameFolders] are the folders of *all* your Build games, because an add-on such as
     * Duke It Out in D.C. also needs Duke Nukem 3D's own files, which may sit in another folder.
     */
    fun prepare(
        context: Context,
        root: File,
        gameFile: File,
        gameFolders: Collection<File>,
        title: String,
        subtitle: String,
    ): Intent {
        val engineDir = installEngineFiles(context)
        val configDir = File(root, "configs/raze").apply { mkdirs() }
        val config = File(configDir, "raze.ini")

        var text = if (config.exists()) config.readText() else ""
        text = Ini.merge(text, "GlobalSettings", GLOBAL_SETTINGS)
        // Where Raze looks for things. Each is a list of Path= lines, so we write the whole
        // section every time (the folders can change between launches).
        //  GameSearch      the game folders. Raze reads every file in them and works out which
        //                  games they hold.
        //  FileSearch      Raze's own raze.pk3.
        //  SoundfontSearch the General MIDI soundfont, for music.
        val folders = (gameFolders + listOfNotNull(gameFile.parentFile)).map { it.absolutePath }.distinct()
        text = Ini.replaceSection(text, "GameSearch.Directories", folders.map { "Path=$it" })
        text = Ini.replaceSection(text, "FileSearch.Directories", listOf("Path=${engineDir.absolutePath}"))
        text = Ini.replaceSection(
            text, "SoundfontSearch.Directories", listOf("Path=${File(engineDir, "soundfonts").absolutePath}"),
        )
        config.writeText(text)

        val saveDir = File(root, "saves/raze/${gameFile.parentFile?.name ?: "game"}").apply { mkdirs() }
        val args = CommandLine.raze(
            gameFile = gameFile.absolutePath,
            config = config.absolutePath,
            saveDir = saveDir.absolutePath,
            exec = controlsFile(configDir).absolutePath,
        )
        return EngineActivity.intent(context, Engine.RAZE, args, environment(configDir), title, subtitle)
    }

    /**
     * Raze, like UZDoom, expects a Linux PC's environment variables. It doesn't use APPDIR
     * (we tell it where raze.pk3 is in its settings instead), but it does build paths from
     * HOME and the XDG folders, so we point them at a folder of ours.
     */
    private fun environment(configDir: File): Map<String, String> {
        val home = File(configDir, "home").apply { mkdirs() }
        return mapOf(
            "HOME" to home.absolutePath,
            "XDG_CONFIG_HOME" to File(home, ".config").apply { mkdirs() }.absolutePath,
            "XDG_DATA_HOME" to File(home, ".local/share").apply { mkdirs() }.absolutePath,
            "XDG_CACHE_HOME" to File(home, ".cache").apply { mkdirs() }.absolutePath,
            // SDL normally turns each touch into a mouse click too, so a tap on the screen was
            // Raze's left mouse button: fire. SDL reads its settings ("hints") from environment
            // variables as well, and this one switches the pretend mouse off. (Our on-screen
            // controls are unaffected: they don't go through SDL's touch code.)
            "SDL_TOUCH_MOUSE_EVENTS" to "0",
            // SDL also offers the device's tilt sensor as a pretend joystick. Raze took it for a
            // controller and read the tilt of a handheld as "walk backwards".
            "SDL_ACCELEROMETER_AS_JOYSTICK" to "0",
        )
    }

    /**
     * Copies the APK's assets/raze/ folder (raze.pk3 and raze.sf2, about 9 MB) into the app's
     * private storage, where C code can open the files. Only after the app was installed or
     * updated, like [UzDoom].
     */
    private fun installEngineFiles(context: Context): File {
        val target = File(context.filesDir, "raze")
        val stamp = File(target, ".installed")
        val appUpdatedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (stamp.exists() && stamp.lastModified() >= appUpdatedAt) return target

        target.deleteRecursively()
        UzDoom.copyAssetFolder(context, "raze", target)
        // Written last: if the copy is cut short there's no stamp, so it's redone next time.
        stamp.writeText("")
        return target
    }

    /**
     * Settings we put back on every launch, because Raze doesn't work on Android without
     * them. The same as UZDoom's (Raze shares that code).
     */
    private val GLOBAL_SETTINGS = linkedMapOf(
        "gl_es" to "true",              // OpenGL ES, the only OpenGL Android has
        "vid_preferbackend" to "2",     // 2 = the OpenGL ES renderer
        "vid_fullscreen" to "true",
        "queryiwad" to "false",         // never show Raze's own game picker: BoomDroid already chose
        "use_mouse" to "false",         // Android reports touches as a mouse; ignore them in game
        "use_joystick" to "true",
    )

    /**
     * The controller layout, as Raze console commands (milestone R1: a first layout, the same
     * buttons as the Doom engines; R4 replaces it with the full Build layout).
     * Raze's names differ a little from UZDoom's: "+Fire" not "+attack", "+Open" not "+use",
     * "+Run" not "+speed".
     */
    val CONTROLS = listOf(
        "bind pad_a +Fire",
        "bind rtrigger +Fire",
        "bind ltrigger +Run",
        "bind pad_b +Open",
        "bind pad_x +Jump",
        "bind pad_y togglemap",
        "bind lshoulder weapprev",
        "bind rshoulder weapnext",
        "bind pad_start menu_main",
        "bind pad_back togglemap",
    )

    /**
     * The file of [CONTROLS] commands to run with -exec, on *every* launch.
     *
     * Why every launch, when UZDoom only does it once? Raze saves its settings, bindings
     * included, only when it shuts down properly, and an Android app is often just stopped
     * (Home button, swiping it away). Applied once, our layout was lost after the first time and
     * Raze's own controller defaults came back, with a fire button that doesn't work.
     */
    private fun controlsFile(configDir: File): File =
        File(configDir, "boomdroid-controls.cfg").apply {
            writeText(CONTROLS.joinToString("\n", postfix = "\n"))
        }

    // --- Milestone R1 only -----------------------------------------------------------------

    /** The Intent action of the temporary test door, see [debugIntent]. */
    const val DEBUG_ACTION = "io.github.itsretropup.boomdroid.action.DEBUG_RAZE"
    const val DEBUG_EXTRA_GAME = "game"

    /**
     * A test door for milestone R1, before Build games can be chosen in the app: starting
     *   adb shell am start -n io.github.itsretropup.boomdroid/.MainActivity \
     *       -a io.github.itsretropup.boomdroid.action.DEBUG_RAZE --es game /path/to/DUKE3D.GRP
     * plays that game. MainActivity only honours it in debug builds, and it goes away once the
     * game list (milestone R2) and profiles (R3) can start Raze for real.
     */
    fun debugIntent(context: Context, gameFile: File, root: File): Intent {
        val folders = gameFile.parentFile?.let { listOf(it) }.orEmpty()
        return prepare(context, root, gameFile, folders, title = gameFile.parentFile?.name.orEmpty(), subtitle = "Raze test launch")
    }
}
