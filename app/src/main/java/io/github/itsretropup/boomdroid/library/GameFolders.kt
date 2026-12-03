package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.util.concurrent.CancellationException

/**
 * "Add a game folder": copies a Build or Wolfenstein game's folder (from GOG, Steam, a CD...)
 * into iwads/.
 *
 * A Doom game is one WAD file, but a Build game is a whole folder: Blood's BLOOD.RFF needs
 * SOUNDS.RFF, the tiles*.ART pictures and more beside it. A Wolfenstein game is eight files
 * ending in .WL6 (or .SOD...). So we copy folders.
 *
 * Stores often bury the game one level down and put their own launcher beside it: your Steam
 * Shadow Warrior is 551 MB, but the game itself is only the folder called "gameroot". So first
 * we [plan] which part of the folder is the game (pure Kotlin, so GameFoldersTest can check it
 * on a computer), then [copy] only that part.
 */
object GameFolders {

    /** One file inside the picked folder: [path] relative to it, written with "/" ("gameroot/SW.GRP"). */
    data class Entry(val path: String, val size: Long)

    /** One game folder to copy: the files under [prefix] go into iwads/[destName]/. */
    data class Plan(val destName: String, val prefix: String, val files: List<Entry>) {
        val bytes: Long get() = files.sumOf { it.size }
    }

    /** Folder names stores use for "the game itself", which say nothing about which game it is. */
    private val GENERIC = setOf("gameroot", "game", "data", "files", "base", "content", "app")

    /**
     * Decides what to copy from the picked folder. [pickedName] is the picked folder's own name.
     *
     * A game folder is one holding a game's main file (DUKE3D.GRP, BLOOD.RFF, SW.GRP, or
     * Wolfenstein's VSWAP.WL6...). If the
     * folder has none, one holding any Build file (an add-on's GRP) will do. A folder inside
     * another game folder isn't a game of its own (Steam's gameroot/classic/ has a second SW.GRP).
     *
     * The copy is named after the picked folder when the game sits in it or in a generic folder
     * like "gameroot"; otherwise after the folder holding the game ("Blood").
     */
    fun plan(entries: List<Entry>, pickedName: String): List<Plan> {
        fun dirOf(path: String) = path.substringBeforeLast('/', "")
        fun nameOf(path: String) = path.substringAfterLast('/')

        var markers = entries.filter { BuildGames.isMainFileName(nameOf(it.path)) || WolfGames.isMarkerName(nameOf(it.path)) }
            .map { dirOf(it.path) }
        // Quake: its pak0.pak sits in id1/ (or an add-on's folder), and the game folder to copy
        // is the one above, so the add-ons beside id1/ come too.
        markers = markers + entries.filter { QuakeGames.isMarkerPath(it.path) }.map { dirOf(dirOf(it.path)) }
        if (markers.isEmpty()) markers = entries.filter { BuildGames.isCandidateName(nameOf(it.path)) }.map { dirOf(it.path) }

        // The nearest-the-top folders win; a folder inside an already chosen one is skipped.
        val roots = mutableListOf<String>()
        for (dir in markers.distinct().sortedBy { it.count { c -> c == '/' } + if (it.isEmpty()) -1 else 0 }) {
            if (roots.none { root -> root.isEmpty() || dir == root || dir.startsWith("$root/") }) roots += dir
        }

        return roots.map { root ->
            val prefix = if (root.isEmpty()) "" else "$root/"
            val files = entries.filter { it.path.startsWith(prefix) }
            Plan(destinationName(root, pickedName), prefix, files)
        }
    }

    /** The name of the folder the copy gets inside iwads/. */
    fun destinationName(root: String, pickedName: String): String {
        val own = root.substringAfterLast('/')
        val parent = root.substringBeforeLast('/', "")
        val name = when {
            root.isEmpty() -> pickedName
            own.lowercase() in GENERIC -> if (parent.isEmpty()) pickedName else parent.substringAfterLast('/')
            else -> own
        }
        // Never a path, never a hidden folder.
        return name.replace('/', '-').replace('\\', '-').trim().trimStart('.').ifEmpty { "Game" }
    }

    // --- Copying (Android) ---------------------------------------------------------------------

    /** What happened: the folders now in iwads/ and the games found in them. */
    data class Result(val folders: List<File>, val games: List<KnownGame>)

    /** Told while copying: bytes done, bytes in all, and the name of the file being copied. */
    fun interface Progress { fun update(done: Long, total: Long, current: String) }

