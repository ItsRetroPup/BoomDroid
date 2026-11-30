package io.github.itsretropup.boomdroid.library

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

/** Checks the scan for Build games over folders laid out like yours, with sparse files of the real sizes. */
class LibraryBuildTest {

    @get:Rule val temp = TemporaryFolder()

    private fun make(path: String, size: Long): File =
        File(temp.root, path).also { it.parentFile!!.mkdirs(); RandomAccessFile(it, "rw").use { raf -> raf.setLength(size) } }

    /** CRCs of the real files, by size, so the scan sees them as genuine releases. */
    private val crc: Map<Long, Long> = mapOf(44356548L to 0xFD3DCFF1L, 8410183L to 0xA8CF80DAL, 9570681L to 0xA8FDDA84L, 27108170L to 0xE3B172F1L, 47536148L to 0x7545319FL)
    private fun scan() = Library.findBuildGames(temp.root) { crc[it.length()] ?: 0L }.map { it.game }

    @Test fun findsYourGamesInTheirFolders() {
        make("Duke3d/DUKE3D.GRP", 44356548)
        make("Duke3d/dukedc.grp", 8410183)
        make("Duke3d/pnp.grp", 13898247)           // a mod: not a game
        make("Blood/BLOOD.RFF", 9570681)
        make("Blood/cryptic.zip", 5)
        make("EXHUMED/STUFF.DAT", 27108170)
        assertEquals(
            listOf(KnownGame.DUKE3D, KnownGame.DUKE_DC, KnownGame.BLOOD, KnownGame.BLOOD_CRYPTIC, KnownGame.EXHUMED),
            scan().sortedBy { it.ordinal },
        )
    }

    @Test fun anAddOnWithoutItsMainGameIsLeftOut() {
        make("Duke addons/dukedc.grp", 8410183)
        assertEquals(emptyList<KnownGame>(), scan())
    }

    @Test fun steamLayoutIsFoundAndDuplicatesCountOnce() {
        make("Shadow Warrior Classic/SW.GRP", 47536148)
        make("Shadow Warrior Classic/classic/SW.GRP", 47536148)
        assertEquals(listOf(KnownGame.SHADOW_WARRIOR), scan())
    }

    @Test fun theNearestCopyOfAGameIsTheOneUsed() {
        make("a/b/c/DUKE3D.GRP", 44356548)
        val near = make("Duke/DUKE3D.GRP", 44356548)
        val found = Library.findBuildGames(temp.root) { 0xFD3DCFF1L }
        assertEquals(near, found.single().file)
    }

    /** Your Steam copy: a top-level SW.GRP Raze doesn't know, and the real 1.2 file in classic/. */
    @Test fun aKnownFileBeatsOneThatOnlyHasTheRightName() {
        make("Shadow Warrior Classic/SW.GRP", 47536148)
        val real = make("Shadow Warrior Classic/classic/Sw.grp", 47536148)
        val found = Library.findBuildGames(temp.root) { if (it.parentFile!!.name == "classic") 0x7545319FL else 0x9080335AL }
        assertEquals(listOf(KnownGame.SHADOW_WARRIOR), found.map { it.game })
        assertEquals(real, found.single().file)
    }
}
