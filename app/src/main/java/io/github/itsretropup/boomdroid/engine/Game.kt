package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.Profile
import java.io.File

/**
 * Everything an engine needs to know to start one profile: the game file, where saves go,
 * and the profile's part of the command line (mods, skill, extra words).
 *
 * It's the "doorway" between the launcher and the engines: the launcher fills one in from a
 * profile, and ChocolateDoom / UzDoom turn it into their own command lines. Neither engine
 * needs to know what a profile is.
 */
data class Game(
    val iwad: File,
    val saveDir: File,
    val content: List<String>,
    /** The profile's id: UZDoom keeps one settings file per profile (F1). */
    val profileId: String = "",
    /** The profile's controller layout (F1), written into the engine's settings at every launch. */
    val layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?> = emptyMap(),
) {
    companion object {
        /**
         * Files a game needs beside its main data file. Strife's speech lives in a separate
         * VOICES.WAD; without it the game plays in silence. It isn't a mod (you never choose it),
         * so if it sits in the same folder as strife1.wad we load it ahead of the mods.
         */
        fun companionFiles(iwad: File, root: File? = null): List<String> {
            if (!iwad.name.equals("strife1.wad", ignoreCase = true)) return emptyList()
            // Beside the game first, then (for files imported as a "mod") in any mods folder.
            val places = listOfNotNull(iwad.parentFile) + root?.let { File(it, "mods").listFiles().orEmpty().filter { d -> d.isDirectory } + File(it, "mods") }.orEmpty()
            val voices = places.firstNotNullOfOrNull { dir ->
                dir.listFiles()?.firstOrNull { it.isFile && it.name.equals("voices.wad", ignoreCase = true) }
            }
            return listOfNotNull(voices?.absolutePath)
        }

        /**
         * Builds the [Game] for [profile]. [available] is the mod scan, by path.
         * Mods that are off, missing, or that this engine can't load are left out.
         * [saves] is the saves folder (saves/ in [root] unless you picked your own in Settings).
         */
        fun of(profile: Profile, iwad: File, root: File, available: Map<String, ModFile>, saves: File = File(root, "saves")): Game {
            val mods = profile.modsToLoad(available)
            val content = CommandLine.content(
                files = companionFiles(iwad, root) + mods.filterNot { it.isPatch }.map { it.file.absolutePath },
                patches = mods.filter { it.isPatch }.map { it.file.absolutePath },
                skill = profile.skill,
                extra = profile.extraArgs,
            )
            return Game(iwad, profile.saveFolder(saves, iwad), content, profile.id, profile.layout())
        }
    }
}
