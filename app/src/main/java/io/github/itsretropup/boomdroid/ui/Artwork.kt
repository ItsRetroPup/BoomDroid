package io.github.itsretropup.boomdroid.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.itsretropup.boomdroid.library.ArtLoader
import io.github.itsretropup.boomdroid.library.LibraryEntry
import io.github.itsretropup.boomdroid.library.db.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The art loader for every tile (null in Android Studio's previews: tiles show plain colours). */
val LocalArtLoader = staticCompositionLocalOf<ArtLoader?> { null }

/**
 * Goes up by one each time the launcher comes back to the front, so tiles look for new
 * pictures you may have copied into art/ meanwhile.
 */
val LocalArtVersion = staticCompositionLocalOf { 0 }

/**
 * The picture for a game's tile, or a profile's ([profile] set). Null until it has loaded,
 * and if there's none.
 *
 * produceState: start with a value (what's already in memory, or null), then run the block in
 * the background and update the value when it's done, which redraws the tile with its picture.
 * The keys after the first value say when to load again: another game, a newly imported IWAD,
 * a renamed profile, or new pictures in art/.
 */
@Composable
fun rememberArt(entry: LibraryEntry, profile: Profile? = null): ImageBitmap? {
    val loader = LocalArtLoader.current
    val version = LocalArtVersion.current
    val art = produceState(
        initialValue = loader?.peek(entry, profile)?.asImageBitmap(),
        entry, profile?.name, version,
    ) {
        if (loader == null) return@produceState
        value = withContext(Dispatchers.IO) {
            // A damaged file shouldn't crash the launcher: no picture is fine.
            runCatching { loader.load(entry, profile) }.getOrNull()
        }?.asImageBitmap()
    }
    return art.value
}
