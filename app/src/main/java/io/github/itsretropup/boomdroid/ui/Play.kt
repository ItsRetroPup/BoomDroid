package io.github.itsretropup.boomdroid.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.itsretropup.boomdroid.engine.ChocolateDoom
import io.github.itsretropup.boomdroid.engine.Engine
import io.github.itsretropup.boomdroid.engine.EngineActivity
import io.github.itsretropup.boomdroid.engine.UzDoom
import io.github.itsretropup.boomdroid.ui.components.ToastState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Returns the function the Home tab calls when you press A on a pinned profile.
 *
 * Starting a game takes two steps:
 *  1. Get the files ready: copy Freedoom (and for UZDoom its own data files) out of the APK
 *     the first time, and write the settings. That's file work, so it runs on a background thread
 *     (Dispatchers.IO); doing it on the main thread would freeze the screen meanwhile.
 *  2. Back on the main thread, start EngineActivity with the command line.
 *
 * rememberCoroutineScope gives us a scope tied to this screen: if the screen went away
 * mid-copy, the work would be cancelled instead of starting a game nobody asked for.
 */
@Composable
fun rememberPlay(toast: ToastState): (PinnedProfile) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Ignore extra A presses while a game is already starting.
    var starting by remember { mutableStateOf(false) }

    return { pin ->
        val iwad = pin.bundledIwad
        when {
            starting -> Unit
            iwad == null -> toast.show("Your own Doom files arrive in milestone 4")
            else -> {
                starting = true
                toast.show("Starting ${pin.game}…")
                scope.launch {
                    try {
                        val engine = Engine.entries.first { it.displayName == pin.engine }
                        val intent = withContext(Dispatchers.IO) {
                            val file = ChocolateDoom.installBundledIwad(context, iwad)
                            when (engine) {
                                Engine.CHOCOLATE_DOOM ->
                                    EngineActivity.intent(
                                        context, engine, ChocolateDoom.arguments(context, file),
                                        title = pin.name, subtitle = "${pin.game} · ${pin.engine}",
                                    )
                                Engine.UZDOOM -> {
                                    val launch = UzDoom.prepare(context, file)
                                    EngineActivity.intent(
                                        context, engine, launch.args, launch.environment,
                                        title = pin.name, subtitle = "${pin.game} · ${pin.engine}",
                                    )
                                }
                            }
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // e.g. storage full. Say so instead of crashing the launcher.
                        toast.show("Couldn't start ${pin.game}: ${e.message}")
                    } finally {
                        starting = false
                    }
                }
            }
        }
    }
}
