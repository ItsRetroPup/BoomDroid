package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import io.github.itsretropup.boomdroid.library.KnownGame
import java.io.File

/**
 * Everything the launcher must do before ECWolf can start (the ECWolf twin of [Raze]):
 *  1. copy ECWolf's own data file (ecwolf.pk3) out of the APK,
 *  2. write our settings into ECWolf's settings file: where the game is, no game picker,
 *  3. build the command line and the environment variables.
 *
 * Call its functions from a background thread: they touch files.
 */
object EcWolf {

    /**
     * Gets everything ready to play the game in [gameFolder] (the folder holding the .WL6 files
     * or similar), and returns the Intent that opens the game screen.
     */
    fun prepare(
        context: Context,
        root: File,
        gameFolder: File,
        dataExtension: String,
        saveDir: File,
        title: String,
        subtitle: String,
        /** The profile's mods (PK3, ZIP, WAD), in load order. */
        mods: List<File> = emptyList(),
        extraArgs: List<String> = emptyList(),
        game: KnownGame? = null,
        /** The profile's buttons (its Buttons step), written into ECWolf's settings each time. */
        layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.defaults(Engine.ECWOLF),
        alwaysRun: Boolean = true,
        /** 1 to 4 starts a new game on that skill straight away; 0 shows the title screen. */
        skill: Int = 0,
        /** The profile's Screen option: false = classic status bar, true = full screen. */
        fullScreen: Boolean = false,
    ): Intent {
        val engineDir = installEngineFiles(context)
        val configDir = File(root, "configs/ecwolf").apply { mkdirs() }
        val config = File(configDir, "ecwolf.cfg")
        config.writeText(settings(if (config.exists()) config.readText() else "", gameFolder, layout, alwaysRun, fullScreen))

        saveDir.mkdirs()
        val screen = context.resources.displayMetrics
        val args = arguments(
            config = config.absolutePath,
            dataExtension = dataExtension,
            saveDir = saveDir.absolutePath,
            // The real screen size, so ECWolf draws sharp at the screen's own resolution.
            // (On the Thor's top screen, 1920 x 1080.)
            width = maxOf(screen.widthPixels, screen.heightPixels),
            height = minOf(screen.widthPixels, screen.heightPixels),
            mods = mods.map { it.absolutePath },
            skill = skill,
            extra = extraArgs,
        )
        return EngineActivity.intent(context, Engine.ECWOLF, args, environment(engineDir, configDir), title, subtitle, game, gameFolder)
    }

    /**
     * ECWolf's command line. The first word is the program's name, as on a PC (C's main()
     * expects it, and ECWolf skips it).
     *
     *  --config   our settings file, in configs/ecwolf/
     *  --data     which game, by file ending ("wl6": see WolfGames)
     *  --savedir  this profile's own saves folder
     *  --fullscreen --res W H   fill the screen at its real resolution
     *  --file     one per mod, in load order (later ones win, as in Doom)
     *  --skill N --tedlevel MAP01   with a [skill] (1 to 4): skip the title screen and start
     *             the first level on that skill. ECWolf calls every game's levels MAP01, MAP02...
     */
    fun arguments(
        config: String,
        dataExtension: String,
        saveDir: String,
        width: Int,
        height: Int,
        mods: List<String> = emptyList(),
        skill: Int = 0,
        extra: List<String> = emptyList(),
    ): List<String> = listOf(
        "ecwolf",
        "--config", config,
        "--data", dataExtension,
        "--savedir", saveDir,
        "--fullscreen",
        "--res", width.toString(), height.toString(),
    ) + mods.flatMap { listOf("--file", it) } +
        (if (skill in 1..4) listOf("--skill", skill.toString(), "--tedlevel", "MAP01") else emptyList()) +
        extra

    /**
     * Our settings, written into ECWolf's settings file [text] (its own format: one
     * `Name = value;` per line, text in quotes). Everything else in it, such as the player's
     * own choices from ECWolf's menus, stays as it was.
     *
     *  BaseDataPaths   the folders ECWolf looks in for games: only this game's folder
     *  ShowIWadPicker  0: never ask which game to play (BoomDroid already said, with --data)
     *  AlwaysRun       the profile's "Always run" option
     *  ViewSize        the profile's Screen option: 20 = the view fills the width above the
     *                  classic status bar (Alex's default), 21 = full screen with a small HUD.
     *                  (ECWolf's own default, 19, leaves a border round the view.)
     *  Joystick_...    the profile's buttons (see [buttonSettings])
     */
    fun settings(
        text: String,
        gameFolder: File,
        layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.defaults(Engine.ECWOLF),
        alwaysRun: Boolean = true,
        fullScreen: Boolean = false,
    ): String = setValues(
        text,
        linkedMapOf(
            "BaseDataPaths" to quoted(gameFolder.absolutePath),
            "ShowIWadPicker" to "0",
            "AlwaysRun" to if (alwaysRun) "1" else "0",
            "ViewSize" to if (fullScreen) "21" else "20",
        ) + buttonSettings(layout),
    )

