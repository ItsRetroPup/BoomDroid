package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import java.io.File

/**
 * WHY THIS FILE EXISTS (milestone T3)
 *
 * The "Second screen" switch: whether BoomDroid uses a dual-screen handheld's bottom display
 * (the AYN Thor's) while a game runs. On by default. You can flip it in two places: Settings in
 * the launcher, and the pause menu during a game.
 *
 * Why a one-line file and not SharedPreferences, like the other small settings? The game runs in its own
 * process (":engine"), separate from the launcher. SharedPreferences keeps a copy of the values
 * in each process's memory, and doesn't reliably tell one process when the other changes them,
 * so the launcher could keep showing the old value after you changed it in a game. A tiny file
 * that both sides read fresh every time can't get out of step.
 *
 * The file is files/settings/second-screen in the app's private storage, holding "on" or "off".
 */
object SecondScreenSetting {

    private fun file(context: Context) = File(context.filesDir, "settings/second-screen")

    /** On unless you turned it off. */
    fun isOn(context: Context): Boolean =
        runCatching { file(context).readText().trim() != "off" }.getOrDefault(true)

    fun setOn(context: Context, on: Boolean) {
        val f = file(context)
        f.parentFile?.mkdirs()
        f.writeText(if (on) "on" else "off")
    }

    private fun styleFile(context: Context) = File(context.filesDir, "settings/second-screen-style")

    /**
     * The bottom screen's look (milestone S2): the game's own skin (its colours and its border
     * picture, read from your game files), unless you switched to BoomDroid's dark style.
     */
    fun gameStyle(context: Context): Boolean =
        runCatching { styleFile(context).readText().trim() != "boomdroid" }.getOrDefault(true)

    fun setGameStyle(context: Context, on: Boolean) {
        val f = styleFile(context)
        f.parentFile?.mkdirs()
        f.writeText(if (on) "game" else "boomdroid")
    }

    /**
     * The second display, if this device has one: any display that isn't the main one (id 0)
     * and isn't "private" (private displays belong to other apps, like a casting session).
     */
    fun secondDisplay(context: Context): Display? =
        context.getSystemService(DisplayManager::class.java).displays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY && it.flags and Display.FLAG_PRIVATE == 0
        }

    /** Whether to offer the switch at all: only on devices with a second screen. */
    fun deviceHasOne(context: Context): Boolean = secondDisplay(context) != null
}