    /** A file in the picked folder: where it is for Android, and its path for [plan]. */
    private class Doc(val uri: Uri, val entry: Entry)

    /**
     * Copies the game folder(s) found inside [tree] (what Android's folder picker returned) into
     * [iwads], and says which games turned up. Call from a background thread; [cancelled] is asked
     * between chunks, and a cancelled or failed copy leaves nothing behind.
     *
     * Why not java.io.File on the picked folder? Android's picker hands out a "tree address"
     * (content://...) that only the ContentResolver can open, and listing a folder through it
     * means asking for each folder's children one at a time. Same reason [Importer] uses Uris.
     */
    fun copy(context: Context, tree: Uri, iwads: File, progress: Progress, cancelled: () -> Boolean): Result {
        val resolver = context.contentResolver
        val pickedName = displayName(context, tree) ?: "Game"
        val docs = mutableListOf<Doc>()
        collect(context, tree, DocumentsContract.getTreeDocumentId(tree), "", 0, docs)

        val plans = plan(docs.map { it.entry }, pickedName)
        if (plans.isEmpty()) return Result(emptyList(), emptyList())

        val total = plans.sumOf { it.bytes }
        var done = 0L
        val folders = mutableListOf<File>()
        iwads.mkdirs()
        try {
            for (plan in plans) {
                // Copy into a hidden ".partial" folder and rename at the end: renaming is
                // instant, so a copy that is cut short never leaves half a game for the scan.
                val partial = File(iwads, ".${plan.destName}.partial")
                partial.deleteRecursively()
                for (entry in plan.files) {
                    val doc = docs.first { it.entry === entry }
                    val target = File(partial, entry.path.removePrefix(plan.prefix))
                    target.parentFile?.mkdirs()
                    var written = 0L
                    val input = resolver.openInputStream(doc.uri) ?: error("Can't open ${entry.path}")
                    input.use { source ->
                        target.outputStream().use { out ->
                            val buffer = ByteArray(1 shl 16)
                            var lastReport = 0L
                            while (true) {
                                if (cancelled()) throw CancellationException("cancelled")
                                val n = source.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                written += n
                                if (written - lastReport >= (1 shl 20)) {
                                    lastReport = written
                                    progress.update(done + written, total, target.name)
                                }
                            }
                        }
                    }
                    // A copy that came out a different size is damaged; better to say so now.
                    if (entry.size > 0 && written != entry.size) error("${target.name} copied incompletely ($written of ${entry.size} bytes)")
                    done += written
                    progress.update(done, total, target.name)
                }
                val saved = Importer.freeName(iwads, plan.destName)
                if (!partial.renameTo(saved)) error("Could not save ${plan.destName}")
                folders += saved
            }
        } catch (e: Exception) {
            // Leave nothing half done: hidden partial folders, and folders already finished in this run.
            iwads.listFiles().orEmpty().filter { it.name.endsWith(".partial") && it.name.startsWith(".") }.forEach { it.deleteRecursively() }
            folders.forEach { it.deleteRecursively() }
            throw e
        }

        val games = folders.flatMap { Library.findBuildGames(it) + Library.findWolfGames(it) + Library.findQuakeGames(it) }
            .map { it.game }.distinct()
        // Copied, but nothing in it is a game we know: don't keep 500 MB of something else.
        if (games.isEmpty()) {
            folders.forEach { it.deleteRecursively() }
            return Result(emptyList(), emptyList())
        }
        return Result(folders, games)
    }

    /** Lists everything under [parentId], depth first. Entries are paths relative to the picked folder. */
    private fun collect(context: Context, tree: Uri, parentId: String, prefix: String, depth: Int, into: MutableList<Doc>) {
        if (depth > 8) return   // no game is nested this deep; also guards against shortcut loops
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        class Row(val id: String, val name: String, val dir: Boolean, val size: Long)
        val rows = mutableListOf<Row>()
        context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                rows += Row(
                    c.getString(0), c.getString(1),
                    c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                    if (c.isNull(3)) -1L else c.getLong(3),
                )
            }
        }
        for (row in rows.sortedBy { it.name.lowercase() }) {
            if (row.name.startsWith(".")) continue
            val path = prefix + row.name
            if (row.dir) collect(context, tree, row.id, "$path/", depth + 1, into)
            else into += Doc(DocumentsContract.buildDocumentUriUsingTree(tree, row.id), Entry(path, row.size))
        }
    }

    private fun displayName(context: Context, tree: Uri): String? {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return context.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }
}
