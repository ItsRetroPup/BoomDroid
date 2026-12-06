package io.github.itsretropup.boomdroid.library

import android.content.Context

/**
 * The "Show Freedoom" switch in Settings. Freedoom comes with BoomDroid, so a player who owns
 * the real games may not want it in the way. Turning it off only HIDES it: Freedoom's files, and
 * any profiles and saves for it, stay where they are, so turning it back on brings them back.
 *
 * Stored in the same SharedPreferences file as the other small settings ("boomdroid").
 */
object FreedoomSetting {
    private const val KEY = "show_freedoom"

    fun shown(context: Context): Boolean =
        context.getSharedPreferences("boomdroid", Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun setShown(context: Context, shown: Boolean) {
        context.getSharedPreferences("boomdroid", Context.MODE_PRIVATE).edit().putBoolean(KEY, shown).apply()
    }

    /**
     * LibreQuake has its own switch, so someone who hid Freedoom before LibreQuake arrived
     * still sees it once (Q5: the Thor's switch was already Off and LibreQuake never showed).
     */
    private const val LIBREQUAKE_KEY = "show_librequake"

    fun libreQuakeShown(context: Context): Boolean =
        context.getSharedPreferences("boomdroid", Context.MODE_PRIVATE).getBoolean(LIBREQUAKE_KEY, true)

    fun setLibreQuakeShown(context: Context, shown: Boolean) {
        context.getSharedPreferences("boomdroid", Context.MODE_PRIVATE).edit().putBoolean(LIBREQUAKE_KEY, shown).apply()
    }

    /** Whether [game] should show, given the two switches. Non-bundled games always show. */
    fun visible(game: KnownGame, freedoom: Boolean, libreQuake: Boolean): Boolean = when {
        !game.bundled -> true
        game == KnownGame.LIBREQUAKE -> libreQuake
        else -> freedoom
    }
}
