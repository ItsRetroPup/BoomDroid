package io.github.itsretropup.boomdroid.library

import java.io.File

/**
 * Launching a profile from another app (a "frontend" such as ES-DE, Daijishō or Pegasus).
 *
 * Two ways in, both handled by [resolve]:
 *  - an Intent with the action `io.github.itsretropup.boomdroid.action.PLAY` and a text extra
 *    "profile", or a link like `boomdroid://play/Brutal%20Doom`. The text is a profile's name or id.
 *  - a shortcut file. Frontends that build their game list from files (ES-DE does) can't be
 *    given an Intent for each profile, so BoomDroid keeps one tiny file per profile in the
 *    BoomDroid folder's shortcuts/ folder: "Brutal Doom.boomdroid". The frontend lists these as
 *    games and hands the file back to BoomDroid when you pick one. The file holds the profile's id.
 */
object Shortcuts {

    const val EXTENSION = "boomdroid"
    const val ACTION_PLAY = "io.github.itsretropup.boomdroid.action.PLAY"
    const val EXTRA_PROFILE = "profile"

    fun folder(root: File) = File(root, "shortcuts")

    /**
     * The file name for each profile, by id. A name is made safe to use as a file name (no / or ?),
     * and when two profiles share a name the later ones get " (2)", " (3)"... so every file is its own.
     */
    fun fileNames(profiles: List<Profile>): Map<String, String> {
        val used = mutableSetOf<String>()
        return profiles.associate { profile ->
            val base = profile.name.replace(Regex("""[\\/:*?"<>|\u0000-\u001f]"""), " ").trim().trim('.').ifEmpty { "Profile" }
            var name = base
            var n = 2
            while (!used.add(name.lowercase())) name = "$base (${n++})"
            profile.id to "$name.$EXTENSION"
        }
    }

    /**
     * Makes shortcuts/ match [profiles]: one file each (holding the id), and no files left over
     * from profiles you've deleted or renamed. Only files ending in .boomdroid are touched.
     */
    fun sync(root: File, profiles: List<Profile>) {
        val dir = folder(root).apply { mkdirs() }
        val wanted = fileNames(profiles).entries.associate { (id, name) -> name to id }
        dir.listFiles().orEmpty()
            .filter { it.isFile && it.extension.equals(EXTENSION, ignoreCase = true) && it.name !in wanted }
            .forEach { it.delete() }
        for ((name, id) in wanted) {
            val file = File(dir, name)
            if (!file.exists() || file.readText().trim() != id) file.writeText(id + "\n")
        }
    }

    /** The profile that [request] means: its id, else its name (any capitals), else a shortcut file's name. */
    fun resolve(profiles: List<Profile>, request: String): Profile? {
        val text = request.trim()
        if (text.isEmpty()) return null
        val asName = text.substringAfterLast('/').removeSuffix(".$EXTENSION")
        return profiles.firstOrNull { it.id == text }
            ?: profiles.firstOrNull { it.name.equals(text, ignoreCase = true) }
            ?: profiles.firstOrNull { it.name.equals(asName, ignoreCase = true) }
    }
}
