package me.spica27.spicamusic.feature.transfer.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import me.spica27.spicamusic.storage.impl.db.AppDatabase
import me.spica27.spicamusic.storage.impl.repository.LyricRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LyricsPersistenceInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun suppressionSurvivesReopenAndAutomaticWritesCannotUnlockIt() =
        runBlocking(Dispatchers.IO) {
            val name = "lyric-suppression-${UUID.randomUUID()}.db"
            try {
                val db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
                val repo = LyricRepositoryImpl(db.lyricDao())
                repo.saveLyrics(
                    1,
                    "snapshot",
                    sourceName = "local",
                    delay = -200,
                    sourceType = "LOCAL_FILE",
                    isManual = true,
                    sourceUri = "content://lyrics",
                )
                val original = repo.getLyrics(1)!!
                repo.suppressLyrics(1)
                repo.saveLyrics(1, "late automatic", sourceName = "online", delay = 0, sourceType = "ONLINE", isManual = false)
                assertEquals(original.copy(lyricsSuppressed = true), repo.getLyrics(1))
                repo.suppressLyrics(2)
                db.close()

                val reopened = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
                try {
                    val restored = LyricRepositoryImpl(reopened.lyricDao())
                    assertEquals(original.copy(lyricsSuppressed = true), restored.getLyrics(1))
                    assertTrue(restored.getLyrics(2)!!.lyricsSuppressed)
                    assertEquals("", restored.getLyrics(2)!!.lyrics)
                    restored.saveLyrics(1, "new choice", sourceName = "online", delay = -200, sourceType = "ONLINE", isManual = true)
                    assertFalse(restored.getLyrics(1)!!.lyricsSuppressed)
                    assertEquals("new choice", restored.getLyrics(1)!!.lyrics)
                } finally {
                    reopened.close()
                }
            } finally {
                context.deleteDatabase(name)
            }
        }
}
