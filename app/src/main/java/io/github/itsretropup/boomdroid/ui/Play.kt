package io.github.itsretropup.boomdroid.ui

import io.github.itsretropup.boomdroid.library.Art

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.itsretropup.boomdroid.engine.ChocolateDoom
import io.github.itsretropup.boomdroid.engine.CommandLine
import io.github.itsretropup.boomdroid.engine.CrispyDoom
import io.github.itsretropup.boomdroid.engine.Engine
import io.github.itsretropup.boomdroid.engine.EngineActivity
import io.github.itsretropup.boomdroid.engine.Game
import io.github.itsretropup.boomdroid.library.CustomFolders
import io.github.itsretropup.boomdroid.engine.Raze
import io.github.itsretropup.boomdroid.engine.UzDoom
import io.github.itsretropup.boomdroid.library.GameFamily
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.WolfGames
import io.github.itsretropup.boomdroid.engine.EcWolf
import io.github.itsretropup.boomdroid.engine.VkQuake
import io.github.itsretropup.boomdroid.library.QuakeGames
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.ui.components.ToastState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Returns the function to call when you press A on a profile in a hub.
 *
 * Starting a game takes two steps:
 *  1. Get the files ready: work out the mods and save folder ([Game.of]), write the engine's
 *     settings, and for UZDoom copy its own data files out of the APK the first time. That's
 *     file work, so it runs on a background thread (Dispatchers.IO); doing it on the main
 *     thread would freeze the screen meanwhile.
 *  2. Back on the main thread, start EngineActivity with the command line.
 *
 * rememberCoroutineScope gives us a scope tied to this screen: if the screen went away
 * mid-copy, the work would be cancelled instead of starting a game nobody asked for.
 *
 * @param onLaunched called right after the game screen has been started.
 * @param onStarted told which profile started, so its "last played" time can be saved.
 */
@Composable
fun rememberPlay(toast: ToastState, data: AppData, onLaunched: () -> Unit = {}, onStarted: (Profile) -> Unit): (Profile) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // rememberUpdatedState: the function we return is made once, but should always see the
    // newest scan, not the one from when it was made.
    val latest by rememberUpdatedState(data)
    // Ignore extra A presses while a game is already starting.
    var starting by remember { mutableStateOf(false) }

    return { profile ->
        val iwad = latest.iwad(profile.game)
        val missing = profile.mods.count { it.enabled && it.path !in latest.modsByPath }
        when {
            starting -> Unit
            iwad == null || !iwad.exists() -> toast.show("Can't find the game file for ${profile.game.title}")
            else -> {
                starting = true
                toast.show(if (missing > 0) "Starting without ${LibraryCards.plural(missing, "missing mod")}…" else "Starting ${profile.name}…")
                scope.launch {
                    try {
                        val title = profile.name
                        val subtitle = "${profile.game.title} · ${profile.engine.displayName}"
                        val intent = withContext(Dispatchers.IO) {
                            val game = Game.of(profile, iwad, latest.folder, latest.modsByPath, CustomFolders.saves(latest.folder))
                            when (profile.engine) {
                                Engine.CHOCOLATE_DOOM ->
                                    EngineActivity.intent(
                                        context, profile.engine, ChocolateDoom.arguments(context, game),
                                        title = title, subtitle = subtitle, game = profile.game,
                                    )
                                Engine.CRISPY_DOOM ->
                                    EngineActivity.intent(
                                        context, profile.engine, CrispyDoom.arguments(context, game),
                                        title = title, subtitle = subtitle, game = profile.game,
                                    )
                                Engine.UZDOOM -> {
                                    val launch = UzDoom.prepare(context, game)
                                    EngineActivity.intent(
                                        context, profile.engine, launch.args, launch.environment,
                                        title = title, subtitle = subtitle, game = profile.game,
                                    )
                                }
                                Engine.RAZE -> Raze.prepare(
                                    context, latest.folder, iwad, profile.game,
                                    // Every Build game's folder: an add-on needs its main game's files too.
                                    latest.games.filter { it.game.family == GameFamily.BUILD }.mapNotNull { it.file.parentFile },
                                    game.saveDir, CommandLine.split(profile.extraArgs), title, subtitle,
                                    // Packs, scripts and definition files in load order, and the level to start on.
                                    mods = profile.modsToLoad(latest.modsByPath).filterNot { it.isMap }.map { it.file },
                                    startMap = latest.modsByPath[profile.startMap]?.file,
                                    smooth = profile.look == 1,
                                    alwaysRun = profile.alwaysRun,
                                    layout = profile.layout(),
                                )
                                // The Quake folder is the one above id1/ (or above the add-on's folder).
                                Engine.VKQUAKE -> VkQuake.prepare(
                                    context, QuakeGames.quakeFolder(iwad) ?: latest.folder, game.saveDir, title, subtitle,
                                    addon = QuakeGames.gameFolderArg(iwad),
                                    extraArgs = CommandLine.split(profile.extraArgs), game = profile.game,
                                    // The shareware stops with an error on any mod, so never pass one.
                                    mod = profile.quakeMod.takeIf { it.isNotEmpty() && profile.game != KnownGame.QUAKE_SHAREWARE },
                                    startMap = profile.startMap.ifEmpty { null },
                                    layout = profile.layout(),
                                    alwaysRun = profile.alwaysRun,
                                    smooth = profile.look == 1,
                                    skill = profile.skill,
                                )
                                Engine.ECWOLF -> EcWolf.prepare(
                                    // The game's own folder (the one with VSWAP.WL6), and its ending: "wl6".
                                    context, latest.folder, iwad.parentFile ?: latest.folder, WolfGames.dataExtension(iwad),
                                    game.saveDir, title, subtitle,
                                    mods = profile.modsToLoad(latest.modsByPath).map { it.file },
                                    extraArgs = CommandLine.split(profile.extraArgs),
                                    game = profile.game,
                                    layout = profile.layout(),
                                    alwaysRun = profile.alwaysRun,
                                    skill = profile.skill,
                                    fullScreen = profile.look == 1,
                                )
                            }
                        }
                        // The box art, for the second-screen dashboard.
                        EngineActivity.withArt(intent, Art.forProfile(latest.folder, profile.id, latest.art[profile.game]))
                        // The profile's buttons, for the Controls lists and touch labels (F1).
                        EngineActivity.withButtons(intent, profile.layout())
                        onStarted(profile)
                        context.startActivity(intent)
                        onLaunched()
                    } catch (e: Exception) {
                        // e.g. storage full. Say so instead of crashing the launcher.
                        toast.show("Couldn't start ${profile.name}: ${e.message}")
                    } finally {
                        starting = false
                    }
                }
            }
        }
    }
}
