package io.github.itsretropup.boomdroid.library.db

import androidx.room.TypeConverter

/**
 * Room can store numbers, text and a few other simple types. For anything else we give it
 * a pair of functions: one to turn the value into a simple type, one to turn it back.
 * Room calls these by itself whenever it reads or writes a column of that type.
 */
class Converters {
    /** [7, 3] becomes "7,3". An empty list becomes "". */
    @TypeConverter
    fun idsToText(ids: List<Long>): String = ids.joinToString(",")

    /** "7,3" becomes [7, 3]. Anything that isn't a number is skipped, rather than crashing. */
    @TypeConverter
    fun textToIds(text: String): List<Long> =
        text.split(',').mapNotNull { it.trim().toLongOrNull() }
}