    /**
     * The profile's buttons, as ECWolf's settings. ECWolf gives each controller input a number:
     * the buttons count up from 0 in SDL's order (A is 0, B is 1... LB is 9, RB 10), and a
     * stick or trigger pushed one way is 32 + 2 x its axis number (+1 for the other way).
     * The triggers are axes 4 and 5, so pulling LT is 41 and pulling RT is 43. That's why the
     * triggers did nothing before: ECWolf's own layout only uses buttons.
     *
     * -1 means "no button". Strafe (hold) is switched off too: ECWolf puts it on Y, which is the
     * automap here, and the left stick already strafes.
     */
    fun buttonSettings(layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?>): Map<String, String> {
        fun code(action: ButtonMap.PadAction) = (layout[action]?.let { PAD_CODES[it] } ?: -1).toString()
        return linkedMapOf(
            "Joystick_Attack" to code(ButtonMap.PadAction.FIRE),
            "Joystick_Use" to code(ButtonMap.PadAction.USE),
            "Joystick_Run" to code(ButtonMap.PadAction.RUN),
            "Joystick_Automap" to code(ButtonMap.PadAction.AUTOMAP),
            "Joystick_Prev_Weapon" to code(ButtonMap.PadAction.PREV_WEAPON),
            "Joystick_Next_Weapon" to code(ButtonMap.PadAction.NEXT_WEAPON),
            "Joystick_Strafe" to "-1",
            // Tab opens the automap, as in the Doom engines (the dashboard's Map button sends Tab).
            // ECWolf numbers keys the way SDL 1 did, where Tab is 9. Its own use of Tab, showing
            // the status bar, moves off it.
            "Keyboard_Automap" to "9",
            "Keyboard_Show_Status" to "-1",
        )
    }

    /** ECWolf's number for each pad button (see [buttonSettings]). */
    private val PAD_CODES = mapOf(
        ButtonMap.PadButton.A to 0, ButtonMap.PadButton.B to 1, ButtonMap.PadButton.X to 2, ButtonMap.PadButton.Y to 3,
        ButtonMap.PadButton.L_CLICK to 7, ButtonMap.PadButton.R_CLICK to 8,
        ButtonMap.PadButton.LB to 9, ButtonMap.PadButton.RB to 10,
        ButtonMap.PadButton.DPAD_UP to 11, ButtonMap.PadButton.DPAD_DOWN to 12,
        ButtonMap.PadButton.DPAD_LEFT to 13, ButtonMap.PadButton.DPAD_RIGHT to 14,
        ButtonMap.PadButton.LT to 32 + 4 * 2 + 1, ButtonMap.PadButton.RT to 32 + 5 * 2 + 1,
    )

    /** Sets each `Name = value;` line in [text], replacing an existing one or adding it at the end. */
    internal fun setValues(text: String, values: Map<String, String>): String {
        val lines = text.lines().filter { it.isNotBlank() }.toMutableList()
        for ((name, value) in values) {
            val line = "$name = $value;"
            // Names are compared ignoring capitals, like ECWolf does.
            val at = lines.indexOfFirst { it.substringBefore('=').trim().equals(name, ignoreCase = true) }
            if (at >= 0) lines[at] = line else lines += line
        }
        return lines.joinToString("\n", postfix = "\n")
    }

    /** A text value in ECWolf's format: in quotes, with any \ or " inside escaped. */
    private fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    /**
     * ECWolf, like the other engines, expects a Linux PC's environment variables: it keeps its
     * own files under HOME and the XDG folders, so we point them at a folder of ours.
     * BOOMDROID_ECWOLF_DIR is read by our own SDL_main (boomdroid_ecwolf.cpp): the folder with
     * ecwolf.pk3, which ECWolf looks for in the folder it starts in.
     */
    private fun environment(engineDir: File, configDir: File): Map<String, String> {
        val home = File(configDir, "home").apply { mkdirs() }
        return mapOf(
            "BOOMDROID_ECWOLF_DIR" to engineDir.absolutePath,
            "HOME" to home.absolutePath,
            "XDG_CONFIG_HOME" to File(home, ".config").apply { mkdirs() }.absolutePath,
            "XDG_DATA_HOME" to File(home, ".local/share").apply { mkdirs() }.absolutePath,
            // Same two fixes as Raze: a tap on the screen isn't a mouse click (which would fire),
            // and the tilt sensor isn't a joystick.
            "SDL_TOUCH_MOUSE_EVENTS" to "0",
            "SDL_ACCELEROMETER_AS_JOYSTICK" to "0",
        )
    }

    /**
     * Copies the APK's assets/ecwolf/ folder (ecwolf.pk3, about 180 KB) into the app's private
     * storage, where C code can open it. Only after the app was installed or updated, like [Raze].
     */
    private fun installEngineFiles(context: Context): File {
        val target = File(context.filesDir, "ecwolf")
        val stamp = File(target, ".installed")
        val appUpdatedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (stamp.exists() && stamp.lastModified() >= appUpdatedAt) return target

        target.deleteRecursively()
        UzDoom.copyAssetFolder(context, "ecwolf", target)
        stamp.writeText("")
        return target
    }
}
