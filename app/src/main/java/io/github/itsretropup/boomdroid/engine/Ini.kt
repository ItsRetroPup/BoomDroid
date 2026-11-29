package io.github.itsretropup.boomdroid.engine

/**
 * A tiny editor for .ini text, the settings format UZDoom uses:
 *
 *   [GlobalSettings]
 *   gl_es=true
 *   vid_fullscreen=true
 *
 *   [Doom.Bindings]
 *   ...
 *
 * Plain Kotlin with no Android code, so IniTest can check it on a PC.
 */
object Ini {

    /**
     * Returns [text] with every name in [values] set inside [section]. Lines we don't touch
     * (other settings, other sections, comments) stay exactly as they were. Missing settings
     * are added at the end of the section, and a missing section is added at the end.
     */
    fun merge(text: String, section: String, values: Map<String, String>): String {
        val lines = if (text.isEmpty()) mutableListOf() else text.lines().toMutableList()
        // lines() gives a last empty string when the text ends with a line break; drop it.
        if (lines.lastOrNull() == "") lines.removeAt(lines.lastIndex)

        val header = "[$section]"
        var start = lines.indexOfFirst { it.trim().equals(header, ignoreCase = true) }
        if (start == -1) {
            if (lines.isNotEmpty()) lines += ""
            lines += header
            start = lines.lastIndex
        }
        // The section runs until the next [header] line, or the end of the file.
        var end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size

        val missing = LinkedHashMap(values)
        for (i in start + 1 until end) {
            val name = lines[i].substringBefore('=', missingDelimiterValue = "").trim()
            // Names match without regard to upper or lower case: UZDoom writes "Pad_A", an older
            // build of ours wrote "pad_a", and they are the same setting.
            val ours = values.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: continue
            lines[i] = "$ours=${values.getValue(ours)}"
            missing.remove(ours)
        }
        // Add the rest after the section's last setting (before any blank lines that end it).
        while (end > start + 1 && lines[end - 1].isBlank()) end--
        lines.addAll(end, missing.map { (name, value) -> "$name=$value" })
        return lines.joinToString("\n", postfix = "\n")
    }

    /**
     * Returns [text] with [section] holding exactly [lines], replacing whatever was in it.
     * For lists like Raze's search folders, where the same name (Path=) appears once per
     * folder, so [merge]'s "one value per name" doesn't fit. Everything else stays as it was.
     */
    fun replaceSection(text: String, section: String, lines: List<String>): String {
        val all = if (text.isEmpty()) mutableListOf() else text.lines().toMutableList()
        if (all.lastOrNull() == "") all.removeAt(all.lastIndex)

        val header = "[$section]"
        val start = all.indexOfFirst { it.trim().equals(header, ignoreCase = true) }
        if (start == -1) {
            if (all.isNotEmpty()) all += ""
            all += header
            all += lines
        } else {
            val end = (start + 1 until all.size).firstOrNull { all[it].trim().startsWith("[") } ?: all.size
            // Keep the blank line that separates this section from the next one.
            val replacement = if (end < all.size) lines + "" else lines
            for (i in end - 1 downTo start + 1) all.removeAt(i)
            all.addAll(start + 1, replacement)
        }
        return all.joinToString("\n", postfix = "\n")
    }
}
