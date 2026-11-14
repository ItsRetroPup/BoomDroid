package io.github.itsretropup.boomdroid.library.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** The questions and changes we can make to the profiles table. See [GameFileDao]. */
@Dao
interface ProfileDao {

    /** Every profile, oldest first. The screens pick out the ones for the game they show. */
    @Query("SELECT * FROM profiles ORDER BY createdAt")
    fun observeAll(): Flow<List<Profile>>

    @Insert
    suspend fun insert(profile: Profile): Long

    /** Saves changes to an existing row, found by its id. */
    @Update
    suspend fun update(profile: Profile)

    @Delete
    suspend fun delete(profile: Profile)
}
