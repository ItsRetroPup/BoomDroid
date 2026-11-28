package io.github.itsretropup.boomdroid.engine

/**
 * Chocolate Doom's settings files are one "name value" pair per line:
 *
 *   screenblocks 10
 *   use_joystick 1
 *
 * [merge] sets the names we care about and keeps every other line as it was. Plain Kotlin
 * (no files, just text), so ConfigFileTest can check it on your computer.
 */
object ConfigFile {
    fun merge(text: String, settings: Map<String, String>): String {
        // The name is everything before the first space.
        val kept = text.lines().filter { it.isNotBlank() && it.substringBefore(' ') !in settings }
        val ours = settings.map { (name, value) -> "$name $value" }
        return (kept + ours).joinToString("\n", postfix = "\n")
    }
}
