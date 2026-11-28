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
data class Game(val iwad: File, val saveDir: File, val content: List<String>) {
    companion object {
        /**
         * Builds the [Game] for [profile]. [available] is the mod scan, by path.
         * Mods that are off, missing, or that this engine can't load are left out.
         */
        fun of(profile: Profile, iwad: File, root: File, available: Map<String, ModFile>): Game {
            val mods = profile.modsToLoad(available)
            val content = CommandLine.content(
                files = mods.filterNot { it.isPatch }.map { it.file.absolutePath },
                patches = mods.filter { it.isPatch }.map { it.file.absolutePath },
                skill = profile.skill,
                extra = profile.extraArgs,
            )
            return Game(iwad, profile.saveFolder(root, iwad), content)
        }
    }
}
