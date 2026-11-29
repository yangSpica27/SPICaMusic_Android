package me.spica27.spicamusic.storage.impl.repository

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.PlayHistory
import me.spica27.spicamusic.common.entity.PlayStats
import me.spica27.spicamusic.common.entity.TopSong
import me.spica27.spicamusic.common.entity.audioCodecFromMimeType
import me.spica27.spicamusic.storage.api.IPlayHistoryRepository
import me.spica27.spicamusic.storage.api.ListeningComparison
import me.spica27.spicamusic.storage.api.ListeningDateRange
import me.spica27.spicamusic.storage.api.ListeningDay
import me.spica27.spicamusic.storage.api.ListeningFormat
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
        private const val LISTENING_TOP_LIMIT = 5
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

    override fun observeListeningStats(
        range: ListeningDateRange,
        allTime: Boolean,
        currentComparison: ListeningDateRange?,
        previousComparison: ListeningDateRange?,
    ): Flow<ListeningStats> =
        appDatabase.invalidationTracker.createFlow("ListeningDailyStat", "SongPlayStat", "Song").map {
            appDatabase.withTransaction {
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
                val topSongs =
                    if (allTime) {
                        playHistoryDao.statTopSongs(LISTENING_TOP_LIMIT)
                    } else {
                        playHistoryDao.getDailyTopSongs(range.fromDay, range.untilDay, LISTENING_TOP_LIMIT)
                    }
                ListeningStats(
                    totals = if (allTime) lifetime else getDailyTotals(range),
                    days = playHistoryDao.getDayDurations(range.fromDay, range.untilDay).map { ListeningDay(it.day, it.playedDuration) },
                    topSongs = topSongs.map { TopSong(it.mediaId, it.totalDuration, it.playCount) },
                    formats = playHistoryDao.getFormatDurations(range.fromDay, range.untilDay).map { it.toListeningFormat() },
                    comparison = comparison,
                    earliestAvailableDay = coverage.earliestDay,
                    hasIncompleteHistory = incomplete,
                )
            }
        }

    private fun getDailyTotals(range: ListeningDateRange): PlayStats {
        val totals = playHistoryDao.getDailyTotals(range.fromDay, range.untilDay)
        return PlayStats(totals.totalDuration, totals.playCount, totals.uniqueSongs)
    }

    private fun PlayHistoryDao.FormatDuration.toListeningFormat(): ListeningFormat {
        val audioFormat =
            if (format.isEmpty()) {
                AudioSourceFormat(audioCodecFromMimeType(mimeType), sampleRate ?: 0, bitDepth ?: 0, channels ?: 0, bitRate ?: 0)
            } else {
                Json.decodeFromString<AudioSourceFormat>(format)
            }
        return ListeningFormat(audioFormat, playedDuration, estimated = format.isEmpty() && mimeType != null)
    }
}
