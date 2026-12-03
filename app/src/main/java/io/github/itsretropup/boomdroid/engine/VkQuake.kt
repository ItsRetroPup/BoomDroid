package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import io.github.itsretropup.boomdroid.library.KnownGame
import java.io.File

/**
 * Everything the launcher must do before vkQuake can start (the Quake twin of [EcWolf]):
 * build the command line and the environment variables. vkQuake's own files (its menus and
 * fonts, vkquake.pak) are built into libvkquake.so, so unlike ECWolf there's nothing to copy.
 */
object VkQuake {

    /**
     * Gets everything ready to play Quake from [quakeFolder] (the folder holding id1/, and maybe
     * hipnotic/, rogue/ ...), and returns the Intent that opens the game screen.
     */
    fun prepare(
        context: Context,
        quakeFolder: File,
        saveDir: File,
        title: String,
        subtitle: String,
        extraArgs: List<String> = emptyList(),
        game: KnownGame? = null,
    ): Intent {
        saveDir.mkdirs()
        val (screenW, screenH) = fullScreenSize(context)
        val args = arguments(
            baseDir = quakeFolder.absolutePath,
            userDir = saveDir.absolutePath,
            // The real screen size, so Quake draws sharp at the screen's own resolution.
            width = maxOf(screenW, screenH),
            height = minOf(screenW, screenH),
            extra = extraArgs,
        )
        return EngineActivity.intent(context, Engine.VKQUAKE, args, environment(saveDir), title, subtitle, game)
    }

    /**
     * The whole screen in pixels, system bars included (1920 x 1080 on the Thor's top screen).
     * displayMetrics leaves out the navigation bar (1920 x 1025 there), but the game screen hides
     * the bars and fills everything. vkQuake only starts drawing when its size matches the
     * screen's exactly, so with 1025 it never drew and crashed on its first water texture.
     */
    @Suppress("DEPRECATION")
    private fun fullScreenSize(context: Context): Pair<Int, Int> {
        val windows = context.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windows.maximumWindowMetrics.bounds
            return bounds.width() to bounds.height()
        }
        val real = DisplayMetrics()
        windows.defaultDisplay.getRealMetrics(real)
        return real.widthPixels to real.heightPixels
    }

    /**
     * vkQuake's command line. The first word is the program's name, as on a PC.
     *
     *  -basedir   the Quake folder: the one with id1/ (Quake's own files) inside
     *  -userdir   this profile's own folder for saves, settings and screenshots. Quake would
     *             otherwise write them into the game folder, shared by every profile.
     *  -fullscreen -width W -height H   fill the screen at its real resolution
     */
    fun arguments(
        baseDir: String,
        userDir: String,
        width: Int,
        height: Int,
        extra: List<String> = emptyList(),
    ): List<String> = listOf(
        "vkquake",
        "-basedir", baseDir,
        "-userdir", userDir,
        "-fullscreen",
        "-width", width.toString(),
        "-height", height.toString(),
    ) + extra

    /** The same Linux-PC environment the other engines get, pointed at the profile's folder. */
    private fun environment(saveDir: File): Map<String, String> = mapOf(
        "HOME" to saveDir.absolutePath,
        // Same two fixes as Raze and ECWolf: a tap on the screen isn't a mouse click, and the
        // tilt sensor isn't a joystick.
        "SDL_TOUCH_MOUSE_EVENTS" to "0",
        "SDL_ACCELEROMETER_AS_JOYSTICK" to "0",
    )

    // --- Milestone Q1's test door ------------------------------------------------------------
    // Until Q2 adds Quake to the game list, a debug build can start it over adb:
    //   adb shell am start -n io.github.itsretropup.boomdroid/.MainActivity \
    //       -a io.github.itsretropup.boomdroid.action.DEBUG_VKQUAKE --es folder /sdcard/.../Quake
    // Debug builds only (MainActivity checks). Removed in Q2.

    const val DEBUG_ACTION = "io.github.itsretropup.boomdroid.action.DEBUG_VKQUAKE"
    const val DEBUG_EXTRA_FOLDER = "folder"

    /** Whether [folder] holds Quake: an id1 folder with pak0.pak in it (any capitals). */
    fun isQuakeFolder(folder: File): Boolean {
        val id1 = folder.listFiles().orEmpty().firstOrNull { it.isDirectory && it.name.equals("id1", ignoreCase = true) }
        return id1?.list().orEmpty().any { it.equals("pak0.pak", ignoreCase = true) }
    }

    /** The Intent for the test door: Quake in [folder], saves in [root]/saves/vkquake/debug. */
    fun debugIntent(context: Context, folder: File, root: File): Intent? {
        if (!isQuakeFolder(folder)) return null
        return prepare(context, folder, File(root, "saves/vkquake/debug"), title = "Quake test", subtitle = "vkQuake")
    }
}
