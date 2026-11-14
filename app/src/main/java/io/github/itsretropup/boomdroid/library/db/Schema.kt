package io.github.itsretropup.boomdroid.library.db

/**
 * Hand-written SQL for database upgrades (migrations), kept apart from the Room classes
 * so a plain unit test can check it (see ProfileSchemaTest).
 */
object Schema {
    /**
     * Creates the profiles table, exactly as Room expects it for [Profile]. Room checks this
     * when it opens the database, and refuses to start if a column's name, type or "NOT NULL"
     * is different, so it must match the entity precisely:
     *   Long with autoGenerate -> INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
     *   String, enum, and List<Long> (stored as text by Converters) -> TEXT NOT NULL
     *   Long -> INTEGER NOT NULL
     */
    const val CREATE_PROFILES =
        "CREATE TABLE IF NOT EXISTS `profiles` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`game` TEXT NOT NULL, " +
            "`modIds` TEXT NOT NULL, " +
            "`createdAt` INTEGER NOT NULL)"

    /**
     * Version 3 adds the profile's chosen engine. ALTER TABLE ... ADD COLUMN adds a column to
     * every existing row. It's plain TEXT with no NOT NULL, because [Profile.engine] can be null
     * ("Automatic"), and that's what old profiles get.
     */
    const val ADD_PROFILE_ENGINE = "ALTER TABLE `profiles` ADD COLUMN `engine` TEXT"
}
