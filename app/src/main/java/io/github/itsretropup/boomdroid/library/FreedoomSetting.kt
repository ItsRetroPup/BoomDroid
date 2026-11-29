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
}
