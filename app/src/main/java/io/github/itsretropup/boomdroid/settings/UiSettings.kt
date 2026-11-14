package io.github.itsretropup.boomdroid.settings

/*
 * The player's look-and-feel choices: accent colour, how the game list looks, menu sounds,
 * and which profiles are pinned to the home page.
 *
 * Plain Kotlin with no Android code, so UiSettingsTest can check it on a PC. SettingsStore
 * saves it on the device.
 */

/** How the home page lays out your games. */
enum class LibraryView(val label: String, val description: String) {
    LIST("List", "One game per row, with details"),
    CARDS("Cards", "Big tiles side by side, like a console"),
    GRID("Grid", "Smaller tiles in rows, to see everything at once"),
}

/**
 * The accent colour: the highlight around the selected item, headings and badges.
 * [GAME] gives each game its own colour (Doom red, Heretic green...); the others use one
 * colour everywhere. [argb] is the colour as a number: 0xAARRGGBB, where AA is how opaque
 * it is (FF = solid), then red, green and blue from 00 to FF.
 */
enum class AccentChoice(val label: String, val argb: Long?) {
    GAME("Game colours", null),
    ORANGE("Orange", 0xFFFF6A1A),
    RED("Red", 0xFFE5342B),
    YELLOW("Yellow", 0xFFFFC22E),
    GREEN("Green", 0xFF6CCB3E),
    TEAL("Teal", 0xFF26C6B0),
    BLUE("Blue", 0xFF3D9BFF),
    PURPLE("Purple", 0xFFA66CFF),
    PINK("Pink", 0xFFFF5FA2),
}

/**
 * Everything in one read-only object. A change makes a new copy (with `copy(...)` or the
 * functions below), the same idea as [io.github.itsretropup.boomdroid.library.db.Profile].
 */
data class UiSettings(
    val accent: AccentChoice = AccentChoice.GAME,
    val view: LibraryView = LibraryView.CARDS,
    val sounds: Boolean = true,
    /** Pinned profiles' ids, in the order they show on the home page (oldest pin first). */
    val pins: List<Long> = emptyList(),
) {
    fun isPinned(profileId: Long): Boolean = profileId in pins

    /** Pins the profile (at the end) or unpins it if it's already pinned. */
    fun togglePin(profileId: Long): UiSettings =
        copy(pins = if (isPinned(profileId)) pins - profileId else pins + profileId)

    companion object {
        /** Pins are saved as text, like "12,5,9". */
        fun pinsToText(pins: List<Long>): String = pins.joinToString(",")

        /** The other way. Anything that isn't a number (a damaged file) is skipped. */
        fun pinsFromText(text: String?): List<Long> =
            text.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.distinct()

        /**
         * An enum value from its saved name, or [default] if the name is unknown (for example,
         * a colour a future version added and an older version doesn't have).
         */
        inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
