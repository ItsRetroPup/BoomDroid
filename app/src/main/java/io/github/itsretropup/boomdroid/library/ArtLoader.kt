package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import io.github.itsretropup.boomdroid.library.db.Profile
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap

/**
 * Finds the picture for a game or a profile tile. In order:
 *
 *  1. Your own picture in the data folder's art/ folder:
 *       art/<profile name>.png   for a profile, e.g. art/Brutal Doom.png
 *       art/<game>.png           for a game, named like its IWAD: doom2.png, tnt.png, heretic.png...
 *     .jpg, .jpeg and .webp work too. Capital letters don't matter.
 *  2. The game's own title screen, read from its IWAD (see [TitleArt]).
 *  3. For an imported game with neither (the Build games: their files aren't WADs), the top
 *     picture on SteamGridDB, downloaded once and saved in art/ like your own pictures. Only
 *     if you've entered a SteamGridDB key in Settings. See [autoArt].
 *  4. Nothing: the tile shows its plain colour (a game that isn't imported yet).
 *
 * Every call reads files, so call these from a background thread (Dispatchers.IO).
 */
class ArtLoader(private val context: Context) {

    /**
     * Pictures already loaded, so scrolling back to a tile doesn't load it again. An "LRU"
     * (least recently used) cache keeps the 32 most recently used and forgets older ones, so
     * memory use stays small.
     */
    private val memory = LruCache<String, Bitmap>(32)

    /** Title screens we've already decoded, saved as PNGs so the next start is quick. */
    private val decoded = File(context.cacheDir, "art").apply { mkdirs() }

    /** When the art/ folder last changed, the last time we looked. */
    private var artFolderChangedAt = -1L

    /**
     * Checks whether pictures were added to or removed from art/ (a folder's "last modified"
     * time changes when that happens). If so, forgets what's loaded and returns true, so the
     * tiles load again.
     */
    fun refresh(): Boolean {
        val changedAt = Storage(context).art.lastModified()
        if (changedAt == artFolderChangedAt) return false
        artFolderChangedAt = changedAt
        memory.evictAll()
        return true
    }

    /** What's already loaded for this tile, without touching any file (safe on any thread). */
    fun peek(entry: LibraryEntry, profile: Profile? = null): Bitmap? = memory.get(key(entry, profile))

    fun load(entry: LibraryEntry, profile: Profile? = null): Bitmap? {
        val key = key(entry, profile)
        memory.get(key)?.let { return it }
        retryOldAutoArt()
        val art = Storage(context).art
        val bitmap = profile?.let { custom(art, it.name) }
            ?: custom(art, gameArtName(entry.game))
            ?: titleScreen(entry)
            ?: autoArt(entry)
            ?: return null
        memory.put(key, bitmap)
        return bitmap
    }

    /** One name per tile picture: the game, which IWAD it uses, and the profile's name. */
    private fun key(entry: LibraryEntry, profile: Profile?): String {
        val source = (entry.state as? EntryState.Ready)?.file?.id?.toString() ?: entry.state::class.simpleName
        return "${entry.game.name}/$source/${profile?.name.orEmpty()}"
    }

    /** Forgets everything loaded, so every tile loads its picture again. */
    fun invalidate() {
        memory.evictAll()
        artFolderChangedAt = -1L
    }

    /** Your pictures in art/ called [name] (any picture extension). */
    private fun customFiles(folder: File, name: String): List<File> =
        folder.listFiles().orEmpty().filter {
            it.isFile && it.nameWithoutExtension.equals(fileName(name), ignoreCase = true) &&
                it.extension.lowercase() in PICTURE_EXTENSIONS
        }

    /** Whether you've set your own picture called [name]. */
    fun hasCustom(name: String): Boolean = customFiles(Storage(context).art, name).isNotEmpty()

    /**
     * Saves a picture (from SteamGridDB) as art/<name>.<extension>, replacing any picture of
     * yours with that name. Written to a temporary name first, then renamed, so a failed
     * download never leaves half a picture behind.
     */
    fun save(name: String, bytes: ByteArray, extension: String) {
        val folder = Storage(context).art
        val partial = File(folder, "${fileName(name)}.$extension.partial")
        partial.writeBytes(bytes)
        customFiles(folder, name).forEach { it.delete() }
        if (!partial.renameTo(File(folder, "${fileName(name)}.$extension"))) error("couldn't save the picture")
        invalidate()
    }

