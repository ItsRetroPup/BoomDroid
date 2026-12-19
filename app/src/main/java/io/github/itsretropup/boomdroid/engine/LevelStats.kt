package io.github.itsretropup.boomdroid.engine

/**
 * WHY THIS FILE EXISTS (milestone S1)
 *
 * How you're doing on the level you're playing: monsters killed, items found, secrets found,
 * and how long you've been on it. The Thor's bottom screen shows these as big numbers in a row,
 * and the pause menu shows them too, for devices with one screen.
 *
 * The numbers come from the engine itself. Each engine's library has a small C function
 * (boomdroid_stats.c / .cpp) that copies them out of the engine's own counters into 7 numbers:
 *   kills, total kills, items, total items, secrets, total secrets, seconds.
 * A -1 means that game doesn't count it (Build games and Quake don't count items).
 *
 * This file is plain Kotlin with no Android in it, so the unit tests can check it.
 */
data class LevelStats(
    val kills: Int,
    val totalKills: Int,
    val items: Int,
    val totalItems: Int,
    val secrets: Int,
    val totalSecrets: Int,
    val seconds: Int,
    /** The level's name ("Entryway", "Hollywood Holocaust"), or null if the engine didn't say. */
    val level: String? = null,
) {
    /** One big number with its label: "12/40" over "Kills". */
    data class Cell(val value: String, val label: String)

    /**
     * The cells to show, left to right. A count the game doesn't keep is left out, so Quake
     * shows Kills, Secrets and Time. [itemsLabel] is "Treasure" in Wolfenstein 3D.
     */
    fun cells(itemsLabel: String = "Items"): List<Cell> = listOfNotNull(
        count(kills, totalKills)?.let { Cell(it, "Kills") },
        count(items, totalItems)?.let { Cell(it, itemsLabel) },
        count(secrets, totalSecrets)?.let { Cell(it, "Secrets") },
        Cell(time(seconds), "Time"),
    )

    /**
     * The pause menu's line: "Kills 12/40 · Items 3/9 · Secrets 1/4 · Time 3:07". Each label
     * is joined to its number by a non-breaking space (\u00A0), so if the line has to wrap it
     * breaks between stats, never between "Time" and "3:07".
     */
    fun line(itemsLabel: String = "Items"): String = cells(itemsLabel).joinToString(" · ") { "${it.label}\u00A0${it.value}" }

    /** The same without the time, for the pause menu, which puts the time on its own line. */
    fun countsLine(itemsLabel: String = "Items"): String =
        cells(itemsLabel).filter { it.label != "Time" }.joinToString(" · ") { "${it.label}\u00A0${it.value}" }

    companion object {
        /** The array from the engine (7 numbers, see the top of the file) plus the level's name. */
        fun from(numbers: IntArray, level: String?): LevelStats? {
            if (numbers.size < 7) return null
            return LevelStats(
                numbers[0], numbers[1], numbers[2], numbers[3], numbers[4], numbers[5],
                numbers[6].coerceAtLeast(0), cleanName(level),
            )
        }

        /** "12/40". Null when the game doesn't count this (-1), or the level has none to find. */
        fun count(got: Int, total: Int): String? = if (got < 0 || total <= 0) null else "$got/$total"

        /** 187 seconds is "3:07"; past an hour, "1:02:03". */
        fun time(seconds: Int): String {
            val h = seconds / 3600
            val m = seconds % 3600 / 60
            val s = seconds % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

        /**
         * UZDoom and Raze names can carry colour codes: character 28 then a letter, or a name in
         * square brackets ("\u001c[Gold]"). Those are taken out, and so are blank names.
         */
        fun cleanName(name: String?): String? {
            if (name == null) return null
            val clean = name.replace(Regex("\u001c(\\[[^]]*]|.)"), "").trim()
            return clean.ifEmpty { null }
        }
    }
}
