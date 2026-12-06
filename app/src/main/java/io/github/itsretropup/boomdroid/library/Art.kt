package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Where a game's box art comes from. Alex's order of preference (28 November):
 *   1. your own image in BoomDroid/art/        (doom2.png, doom2.jpg or doom2.webp: the game's folder name)
 *   2. a cover fetched from SteamGridDB        (kept in art/steamgriddb/, only if you added a key)
 *   3. the art bundled in the app              (Freedoom and LibreQuake: BoomDroid's own originals)
 *   4. none: the game shows a name card
 * Putting your own image first means you can always override a wrong or ugly download.
 */
sealed class ArtSource {
    /**
     * A picture file. [modified] is part of the identity, so replacing the file (a new download,
     * or you copy a better image over it) makes the screens load it again.
     */
    data class OnDisk(val file: File, val modified: Long) : ArtSource()

    /** A picture inside the APK, by its name under assets/art/. */
    data class Bundled(val name: String) : ArtSource()
}

object Art {

    /**
     * The games that have box art inside the APK (assets/art/<folder>.webp). The games themselves
     * aren't in the APK any more, but these covers are BoomDroid's own small pictures, so
     * someone who adds Freedoom or LibreQuake still gets a nice card.
     */
    private val BUNDLED = setOf(KnownGame.FREEDOOM1, KnownGame.FREEDOOM2, KnownGame.LIBREQUAKE)

    private val EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")

    /** Where fetched covers are kept: a folder of its own, so it's clear which are yours. */
    fun fetchedFolder(root: File) = File(root, "art/steamgriddb")

    fun fetchedFile(root: File, game: KnownGame) = File(fetchedFolder(root), "${game.folder}.jpg")

    /** A profile's own cover (picked from SteamGridDB, or an image of yours): one file per profile id. */
    fun profileFile(root: File, id: String) = File(root, "art/profiles/$id.jpg")

    /** A profile's cover: its own if it has one, otherwise its game's art ([gameArt]). */
    fun forProfile(root: File, id: String, gameArt: ArtSource?): ArtSource? {
        val own = profileFile(root, id)
        return if (own.isFile) ArtSource.OnDisk(own, own.lastModified()) else gameArt
    }

    /** The image you put in art/ yourself for [game] (it beats everything else), or null. */
    fun yours(root: File, game: KnownGame): File? =
        EXTENSIONS.map { File(File(root, "art"), "${game.folder}.$it") }.firstOrNull { it.isFile }

    /** The art for [game], by the order above, or null if there's none. */
    fun find(root: File, game: KnownGame): ArtSource? {
        val artFolder = File(root, "art")
        val yours = EXTENSIONS.map { File(artFolder, "${game.folder}.$it") }.firstOrNull { it.isFile }
        if (yours != null) return ArtSource.OnDisk(yours, yours.lastModified())
        val fetched = fetchedFile(root, game)
        if (fetched.isFile) return ArtSource.OnDisk(fetched, fetched.lastModified())
        return if (game in BUNDLED) ArtSource.Bundled(game.folder + ".webp") else null
    }

    /** Games that could use a download: they have no art of their own and nothing bundled. */
    fun wantsDownload(root: File, game: KnownGame): Boolean = game !in BUNDLED && find(root, game) == null

    /**
     * Decodes [source] into a bitmap no wider than about [maxWidth] pixels. Cover cards are a
     * few hundred pixels wide, and a SteamGridDB cover is 600 x 900, so decoding at full size
     * would waste memory. inSampleSize = 2 means "read every second pixel" (half the size);
     * Android only accepts powers of two, so we pick the biggest that still keeps [maxWidth].
     *
     * Returns null if the file can't be read as a picture (a broken download, say).
     * Call from a background thread.
     */
    fun decode(context: Context, source: ArtSource, maxWidth: Int): Bitmap? = runCatching {
        fun open() = when (source) {
            is ArtSource.OnDisk -> source.file.inputStream()
            is ArtSource.Bundled -> context.assets.open("art/${source.name}")
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }  // read only the size
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, maxWidth) }
        open().use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

    /** The biggest power of two that keeps the picture at least [target] pixels wide. */
    fun sampleSize(width: Int, target: Int): Int {
        var size = 1
        while (width / (size * 2) >= target) size *= 2
        return size
    }
}
