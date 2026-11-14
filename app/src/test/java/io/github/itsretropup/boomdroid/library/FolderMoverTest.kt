package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.db.GameFile
import io.github.itsretropup.boomdroid.library.db.GameFileDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Moving the data folder: files arrive, the library follows, nothing is overwritten. */
class FolderMoverTest {

    // A fresh empty folder for each test, deleted afterwards.
    @get:Rule val temp = TemporaryFolder()

    /** A pretend database: a list in memory, enough for FolderMover. */
    private class FakeDao(val rows: MutableList<GameFile>) : GameFileDao {
        override fun observeAll(): Flow<List<GameFile>> = flowOf(rows)
        override suspend fun findBySha1(sha1: String) = rows.firstOrNull { it.sha1 == sha1 }
        override suspend fun all() = rows.toList()
        override suspend fun insert(file: GameFile): Long { rows += file; return rows.size.toLong() }
        override suspend fun update(file: GameFile) { rows.replaceAll { if (it.id == file.id) file else it } }
        override suspend fun delete(file: GameFile) { rows.removeAll { it.id == file.id } }
    }

    private fun row(id: Long, path: File) = GameFile(
        id = id, displayName = path.name, path = path.absolutePath, kind = FileKind.PWAD,
        game = null, sizeBytes = path.length(), sha1 = "sha$id", importedAt = 0,
    )

    private fun write(file: File, text: String) = file.apply { parentFile?.mkdirs(); writeText(text) }

    @Test fun movesFilesAndUpdatesTheLibrary() = runBlocking {
        val old = temp.newFolder("old")
        val new = File(temp.root, "new")
        val wad = write(File(old, "mods/maps.wad"), "maps")
        write(File(old, "saves/chocolate-doom/doom2.wad/doomsav0.dsg"), "save")
        val dao = FakeDao(mutableListOf(row(1, wad)))

        val moved = FolderMover(dao).move(old, new)

        assertEquals(2, moved)
        assertEquals("maps", File(new, "mods/maps.wad").readText())
        assertEquals("save", File(new, "saves/chocolate-doom/doom2.wad/doomsav0.dsg").readText())
        assertFalse(wad.exists())
        assertEquals(File(new, "mods/maps.wad").absolutePath, dao.rows.single().path)
    }

    @Test fun neverOverwritesAFileAlreadyThere() = runBlocking {
        val old = temp.newFolder("old")
        val new = temp.newFolder("new")
        val wad = write(File(old, "mods/maps.wad"), "old copy")
        write(File(new, "mods/maps.wad"), "already here")
        val dao = FakeDao(mutableListOf(row(1, wad)))

        val moved = FolderMover(dao).move(old, new)

        assertEquals(0, moved)
        assertEquals("already here", File(new, "mods/maps.wad").readText())
        assertTrue(wad.exists())                       // the old one is left alone...
        assertEquals(wad.absolutePath, dao.rows.single().path)  // ...and the library still points at it
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesToMoveIntoItself() {
        runBlocking {
            val old = temp.newFolder("old")
            FolderMover(FakeDao(mutableListOf())).move(old, File(old, "inside"))
        }
    }
}
