package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import io.github.itsretropup.boomdroid.library.KnownGame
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
     * Gets everything ready to play [game], whose main file is [gameFile] (BLOOD.RFF,
     * DUKE3D.GRP...), and returns the Intent that opens the game screen.
     *
     * [gameFolders] are the folders of *all* your Build games, because an add-on such as
     * Duke It Out in D.C. also needs Duke Nukem 3D's own files, which may sit in another folder.
     * [saveDir] is this profile's own saves folder. [extraArgs] are the profile's extra words.
     */
    fun prepare(
        context: Context,
        root: File,
        gameFile: File,
        game: KnownGame,
        gameFolders: Collection<File>,
        saveDir: File,
        extraArgs: List<String>,
        title: String,
        subtitle: String,
        mods: List<File> = emptyList(),
        startMap: File? = null,
        smooth: Boolean = false,
        alwaysRun: Boolean = true,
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
        // The chosen game's own folder goes first: when two folders hold the same file (Steam's
        // Shadow Warrior has WT.GRP in both addons/ and classic/), Raze keeps only the copy it
        // finds first, and -iwad must name that one.
        val folders = (listOfNotNull(gameFile.parentFile) + gameFolders).map { it.absolutePath }.distinct()
        text = Ini.replaceSection(text, "GameSearch.Directories", folders.map { "Path=$it" })
        text = Ini.replaceSection(text, "FileSearch.Directories", listOf("Path=${engineDir.absolutePath}"))
        text = Ini.replaceSection(
            text, "SoundfontSearch.Directories", listOf("Path=${File(engineDir, "soundfonts").absolutePath}"),
        )
        config.writeText(text)

        saveDir.mkdirs()
        val args = CommandLine.raze(
            game = game,
            // Two identical copies (Steam's WT.GRP in addons/ and classic/): Raze keeps one of them and
            // forgets which, so name the file without its folder and let Raze match whichever it kept.
            gameFile = if (hasTwin(gameFile, folders)) gameFile.name else gameFile.absolutePath,
            config = config.absolutePath,
            saveDir = saveDir.absolutePath,
            exec = controlsFile(configDir, game, smooth, alwaysRun).absolutePath,
            content = CommandLine.razeContent(mods.map { it.absolutePath }, startMap?.absolutePath),
            extra = extraArgs,
        )
        return EngineActivity.intent(context, Engine.RAZE, args, environment(configDir), title, subtitle, game)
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
     * The controller layout for every Build game, as Raze console commands. One shared layout,
     * so you learn it once:
     *   A and RT fire, LT is the second attack (Controls.secondAttack), B uses, X jumps,
     *   click the right stick to crouch, Y map, LB/RB weapons, D-pad left/right inventory,
     *   D-pad up uses the item. You always run: no run button.
     * Raze's names differ from UZDoom's: "+Fire" not "+attack", "+Open" not "+use".
     * Sticks, Start (game menu) are left to Raze: the left stick moves, the right turns and looks.
     */
    fun controls(game: KnownGame, smooth: Boolean = false, alwaysRun: Boolean = true): List<String> {
        val second = if (Controls.secondAttack(game) == "Quick kick") "+Quick_Kick" else "+Alt_Fire"
        return listOf(
            // Always run. With cl_runmode on, "autorun" really means run all the time; with it
            // off, the run button would turn the running *off* when held.
            "cl_autorun ${alwaysRun}",
            "cl_runmode true",
            // The picture. Classic: sharp pixels and the original palette and lighting (indexed
            // colour textures). Smooth: filtered textures.
            "gl_texture_filter ${if (smooth) 4 else 0}",
            "hw_useindexedcolortextures ${!smooth}",
            // Console text three times as big: 1x was very small on the Thor (see
            // UzDoom.CONSOLE_TEXT for how con_scale works). Raze forgets settings unless it quits
            // cleanly, so like everything here it's applied on every launch.
            "con_scale 6",
            "bind pad_a +Fire",
            "bind rtrigger +Fire",
            "bind ltrigger $second",
            "bind pad_b +Open",
            "bind pad_x +Jump",
            "bind rthumb +Crouch",
            "bind pad_y togglemap",
            "bind lshoulder weapprev",
            "bind rshoulder weapnext",
            "bind dpadleft invprev",
            "bind dpadright invnext",
            "bind dpadup invuse",
            "bind pad_start menu_main",
            "bind pad_back togglemap",
            // The backtick key opens the console: BoomDroid's Console button presses it.
            "bind ` toggleconsole",
            // With always run off, clicking the left stick runs while held (instead of crouching).
            if (alwaysRun) "bind lthumb +Crouch" else "bind lthumb +Run",
        )
    }

    /**
     * The file of [controls] commands to run with -exec, on *every* launch.
     *
     * Why every launch, when UZDoom only does it once? Raze saves its settings, bindings
     * included, only when it shuts down properly, and an Android app is often just stopped
     * (Home button, swiping it away). Applied once, our layout was lost after the first time and
     * Raze's own controller defaults came back, with a fire button that doesn't work.
     */
    private fun controlsFile(configDir: File, game: KnownGame, smooth: Boolean, alwaysRun: Boolean): File =
        File(configDir, "boomdroid-controls.cfg").apply {
            writeText(controls(game, smooth, alwaysRun).joinToString("\n", postfix = "\n"))
        }

    /** True when another copy of [gameFile] (same name, same size) is somewhere Raze will look. */
    private fun hasTwin(gameFile: File, folders: List<String>): Boolean {
        val size = gameFile.length()
        return folders.any { folder ->
            File(folder).walkTopDown().maxDepth(4).any {
                it.isFile && it.name.equals(gameFile.name, ignoreCase = true) && it.length() == size &&
                    it.absolutePath != gameFile.absolutePath
            }
        }
    }
}
