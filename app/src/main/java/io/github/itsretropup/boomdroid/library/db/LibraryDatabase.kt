package io.github.itsretropup.boomdroid.library.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The database file itself (library.db in the app's private storage).
 *
 * `version = 1`: when we change the table in a later milestone, we bump this and tell Room
 * how to update existing databases (a "migration"), so nobody loses their library.
 * `exportSchema = false`: Room can write a JSON description of the tables for reviewing
 * changes; we'll switch that on when we write our first migration.
 */
@Database(entities = [GameFile::class], version = 1, exportSchema = false)
abstract class LibraryDatabase : RoomDatabase() {

    abstract fun gameFiles(): GameFileDao

    companion object {
        // Opening a database is slow, so the whole app shares one instance.
        // @Volatile makes every thread see the newest value of `instance` immediately.
        @Volatile
        private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                // Check again inside the lock: another thread may have created it meanwhile.
                instance ?: Room.databaseBuilder(
                    context.applicationContext, LibraryDatabase::class.java, "library.db",
                ).build().also { instance = it }
            }
    }
}
