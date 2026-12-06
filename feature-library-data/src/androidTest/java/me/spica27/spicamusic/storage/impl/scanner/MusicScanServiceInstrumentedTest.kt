package me.spica27.spicamusic.storage.impl.scanner

import android.os.Looper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.storage.api.IScanFolderRepository
import me.spica27.spicamusic.storage.api.LibraryAccessGate
import me.spica27.spicamusic.storage.api.ScanFolder
import me.spica27.spicamusic.storage.api.ScanResult
import me.spica27.spicamusic.storage.impl.db.AppDatabase
import me.spica27.spicamusic.storage.impl.repository.ScanFolderRepositoryImpl
import me.spica27.spicamusic.storage.impl.repository.ScanRulesRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicScanServiceInstrumentedTest {
    @Test
    fun scanFromMainRunsInBackgroundAndCanRestartAfterCancellation() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val scanThread = CompletableDeferred<Thread>()
            val scanFolders = ScanFolderRepositoryImpl(database.scanFolderDao())
            val folders = object : IScanFolderRepository by scanFolders {
                override suspend fun getExtraFoldersSync(): List<ScanFolder> {
                    if (scanThread.complete(Thread.currentThread())) awaitCancellation()
                    return emptyList()
                }
            }
            val service = MusicScanService(
                context,
                database,
                folders,
                ScanRulesRepositoryImpl(PreferencesManager(context)),
                LibraryAccessGate(),
            )

            withTimeout(5_000) {
                val scan = launch(Dispatchers.Main) { service.scanExtraFolders() }
                assertNotSame(Looper.getMainLooper().thread, scanThread.await())

                withContext(Dispatchers.Main) {
                    assertTrue(service.isScanning().first())
                    scan.cancel()
                    service.cancelScan()
                }
                scan.join()
                assertFalse(service.isScanning().first())

                val result = withContext(Dispatchers.Main) { service.scanExtraFolders() }
                assertEquals(ScanResult(0, 0, 0, 0), result)
            }
        } finally {
            database.close()
        }
    }
}