    /** Removes your picture called [name], so the title screen shows again. */
    fun remove(name: String) {
        customFiles(Storage(context).art, name).forEach { it.delete() }
        invalidate()
    }

    /** A picture of yours called [name] in art/, if there is one. */
    private fun custom(folder: File, name: String): Bitmap? {
        val file = customFiles(folder, name).firstOrNull() ?: return null
        // Photos can be huge (4000 pixels wide). First read only the size ("bounds"), then
        // load a smaller copy: inSampleSize = 2 keeps every 2nd pixel, 4 every 4th, and so on.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 800) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** The game's title screen, from its IWAD (or from the APK, for Freedoom). */
    private fun titleScreen(entry: LibraryEntry): Bitmap? {
        val game = entry.game
        // Each source gets a name that changes if the file changes, so an updated WAD is
        // decoded again instead of showing an old picture.
        val (id, reader) = when (val state = entry.state) {
            is EntryState.Ready -> {
                val file = File(state.file.path)
                if (!file.exists()) return null
                "${game.name}-${file.length()}-${file.lastModified()}" to fileReader(file)
            }
            EntryState.Bundled -> {
                val updated = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
                "${game.name}-bundled-$updated" to assetReader("freedoom/${game.defaultFileName}")
            }
            EntryState.Locked -> return null
        }
        val png = File(decoded, "$id.png")
        if (png.exists()) BitmapFactory.decodeFile(png.path)?.let { return it }

        val image = runCatching { TitleArt.read(reader) }.getOrNull() ?: return null
        val pixels = Bitmap.createBitmap(image.pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        // Doom-era screens were 320 x 200 pixels shown on 4:3 monitors, so each pixel was a bit
        // taller than wide. Stretching to 640 x 480 shows the picture in its intended shape, and
        // "filter = false" keeps the pixels crisp instead of blurring them.
        val bitmap = Bitmap.createScaledBitmap(pixels, image.width * 2, image.width * 2 * 3 / 4, false)
        runCatching { png.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return bitmap
    }

    /**
     * Games we've already tried to find a picture for on SteamGridDB, one name per line. We only
     * try once per game, whatever the result: so a picture you remove stays removed, and a game
     * SteamGridDB doesn't know isn't searched for again on every start.
     */
    private val autoTried = File(context.noBackupFilesDir, "steamgriddb_auto_tried_v2")

    /**
     * The first version's list. It searched once by one name and took the first result, which
     * gave nothing for WWII GI and gave add-ons their main game's picture. [retryOldAutoArt]
     * clears it up once, so those games are looked up again the new way.
     */
    private val oldAutoTried = File(context.noBackupFilesDir, "steamgriddb_auto_tried")

    /**
     * Once: an add-on whose automatic picture is the very same file as its main game's (byte
     * for byte, so it must be the copy the first version saved, not one you chose) loses it,
     * and the old "already tried" list goes. Games that still have no picture then try again.
     */
    private fun retryOldAutoArt() {
        synchronized(oldAutoTried) {
            if (!oldAutoTried.exists()) return
            val art = Storage(context).art
            for (game in KnownGame.entries) {
                val main = mainGame(game) ?: continue
                val own = customFiles(art, gameArtName(game)).singleOrNull() ?: continue
                val theirs = customFiles(art, gameArtName(main)).singleOrNull() ?: continue
                if (own.length() == theirs.length() && own.readBytes().contentEquals(theirs.readBytes())) own.delete()
            }
            oldAutoTried.delete()
            memory.evictAll()
        }
    }

    /** Games being looked up right now (a game can show on two tiles at once: don't fetch twice). */
    private val autoBusy = ConcurrentHashMap.newKeySet<KnownGame>()

    /** Games whose look-up failed this time (no internet, say): tried again next start, not now. */
    private val autoFailed = ConcurrentHashMap.newKeySet<KnownGame>()

    /**
     * Downloads [entry]'s artwork from SteamGridDB and saves it as art/<game>.png (or .jpg), so
     * from then on it's simply "your picture", which you can change or remove on the game's page.
     *
     * Which picture? We try the searches in [artQueries] in order, pick a result with
     * [pickMatch], and take its top-rated picture: wide if it has one (the shape that fits our
     * tiles best), else box-shaped, else a banner. The first search that gives a picture wins.
     */
    private fun autoArt(entry: LibraryEntry): Bitmap? {
        val game = entry.game
        if (entry.state !is EntryState.Ready) return null
        val key = SteamGridKey.load(context)
        if (key.isBlank() || game in autoFailed || !autoBusy.add(game)) return null
        try {
            val tried = synchronized(autoTried) { autoTried.takeIf { it.exists() }?.readLines().orEmpty() }
            if (game.name in tried) return null

            val result = runCatching {
                val api = SteamGridDb(key)
                findPicture(api, game)?.let { picture ->
                        val extension = picture.url.substringAfterLast('.', "png").lowercase()
                            .takeIf { it in PICTURE_EXTENSIONS } ?: "png"
                        save(gameArtName(game), SteamGridDb.download(picture.url), extension)
                    }
            }
            // A network problem (or a key SteamGridDB refused): try again next time the app
            // starts. Anything else (found it, or there was nothing to find): done for good.
            if (result.exceptionOrNull() is IOException) {
                autoFailed.add(game)
                return null
            }
            synchronized(autoTried) { autoTried.appendText(game.name + "\n") }
            return custom(Storage(context).art, gameArtName(game))
        } finally {
            autoBusy.remove(game)
        }
    }

    /** The first picture the searches for [game] find (see [autoArt]), or null. */
    private fun findPicture(api: SteamGridDb, game: KnownGame): SteamGridDb.Picture? {
        val searched = HashMap<String, List<SteamGridDb.Game>>()   // don't ask twice for one name
        for (query in artQueries(game)) {
            val matches = searched.getOrPut(query.term) { api.search(query.term) }
            val match = pickMatch(matches, query) ?: continue
            for (kind in listOf(SteamGridDb.Kind.WIDE, SteamGridDb.Kind.TALL, SteamGridDb.Kind.BANNER)) {
                api.pictures(match.id, kind).firstOrNull()?.let { return it }
            }
        }
        return null
    }

    /** Reads parts of a file on disk, jumping straight to each position ("random access"). */
    private fun fileReader(file: File) = TitleArt.Reader { position, size ->
        RandomAccessFile(file, "r").use { raf ->
            ByteArray(size).also { raf.seek(position); raf.readFully(it) }
        }
    }

    /**
     * Reads parts of a file packed in the APK. These can only be read from the start, so each
     * read opens it again and skips ahead to [position]. Only four reads are needed (header,
     * directory, palette, picture), so that's fine.
     */
    private fun assetReader(path: String) = TitleArt.Reader { position, size ->
        context.assets.open(path).use { input ->
            var left = position
            while (left > 0) {
                val skipped = input.skip(left)
                if (skipped <= 0) error("$path is shorter than expected")
                left -= skipped
            }
            val bytes = ByteArray(size)
            var read = 0
            while (read < size) {
                val n = input.read(bytes, read, size - read)
                if (n < 0) error("$path is shorter than expected")
                read += n
            }
            bytes
        }
    }

    companion object {
        private val PICTURE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

        /**
         * The picture name for a game: its main file's name without the extension (doom2, tnt,
         * heretic, DUKE3D, BLOOD...). Redneck Rampage and Rides Again share REDNECK.GRP, so
         * Rides Again gets its own name.
         */
        fun gameArtName(game: KnownGame): String = when (game) {
            KnownGame.REDNECK_RIDES_AGAIN -> "RIDESAGAIN"
            else -> game.defaultFileName.substringBeforeLast('.')
        }

        /**
         * [name] made safe as a file name: characters that file systems don't allow
         * (/ \ : * ? " < > |) become "_". So a profile called "Doom: Brutal" uses
         * art/Doom_ Brutal.png.
         */
        fun fileName(name: String): String = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
    }
}
