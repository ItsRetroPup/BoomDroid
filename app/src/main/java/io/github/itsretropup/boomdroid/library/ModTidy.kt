package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.InputStream
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Merges duplicate mods into the shared mods/ folder, once, on the first start after the update
 * that made mods shared (issue 39). Before it, playing one mod with three games meant three copies.
 *
 * Nobody is asked first, so it is deliberately careful:
 *  - only files with the same name AND the same contents count as copies,
 *  - profiles are pointed at the copy that stays, and saved, BEFORE any other copy is deleted,
 *  - the move is written down first (the "journal"), so if BoomDroid is closed halfway the next
 *    start can finish the job. Databases use the same trick,
 *  - anything unclear is left exactly as it is.
 *
 * A small marker file in configs/ remembers that it's done. It lives in the BoomDroid folder and
 * not in the app's own settings, because it says something about that folder.
 */
object ModTidy {

    /** How many extra copies were deleted, and how much space they took. */
    data class Result(val copies: Int, val bytes: Long)

    private fun marker(root: File) = File(root, "configs/mods-merged")
    private fun journal(root: File) = File(root, "configs/mods-merging")

    /**
     * Tidies the BoomDroid folder [root] if that hasn't been done yet (null if it has).
     * [onStart] is called only if there are files to compare. Call from a background thread.
     *
     * @Synchronized lets one thread in at a time: two scans can overlap when BoomDroid is opened,
     * and two tidies moving the same files would trip over each other. The second one waits, then
     * finds the marker and stops.
     */
    @Synchronized
    fun run(root: File, onStart: () -> Unit = {}): Result? {
        if (marker(root).exists()) return null
        // A profiles.json that can't be read names mods we'd never know about: leave everything alone.
        val profiles = ProfileStore.file(root)
        if (profiles.exists() && runCatching { ProfileStore.parse(profiles.readText()) }.isFailure) return null
        finishInterrupted(root)

        // Files that could be copies: same name, same size. User maps belong to one game each, and
        // Quake's mods live beside id1/, so neither takes part.
        val groups = Mods.scan(root)
            .filter { !it.isMap && it.sizeBytes > 0 && it.game?.family != GameFamily.QUAKE }
            .groupBy { Triple(it.name, it.sizeBytes, it.file.isDirectory) }
            .values.filter { it.size > 1 }
        if (groups.isNotEmpty()) onStart()

        var copies = 0
        var bytes = 0L
        for (group in groups) {
            for (same in identical(group)) {
                val removed = merge(root, same)
                copies += removed.size
                bytes += removed.sumOf { it.sizeBytes }
            }
        }
        marker(root).apply { parentFile?.mkdirs() }.writeText("Duplicate mods were merged into mods/. BoomDroid does this once.\n")
        return Result(copies, bytes)
    }

    /** Splits [group] (same name and size) into sets whose contents really are the same. */
    private fun identical(group: List<ModFile>): List<List<ModFile>> {
        val sets = mutableListOf<MutableList<ModFile>>()
        // distinctBy canonicalPath: two paths can lead to ONE file (a link). That's not a copy,
        // and "deleting the other one" would delete the only one.
        for (mod in group.distinctBy { it.file.canonicalPath }) {
            val match = sets.firstOrNull { sameContents(it.first().file, mod.file) }
            if (match != null) match += mod else sets += mutableListOf(mod)
        }
        return sets.filter { it.size > 1 }
    }

