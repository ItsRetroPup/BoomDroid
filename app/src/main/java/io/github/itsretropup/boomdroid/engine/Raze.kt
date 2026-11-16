package io.github.itsretropup.boomdroid.engine

import android.content.Context
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Storage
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
     * [gameFile] is the game's main file (BLOOD.RFF, DUKE3D.GRP...). [gameFolders] are the
     * folders of *all* your Build games: an add-on like Duke It Out in D.C. also needs its
     * main game, which may sit in another folder.
     */
    fun prepare(
        context: Context,
        storage: Storage,
        gameFile: File,
        game: KnownGame,
        gameFolders: Collection<File>,
        mods: List<ModFile>,
        profileId: Long?,
    ): UzDoom.Launch {
        val engineDir = installEngineFiles(context)
        val configDir = File(storage.configs, "raze").apply { mkdirs() }
        val config = File(configDir, "raze.ini")

        var text = if (config.exists()) config.readText() else ""
        text = Ini.merge(text, "GlobalSettings", GLOBAL_SETTINGS)
        // Where Raze looks for things. Each is a list of Path= lines, so we write the whole
        // section every time (the folders can change between launches).
        //  GameSearch      the game folders. Raze reads every file in them and works out which
        //                  games they hold, like our own scan does.
        //  FileSearch      Raze's own raze.pk3 (and mods given by name only).
        //  SoundfontSearch the General MIDI soundfont, for music.
        val folders = (gameFolders + gameFile.parentFile).filterNotNull()
            .map { it.absolutePath }.distinct()
        text = Ini.replaceSection(text, "GameSearch.Directories", folders.map { "Path=$it" })
        text = Ini.replaceSection(text, "FileSearch.Directories", listOf("Path=${engineDir.absolutePath}"))
        text = Ini.replaceSection(
            text, "SoundfontSearch.Directories", listOf("Path=${File(engineDir, "soundfonts").absolutePath}"),
        )
        config.writeText(text)

        val saveFolder = if (profileId == null) game.name.lowercase() else "profile-$profileId"
        val saveDir = File(storage.saves, "raze/$saveFolder").apply { mkdirs() }

        val args = CommandLine.raze(
            game = game,
            gameFile = gameFile.absolutePath,
            mods = mods,
            config = config.absolutePath,
            saveDir = saveDir.absolutePath,
            exec = controlsFile(configDir, game).absolutePath,
        )
        return UzDoom.Launch(args, environment(configDir))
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
            // controller and read the tilt of the Duo in your hands as "walk backwards".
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
        val appUpdatedAt = context.packageManager
            .getPackageInfo(context.packageName, 0).lastUpdateTime
        if (stamp.exists() && stamp.lastModified() >= appUpdatedAt) return target

        target.deleteRecursively()
        UzDoom.copyAssetFolder(context, "raze", target)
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
     * The controller layout, as Raze console commands, matching the Doom engines':
     *   A and RT fire, LT runs, B uses (opens doors, presses switches), Y automap,
     *   LB/RB weapons, Start menu, X jumps.
     * Raze's own controller defaults handle the rest: the left stick moves, the right stick
     * turns and looks, the D-pad picks and uses inventory items (Duke's medkit and jetpack,
     * Blood's and Shadow Warrior's items), and clicking the left stick crouches.
     *
     * Raze's names differ a little from UZDoom's: "+Fire" not "+attack", "+Open" not "+use",
     * "+Run" not "+speed".
     */
    private val CONTROLS = listOf(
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
     * Blood's changes to [CONTROLS], as Alex asked: Blood's weapons have a second ("alt")
     * attack, so RB fires that, and LT jumps. With RB taken, LB steps to the next weapon, and
     * X (which jumped) runs instead. Later binds win, so these go after [CONTROLS].
     */
    private val BLOOD_CONTROLS = listOf(
        "bind ltrigger +Jump",
        "bind rshoulder +Alt_Fire",
        "bind lshoulder weapnext",
        "bind pad_x +Run",
    )

    /** The full layout for [game]: the shared one, plus Blood's changes for Blood. */
    fun controlsFor(game: KnownGame): List<String> = when (game) {
        KnownGame.BLOOD, KnownGame.BLOOD_CRYPTIC -> CONTROLS + BLOOD_CONTROLS
        else -> CONTROLS
    }

    /**
     * The file of [controlsFor] commands to run with -exec, on *every* launch.
     *
     * Why every launch, when UZDoom only does it once per game? Raze saves its settings,
     * bindings included, only when it shuts down properly, and an Android app is often just
     * stopped (Home button, swiping it away). Applied once, our layout was then lost after the
     * first time, and Raze's own controller defaults came back, whose
     * fire button doesn't even work ("+attack" is a UZDoom name, not a Raze one). That's
     * why fire stopped working in Duke. The cost: a change made in Raze's controls menu
     * lasts until the game is closed.
     */
    private fun controlsFile(configDir: File, game: KnownGame): File =
        File(configDir, "boomdroid-controls.cfg").apply {
            writeText(controlsFor(game).joinToString("\n", postfix = "\n"))
        }
}
