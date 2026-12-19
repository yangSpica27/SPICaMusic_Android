package me.spica27.spicamusic.storage.impl.repository

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.PlayHistory
import me.spica27.spicamusic.common.entity.PlayStats
import me.spica27.spicamusic.common.entity.TopSong
import me.spica27.spicamusic.common.entity.audioCodecFromMimeType
import me.spica27.spicamusic.common.entity.getQualityType
import me.spica27.spicamusic.common.entity.isLossless
import me.spica27.spicamusic.storage.api.IPlayHistoryRepository
import me.spica27.spicamusic.storage.api.ListeningComparison
import me.spica27.spicamusic.storage.api.ListeningDateRange
import me.spica27.spicamusic.storage.api.ListeningDay
import me.spica27.spicamusic.storage.api.ListeningFormat
import me.spica27.spicamusic.storage.api.ListeningRank
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.storage.impl.dao.PlayHistoryDao
import me.spica27.spicamusic.storage.impl.db.AppDatabase
import me.spica27.spicamusic.storage.impl.entity.PlayHistoryEntity
import me.spica27.spicamusic.storage.impl.mapper.toCommon
import me.spica27.spicamusic.storage.impl.mapper.toEntity
import timber.log.Timber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class PlayHistoryRepositoryImpl(
    private val playHistoryDao: PlayHistoryDao,
    private val appDatabase: AppDatabase,
) : IPlayHistoryRepository {

    companion object {

        /** 原始明细保留天数（覆盖 YEAR 区间；与行数上限取先到者裁剪）。 */
        private const val RETENTION_DAYS = 365L

        /** 原始明细保留的最大行数（与时间窗取先到者裁剪）。约 15–20MB 上限。 */
        private const val RETENTION_MAX_ROWS = 50_000

        private const val DAY_MS = 24L * 60L * 60L * 1000L
        private const val LISTENING_TOP_LIMIT = 10
    }
    override fun getAllPlayHistoryFlow(): Flow<List<PlayHistory>> = flow {
        emit(withContext(Dispatchers.IO) {
            playHistoryDao.getAll().map { it.toCommon() }
        })
    }

    override fun getRecentPlayHistoryFlow(limit: Int): Flow<List<PlayHistory>> = flow {
        emit(withContext(Dispatchers.IO) {
            playHistoryDao.getRecent(limit).map { it.toCommon() }
        })
    }

    override suspend fun addPlayHistory(songId: Long) = withContext(Dispatchers.IO) {
        recordEvent(
            PlayHistoryEntity(
                mediaId = songId,
                time = System.currentTimeMillis(),
            ),
            AudioSourceFormat(),
        )
    }

    override suspend fun addPlayHistory(item: PlayHistory, audioFormat: AudioSourceFormat) = withContext(Dispatchers.IO) {
        recordEvent(item.toEntity(), audioFormat)
    }

    override fun insertPlayHistory(item: PlayHistory) {
        recordEvent(item.toEntity(), AudioSourceFormat())
    }

    private fun recordEvent(event: PlayHistoryEntity, audioFormat: AudioSourceFormat) {
        val day = Instant.ofEpochMilli(event.time).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        playHistoryDao.recordEvent(event, day, Json.encodeToString(audioFormat))
    }

    override suspend fun clearPlayHistory() = withContext(Dispatchers.IO) {
        playHistoryDao.clearHistory()
    }

    override suspend fun deletePlayHistory(songId: Long) = withContext(Dispatchers.IO) {
        playHistoryDao.deleteHistoryForSong(songId)
    }

    override suspend fun pruneHistory() = withContext(Dispatchers.IO) {
        // 时间窗与行数上限取先到者：两条各删一次，联合效果 = 只留“既在窗内又在最近 N 条”内的明细。
        // 只裁剪原始明细，SongPlayStat 全时段累计不受影响。
        val cutoff = System.currentTimeMillis() - RETENTION_DAYS * DAY_MS
        val byTime = playHistoryDao.pruneByTime(cutoff)
        val byCount = playHistoryDao.pruneByCount(RETENTION_MAX_ROWS)
        if (byTime + byCount > 0) {
            // 回收空闲页（auto_vacuum=INCREMENTAL 的库有效；NONE 的库为无操作，空闲页仍会被后续插入复用）
            runCatching {
                appDatabase.openHelper.writableDatabase.execSQL("PRAGMA incremental_vacuum")
            }.onFailure { Timber.w(it, "incremental_vacuum failed") }
        }
    }

    override suspend fun getWeeklyStats(): PlayStats = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val from = today.minusDays((today.dayOfWeek.value - 1).toLong())
        getDailyTotals(ListeningDateRange(from.toEpochDay(), today.toEpochDay() + 1))
    }

    override suspend fun getAllTimeStats(): PlayStats = withContext(Dispatchers.IO) {
        readAllTimeStats()
    }

    private fun readAllTimeStats(): PlayStats {
        // 全时段统计读汇总表：不再全表扫描 PlayHistory，成本 = 曲库大小
        val totalDuration = playHistoryDao.statTotalPlayedDuration() ?: 0L
        val playCount = playHistoryDao.statTotalPlayEvents()
        val uniqueSongs = playHistoryDao.statDistinctMedia()
        return PlayStats(totalDuration, playCount, uniqueSongs)
    }

    override suspend fun getTopSongsByDuration(limit: Int): List<TopSong> = withContext(Dispatchers.IO) {
        playHistoryDao.statTopSongs(limit).map { TopSong(it.mediaId, it.totalDuration, it.playCount) }
    }

    override suspend fun getTopSongsByDurationInRange(from: Long, to: Long, limit: Int): List<TopSong> = withContext(Dispatchers.IO) {
        playHistoryDao.topSongsRange(from, to, limit).map { TopSong(it.mediaId, it.totalDuration, it.playCount) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeListeningStats(
        range: ListeningDateRange,
        allTime: Boolean,
        currentComparison: ListeningDateRange?,
        previousComparison: ListeningDateRange?,
        sortByCount: Flow<Boolean>,
    ): Flow<ListeningStats> =
        appDatabase.invalidationTracker.createFlow(
            "ListeningDailyStat", "SongPlayStat", "Song", "SongArtist", "Artist", "Album", "AlbumArtist",
        ).flatMapLatest {
            // 缓存只属于本次订阅的当前周期，任一相关表变化时丢弃两个排序结果。
            val rankings = mutableMapOf<Boolean, ListeningStats>()
            sortByCount.distinctUntilChanged().map { byCount ->
                rankings[byCount] ?: appDatabase.withTransaction {
                    val summary = rankings.values.firstOrNull()
                        ?: readListeningSummary(range, allTime, currentComparison, previousComparison)
                    readRankings(summary, range, allTime, byCount)
                }.also { rankings[byCount] = it }
            }
        }

    private fun readListeningSummary(
        range: ListeningDateRange,
        allTime: Boolean,
        currentComparison: ListeningDateRange?,
        previousComparison: ListeningDateRange?,
    ): ListeningStats {
        val coverage = playHistoryDao.getDailyCoverage()
        val lifetime = readAllTimeStats()
        val incomplete = coverage.playCount < lifetime.playEventCount
        val comparison =
            if (currentComparison != null && previousComparison != null &&
                (!incomplete || (coverage.earliestDay != null && previousComparison.fromDay > coverage.earliestDay))
            ) {
                ListeningComparison(
                    currentDuration = getDailyTotals(currentComparison).totalPlayedDuration,
                    previousDuration = getDailyTotals(previousComparison).totalPlayedDuration,
                )
            } else {
                null
            }
        val (from, until) = range
        val decoded = mutableMapOf<String, AudioSourceFormat>()
        val formats = mutableMapOf<Pair<AudioSourceFormat, Boolean>, Long>()
        val lossless = mutableMapOf<Long, Long>()
        for (row in playHistoryDao.getFormatDurations(from, until)) {
            val format = row.audioFormat(decoded)
            val key = format to (row.format.isEmpty() && row.mimeType != null)
            formats[key] = (formats[key] ?: 0L) + row.playedDuration
            if (format.getQualityType().isLossless()) {
                lossless[row.day] = (lossless[row.day] ?: 0L) + row.playedDuration
            }
        }
        return ListeningStats(
            totals = if (allTime) lifetime else getDailyTotals(range),
            days = playHistoryDao.getDayDurations(from, until).map { ListeningDay(it.day, it.playedDuration, lossless[it.day] ?: 0L) },
            topSongs = emptyList(),
            formats = formats.map { (key, duration) -> ListeningFormat(key.first, duration, key.second) },
            comparison = comparison,
            earliestAvailableDay = coverage.earliestDay,
            hasIncompleteHistory = incomplete,
        )
    }

    private fun readRankings(
        summary: ListeningStats,
        range: ListeningDateRange,
        allTime: Boolean,
        byCount: Boolean,
    ): ListeningStats {
        val (from, until) = range
        val topSongs = playHistoryDao.rankedSongs(from, until, allTime, byCount, LISTENING_TOP_LIMIT)
        val artists = playHistoryDao.rankedArtists(from, until, allTime, byCount, LISTENING_TOP_LIMIT)
        val albums = playHistoryDao.rankedAlbums(from, until, allTime, byCount, LISTENING_TOP_LIMIT)
        return summary.copy(
            rankedByCount = byCount,
            topSongs = topSongs.map { TopSong(it.mediaId, it.totalDuration, it.playCount) },
            topArtists = artists.map { row ->
                val artist = Artist(row.groupId, row.name, row.libraryTracks, row.mediaId)
                ListeningRank(artist, row.tracksHeard, row.totalDuration, row.playCount)
            },
            topAlbums = albums.map { row ->
                val album = Album(row.groupId, row.name, row.artist, row.year, row.libraryTracks, row.mediaId)
                ListeningRank(album, row.tracksHeard, row.totalDuration, row.playCount)
            },
        )
    }

    private fun getDailyTotals(range: ListeningDateRange): PlayStats {
        val totals = playHistoryDao.getDailyTotals(range.fromDay, range.untilDay)
        return PlayStats(totals.totalDuration, totals.playCount, totals.uniqueSongs)
    }

    private fun PlayHistoryDao.FormatDuration.audioFormat(decoded: MutableMap<String, AudioSourceFormat>): AudioSourceFormat =
        if (format.isEmpty()) {
            AudioSourceFormat(audioCodecFromMimeType(mimeType), sampleRate ?: 0, bitDepth ?: 0, channels ?: 0, bitRate ?: 0)
        } else {
            decoded.getOrPut(format) { Json.decodeFromString<AudioSourceFormat>(format) }
        }
}
