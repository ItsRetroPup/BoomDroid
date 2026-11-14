package io.github.itsretropup.boomdroid.library.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks that the migration's hand-written CREATE TABLE ([Schema.CREATE_PROFILES]) is exactly
 * what Room expects. If they differ, Room refuses to open an upgraded database and the app
 * crashes for everyone updating from milestone 4, so this is worth a test.
 *
 * When the app is built, Room writes its own description of every table to
 * app/schemas/<database class>/<version>.json, including the SQL it would use to create each
 * one. Unit tests run with the app module folder as their working folder, so the file is
 * found at "schemas/...". We pick out the profiles table's SQL and compare.
 */
class ProfileSchemaTest {

    @Test fun migrationMatchesRoom() {
        val file = File("schemas/io.github.itsretropup.boomdroid.library.db.LibraryDatabase/2.json")
        assertTrue("Room's schema file is missing: build the app first", file.exists())
        val json = file.readText()

        // In the file, the profiles table's entry has "tableName": "profiles" followed by
        // "createSql": "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (...)".
        // A small regular expression finds that SQL without needing a JSON library.
        val pattern = Regex(""""tableName":\s*"profiles",\s*"createSql":\s*"([^"]+)"""")
        val roomSql = pattern.find(json)?.groupValues?.get(1)
            ?: error("No profiles table in ${file.path}")
        val expected = roomSql.replace("\${TABLE_NAME}", "profiles")

        assertEquals(expected, Schema.CREATE_PROFILES)
    }
}