    /** Leaves one of [same] in mods/ and deletes the rest. Returns the ones it deleted. */
    private fun merge(root: File, same: List<ModFile>): List<ModFile> {
        val book = ProfileStore.load(root)
        // A profile from a newer BoomDroid that we can't read can't be pointed at a new place either.
        val untouchable = book.unreadable.flatMap(::textsIn).toSet()
        if (same.any { it.path in untouchable }) return emptyList()
        // Once shared, a mod's family is worked out from its contents. If that would hide it from
        // a game that lists it now, leave the copies where they are.
        val keep = same.firstOrNull { it.game == null } ?: same.first()
        if (!Mods.familiesOf(keep.file).containsAll(same.mapNotNull { it.game?.family })) return emptyList()

        // A folder mod called "doom" can't move into mods/: there, mods/doom is Doom's own folder.
        if (KnownGame.entries.any { it.folder.equals(keep.name, ignoreCase = true) }) return emptyList()

        val shared = Mods.sharedFolder(root)
        var stays = keep.file
        if (keep.game != null) {
            val target = Importer.freeName(shared, keep.name)
            // First line: where it goes. The rest: every path a profile might know it by.
            journal(root).apply { parentFile?.mkdirs() }
                .writeText((listOf(target.name) + same.map { it.path }).joinToString("\n"))
            if (keep.file.renameTo(target)) stays = target
        }
        repoint(root, book, same.map { it.path }, stays.relativeTo(shared).path)
        journal(root).delete()

        return same.filter { it !== keep }.filter { it.file.deleteRecursively() }
    }

    /**
     * If BoomDroid was closed right after a mod was moved, the profiles still name its old place.
     * The journal says what was moving: if the mod did arrive, the profiles are fixed here. (If
     * it didn't, nothing had changed yet.) The extra copies are found again by the normal tidy.
     */
    private fun finishInterrupted(root: File) {
        val journal = journal(root)
        if (!journal.exists()) return
        val lines = journal.readText().lines().filter { it.isNotEmpty() }
        val to = lines.firstOrNull()
        // It moved if the new place has a file and one of the old places has lost its own.
        val moved = to != null && File(Mods.sharedFolder(root), to).exists() &&
            lines.drop(1).any { !File(Mods.sharedFolder(root), it).exists() }
        if (moved) repoint(root, ProfileStore.load(root), lines.drop(1), to!!)
        journal.delete()
    }

    /** Points every profile that uses one of [from] at [to], and makes sure that was really saved. */
    private fun repoint(root: File, book: ProfileBook, from: List<String>, to: String) {
        val updated = from.fold(book) { b, path -> b.renameMod(path, to) }
        if (updated == book) return
        ProfileStore.save(root, updated)
        // Read it back: the caller deletes files next, so "probably saved" isn't good enough.
        check(ProfileStore.parse(ProfileStore.file(root).readText()).profiles == updated.profiles) { "profiles.json wasn't saved" }
    }

    /** Every piece of text anywhere inside [json]. */
    private fun textsIn(json: JsonElement): List<String> = when (json) {
        is JsonObject -> json.values.flatMap(::textsIn)
        is JsonArray -> json.flatMap(::textsIn)
        is JsonPrimitive -> listOf(json.content)
    }

    /**
     * Whether [a] and [b] hold exactly the same: two files byte for byte, or two folders with the
     * same files inside. It stops at the first difference, so different files are told apart fast.
     */
    fun sameContents(a: File, b: File): Boolean {
        if (a.isDirectory != b.isDirectory) return false
        if (a.isDirectory) {
            fun files(dir: File) = dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).path }.toSortedSet()
            val names = files(a)
            return names == files(b) && names.all { sameContents(File(a, it), File(b, it)) }
        }
        if (a.length() != b.length()) return false
        return a.inputStream().use { first -> b.inputStream().use { second -> sameBytes(first, second) } }
    }

    private fun sameBytes(first: InputStream, second: InputStream): Boolean {
        val one = ByteArray(CHUNK)
        val two = ByteArray(CHUNK)
        while (true) {
            val n = readFully(first, one)
            if (n != readFully(second, two)) return false
            if (n == 0) return true
            // Past n the buffers may hold leftovers of the last chunk, so only compare up to n.
            for (i in 0 until n) if (one[i] != two[i]) return false
        }
    }

    private const val CHUNK = 256 * 1024

    /** Fills [buffer] as far as the file goes. A single read() may return less than you asked for. */
    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var filled = 0
        while (filled < buffer.size) {
            val n = input.read(buffer, filled, buffer.size - filled)
            if (n < 0) break
            filled += n
        }
        return filled
    }
}
