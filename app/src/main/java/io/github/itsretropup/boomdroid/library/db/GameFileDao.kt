package io.github.itsretropup.boomdroid.library.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * DAO = "data access object": the list of questions and changes we can make to the table.
 * We only write the SQL and the function signature; Room generates the code behind it when
 * the app is built (that's what the KSP plugin in build.gradle.kts does).
 */
@Dao
interface GameFileDao {

    /**
     * Every imported file. Returning a [Flow] means "keep watching": whenever a row is added,
     * Room sends the new list, and the game list on screen updates by itself.
     */
    @Query("SELECT * FROM game_files ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<GameFile>>

    /** `suspend`: database work must not run on the main thread, so Room runs it elsewhere. */
    @Query("SELECT * FROM game_files WHERE sha1 = :sha1 LIMIT 1")
    suspend fun findBySha1(sha1: String): GameFile?

    /** Every row, once (not a Flow). Used when checking the folders for added or removed files. */
    @Query("SELECT * FROM game_files")
    suspend fun all(): List<GameFile>

    @Insert
    suspend fun insert(file: GameFile): Long

    /** Saves changes to an existing row (found by its id). Used when files move folder. */
    @Update
    suspend fun update(file: GameFile)

    @Delete
    suspend fun delete(file: GameFile)
}
