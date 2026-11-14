package io.github.itsretropup.boomdroid.settings

import android.content.Context
import io.github.itsretropup.boomdroid.settings.UiSettings.Companion.enumOrDefault

/**
 * Saves [UiSettings] in SharedPreferences, the same small settings file as the data folder
 * (see DataFolder). Each setting is one key. Enums are saved by name ("CARDS"), because a
 * name stays the same even if we reorder the list later, and a position wouldn't.
 */
object SettingsStore {
    private const val PREFS = "settings"
    private const val ACCENT = "accent"
    private const val VIEW = "library_view"
    private const val SOUNDS = "menu_sounds"
    private const val PINS = "pinned_profiles"

    fun load(context: Context): UiSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = UiSettings()
        return UiSettings(
            accent = enumOrDefault(p.getString(ACCENT, null), defaults.accent),
            view = enumOrDefault(p.getString(VIEW, null), defaults.view),
            sounds = p.getBoolean(SOUNDS, defaults.sounds),
            pins = UiSettings.pinsFromText(p.getString(PINS, null)),
        )
    }

    fun save(context: Context, settings: UiSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ACCENT, settings.accent.name)
            .putString(VIEW, settings.view.name)
            .putBoolean(SOUNDS, settings.sounds)
            .putString(PINS, UiSettings.pinsToText(settings.pins))
            .apply()
    }
}
