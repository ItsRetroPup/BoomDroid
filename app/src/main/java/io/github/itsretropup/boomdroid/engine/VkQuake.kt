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
        /** An add-on's folder ("hipnotic" for Scourge of Armagon), or null for Quake itself. */
        addon: String? = null,
        extraArgs: List<String> = emptyList(),
        game: KnownGame? = null,
        mod: String? = null,
        startMap: String? = null,
        layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = ButtonMap.defaults(Engine.VKQUAKE, true),
        alwaysRun: Boolean = true,
        smooth: Boolean = false,
        /** 0 = leave it to the game; 1 to 4 = Easy, Normal, Hard, Nightmare. */
        skill: Int = 0,
    ): Intent {
        saveDir.mkdirs()
        // Quake looks for .cfg files in the folder of the game being played, inside -userdir.
        val gameDir = File(saveDir, mod ?: addon ?: "id1").apply { mkdirs() }
        // The shareware ignores every "+" on the command line (vkQuake only reads them for the
        // registered game), so the settings, skill and start map go in boomdroid.cfg, and
        // Quake's own autoexec.cfg runs it. That works for both.
        File(gameDir, CONFIG).writeText(
            settings(layout, alwaysRun, smooth) +
                (if (skill in 1..4) "skill ${skill - 1}\n" else "") +
                (if (startMap != null) "map $startMap\n" else ""),
        )
        File(gameDir, "autoexec.cfg").let { it.writeText(withOurExec(if (it.isFile) it.readText() else "")) }
        val (screenW, screenH) = fullScreenSize(context)
        val args = arguments(
            baseDir = quakeFolder.absolutePath,
            userDir = saveDir.absolutePath,
            // The real screen size, so Quake draws sharp at the screen's own resolution.
            width = maxOf(screenW, screenH),
            height = minOf(screenW, screenH),
            addon = addon,
            extra = extraArgs,
            mod = mod,
        )
        return EngineActivity.intent(
            context, Engine.VKQUAKE, args,
            // Shared by every Quake profile: it only holds GPU recipes, not anything of the game's.
            environment(saveDir) + ("BOOMDROID_PIPELINE_CACHE" to File(context.cacheDir, "vkquake-pipelines.bin").absolutePath),
            title, subtitle, game,
        )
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
     *  -game      an add-on's folder, played on top of id1/ (Scourge of Armagon is "hipnotic"),
     *             or the profile's mod folder. Only one -game works, so a mod on top of a mission
     *             pack uses the pack's own switch instead (-hipnotic or -rogue).
     *  +map       the level to start on, skipping the title screen and demos
     */
    fun arguments(
        baseDir: String,
        userDir: String,
        width: Int,
        height: Int,
        addon: String? = null,
        extra: List<String> = emptyList(),
        mod: String? = null,
        startMap: String? = null,
    ): List<String> = listOf(
        "vkquake",
        "-basedir", baseDir,
        "-userdir", userDir,
        "-fullscreen",
        "-width", width.toString(),
        "-height", height.toString(),
    ) + gameSwitches(addon, mod) + (if (startMap != null) listOf("+map", startMap) else emptyList()) + extra

    /** Which -game (and mission pack switch) to pass, as described above [arguments]. */
    private fun gameSwitches(addon: String?, mod: String?): List<String> = when {
        mod == null -> if (addon != null) listOf("-game", addon) else emptyList()
        addon == null -> listOf("-game", mod)
        addon.lowercase() in setOf("hipnotic", "rogue") -> listOf("-" + addon.lowercase(), "-game", mod)
        // dopa and mg1 have no switch of their own: the mod wins.
        else -> listOf("-game", mod)
    }

    /**
     * [text] (an autoexec.cfg, maybe your own) with "exec boomdroid.cfg" as its first line.
     * Anything you wrote there is kept, and runs after BoomDroid's settings.
     */
    fun withOurExec(text: String): String {
        val line = "exec $CONFIG"
        return if (text.lines().any { it.trim() == line }) text else "$line\n$text"
    }

    /** BoomDroid's own settings file, run after Quake's config.cfg so the profile's choices win. */
    const val CONFIG = "boomdroid.cfg"

    /**
     * The profile's buttons and options as Quake console commands.
     *
     * Every mappable button is unbound first, so vkQuake's own pad layout can't leave a second
     * action on a button. Then each action gets its button. Quake's names for pad buttons are
     * in [PAD_NAMES]; "+attack" means "while held", "impulse 10" is a one-off command.
     */
    fun settings(layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?>, alwaysRun: Boolean, smooth: Boolean): String = buildString {
        appendLine("// Written by BoomDroid at every start from this profile. Change buttons in the profile instead.")
        for (name in PAD_NAMES.values) appendLine("unbind $name")
        for ((action, button) in layout) {
            val command = COMMANDS[action] ?: continue
            val name = button?.let { PAD_NAMES[it] } ?: continue
            appendLine("bind $name \"$command\"")
        }
        appendLine("cl_alwaysrun ${if (alwaysRun) 1 else 0}")
        // vkQuake: 1 = classic (sharp pixels), 0 = smooth (filtered).
        appendLine("vid_filter ${if (smooth) 0 else 1}")
    }

    /** What each action does in Quake's console language. */
    private val COMMANDS = mapOf(
        ButtonMap.PadAction.FIRE to "+attack",
        ButtonMap.PadAction.JUMP to "+jump",
        ButtonMap.PadAction.SWIM_DOWN to "+movedown",
        ButtonMap.PadAction.RUN to "+speed",
        ButtonMap.PadAction.SCORES to "+showscores",
        ButtonMap.PadAction.PREV_WEAPON to "impulse 12",
        ButtonMap.PadAction.NEXT_WEAPON to "impulse 10",
    )

    /** vkQuake's names for the pad buttons (from its keys.c). */
    private val PAD_NAMES = mapOf(
        ButtonMap.PadButton.A to "ABUTTON", ButtonMap.PadButton.B to "BBUTTON",
        ButtonMap.PadButton.X to "XBUTTON", ButtonMap.PadButton.Y to "YBUTTON",
        ButtonMap.PadButton.LB to "LSHOULDER", ButtonMap.PadButton.RB to "RSHOULDER",
        ButtonMap.PadButton.LT to "LTRIGGER", ButtonMap.PadButton.RT to "RTRIGGER",
        ButtonMap.PadButton.L_CLICK to "LTHUMB", ButtonMap.PadButton.R_CLICK to "RTHUMB",
        ButtonMap.PadButton.DPAD_UP to "DPAD_UP", ButtonMap.PadButton.DPAD_DOWN to "DPAD_DOWN",
        ButtonMap.PadButton.DPAD_LEFT to "DPAD_LEFT", ButtonMap.PadButton.DPAD_RIGHT to "DPAD_RIGHT",
    )

    /** The same Linux-PC environment the other engines get, pointed at the profile's folder. */
    private fun environment(saveDir: File): Map<String, String> = mapOf(
        "HOME" to saveDir.absolutePath,
        // Same two fixes as Raze and ECWolf: a tap on the screen isn't a mouse click, and the
        // tilt sensor isn't a joystick.
        "SDL_TOUCH_MOUSE_EVENTS" to "0",
        "SDL_ACCELEROMETER_AS_JOYSTICK" to "0",
    )
}
