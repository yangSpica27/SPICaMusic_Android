package me.spica27.spicamusic.player.impl

import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaLibraryService
import androidx.room.Room
import me.spica27.spicamusic.player.impl.utils.PlayerKVUtils
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.storage.impl.db.AppDatabase
import me.spica27.spicamusic.storage.impl.repository.SongRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class SpicaPlayerDurationTest {
    @Test
    fun durationUpdatesWhenQueueIsReplacedAndMediaBecomesReady() {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dependencies =
            module {
                single<ISongRepository> { SongRepositoryImpl(database.songDao()) }
                single { PlayerKVUtils(context) }
            }
        startKoin { modules(dependencies) }
        try {
            val player = SpicaPlayer(context, MediaLibraryService::class.java)
            try {
                val first = MediaItem.Builder()
                    .setMediaId("1")
                    .setMediaMetadata(MediaMetadata.Builder().setDurationMs(120_000L).build())
                    .build()
                val second = MediaItem.Builder().setMediaId("2").build()

                player.onMediaItemTransition(first, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                player.reportDuration(first, 121_000L, Player.EVENT_TIMELINE_CHANGED)
                assertEquals(121_000L, player.currentDuration.value)

                // Re-selecting the same song can replace the queue without a metadata change.
                player.onMediaItemTransition(first, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                player.reportDuration(first, C.TIME_UNSET, Player.EVENT_TIMELINE_CHANGED)
                assertEquals(120_000L, player.currentDuration.value)
                player.reportDuration(first, 121_000L, Player.EVENT_TIMELINE_CHANGED)
                assertEquals(121_000L, player.currentDuration.value)

                player.onMediaItemTransition(second, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
                assertEquals(0L, player.currentDuration.value)
                player.reportDuration(second, 93_000L, Player.EVENT_PLAYBACK_STATE_CHANGED)
                assertEquals(93_000L, player.currentDuration.value)

                player.onMediaItemTransition(first, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
                assertEquals(120_000L, player.currentDuration.value)
                player.reportDuration(first, 121_000L, Player.EVENT_MEDIA_ITEM_TRANSITION)
                assertEquals(121_000L, player.currentDuration.value)
            } finally {
                player.release()
            }
        } finally {
            stopKoin()
            database.close()
        }
    }

    private fun SpicaPlayer.reportDuration(mediaItem: MediaItem, durationMs: Long, event: Int) {
        val media = SimpleBasePlayer.MediaItemData.Builder(mediaItem.mediaId)
            .setMediaItem(mediaItem)
            .setDurationUs(Util.msToUs(durationMs))
            .build()
        val source = object : SimpleBasePlayer(Looper.getMainLooper()) {
            override fun getState(): State = State.Builder().setPlaylist(listOf(media)).build()
        }
        onEvents(source, Player.Events(FlagSet.Builder().add(event).build()))
    }
}
