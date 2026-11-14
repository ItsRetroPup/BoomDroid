package io.github.itsretropup.boomdroid.library.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks that the migrations' hand-written SQL builds exactly the table Room expects. If they
 * differ, Room refuses to open an upgraded database and the app crashes for everyone updating,
 * so this is worth a test.
 *
 * The upgrade path is: [Schema.CREATE_PROFILES] (version 2), then [Schema.ADD_PROFILE_ENGINE]
 * (version 3), which adds `engine` TEXT at the end of the column list. So the table after both
 * steps must be Room's version 3 table.
 *
 * When the app is built, Room writes its own description of every table to
 * app/schemas/<database class>/<version>.json, including the SQL it would use to create each
 * one. Unit tests run with the app module folder as their working folder, so the file is
 * found at "schemas/...". We pick out the profiles table's SQL and compare.
 */
class ProfileSchemaTest {

    @Test fun migrationMatchesRoom() {
        val file = File("schemas/io.github.itsretropup.boomdroid.library.db.LibraryDatabase/3.json")
        assertTrue("Room's schema file is missing: build the app first", file.exists())
        val json = file.readText()

        // In the file, the profiles table's entry has "tableName": "profiles" followed by
        // "createSql": "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (...)".
        // A small regular expression finds that SQL without needing a JSON library.
        val pattern = Regex(""""tableName":\s*"profiles",\s*"createSql":\s*"([^"]+)"""")
        val roomSql = pattern.find(json)?.groupValues?.get(1)
            ?: error("No profiles table in ${file.path}")
        val expected = roomSql.replace("\${TABLE_NAME}", "profiles")

        // What our two steps build: the version 2 table, plus the column ALTER TABLE adds.
        val ours = Schema.CREATE_PROFILES.removeSuffix(")") + ", `engine` TEXT)"
        assertEquals(expected, ours)
        assertTrue(Schema.ADD_PROFILE_ENGINE.endsWith("ADD COLUMN `engine` TEXT"))
    }
}
