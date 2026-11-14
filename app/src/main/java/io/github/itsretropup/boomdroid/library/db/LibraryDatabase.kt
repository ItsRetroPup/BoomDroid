package io.github.itsretropup.boomdroid.library.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The database file itself (library.db in the app's private storage).
 *
 * `version = 2`: milestone 5 added the profiles table. Phones that already have a version 1
 * database (everyone who used milestone 4) are upgraded by [MIGRATION_1_2], so nobody loses
 * their imported files.
 * `exportSchema = true`: when the app is built, Room writes a JSON description of the tables
 * to app/schemas/. It's a record of each version, and our unit test uses it to check the
 * migration's SQL.
 * `@TypeConverters`: tells Room where to find [Converters], for the profile's list of mods.
 */
@Database(entities = [GameFile::class, Profile::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class LibraryDatabase : RoomDatabase() {

    abstract fun gameFiles(): GameFileDao
    abstract fun profiles(): ProfileDao

    companion object {
        /**
         * Version 1 -> 2: add the profiles table. The game_files table is left as it is.
         * Room runs this once, the first time the new app opens an old database.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(Schema.CREATE_PROFILES)
            }
        }

        // Opening a database is slow, so the whole app shares one instance.
        // @Volatile makes every thread see the newest value of `instance` immediately.
        @Volatile
        private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                // Check again inside the lock: another thread may have created it meanwhile.
                instance ?: Room.databaseBuilder(
                    context.applicationContext, LibraryDatabase::class.java, "library.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
