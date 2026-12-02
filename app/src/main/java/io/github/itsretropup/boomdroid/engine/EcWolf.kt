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
    ): Intent {
        val engineDir = installEngineFiles(context)
        val configDir = File(root, "configs/ecwolf").apply { mkdirs() }
        val config = File(configDir, "ecwolf.cfg")
        config.writeText(settings(if (config.exists()) config.readText() else "", gameFolder))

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
            extra = extraArgs,
        )
        return EngineActivity.intent(context, Engine.ECWOLF, args, environment(engineDir, configDir), title, subtitle, game)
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
     */
    fun arguments(
        config: String,
        dataExtension: String,
        saveDir: String,
        width: Int,
        height: Int,
        mods: List<String> = emptyList(),
        extra: List<String> = emptyList(),
    ): List<String> = listOf(
        "ecwolf",
        "--config", config,
        "--data", dataExtension,
        "--savedir", saveDir,
        "--fullscreen",
        "--res", width.toString(), height.toString(),
    ) + mods.flatMap { listOf("--file", it) } + extra

    /**
     * Our settings, written into ECWolf's settings file [text] (its own format: one
     * `Name = value;` per line, text in quotes). Everything else in it, such as the player's
     * own choices from ECWolf's menus, stays as it was.
     *
     *  BaseDataPaths   the folders ECWolf looks in for games: only this game's folder
     *  ShowIWadPicker  0: never ask which game to play (BoomDroid already said, with --data)
     */
    fun settings(text: String, gameFolder: File): String = setValues(
        text,
        linkedMapOf(
            "BaseDataPaths" to quoted(gameFolder.absolutePath),
            "ShowIWadPicker" to "0",
        ),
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
