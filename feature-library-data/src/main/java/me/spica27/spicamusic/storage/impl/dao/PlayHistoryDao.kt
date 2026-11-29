package me.spica27.spicamusic.storage.impl.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import me.spica27.spicamusic.storage.impl.entity.ListeningDailyStatEntity
import me.spica27.spicamusic.storage.impl.entity.PlayHistoryEntity

@Dao
interface PlayHistoryDao {
    @Insert
    fun insert(playHistory: PlayHistoryEntity)

    // ── 写入：插事件 + 增量维护汇总表（同一事务，避免崩溃后明细与汇总不一致）──────────
    // 用 INSERT OR IGNORE + UPDATE 两句实现累加，而非 UPSERT——
    // minSdk 29 的 SQLite 3.22 不支持 ON CONFLICT DO UPDATE（需 3.24 / API 30）。
    @Transaction
    fun recordEvent(playHistory: PlayHistoryEntity, day: Long, format: String) {
        insert(playHistory)
        val completed = if (playHistory.isCompleted) 1L else 0L
        // 首次出现：建一条零值行，firstPlayedTime 锁定为本次时间
        insertStatIfAbsent(playHistory.mediaId, playHistory.time)
        // 累加（firstPlayedTime 不动）
        incrementStat(
            mediaId = playHistory.mediaId,
            played = playHistory.playedDuration,
            completed = completed,
            now = playHistory.time,
        )
        val dailyStat = ListeningDailyStatEntity(day, playHistory.mediaId, format, playHistory.playedDuration, 1L)
        if (insertDailyStat(dailyStat) == -1L) {
            incrementDailyStat(day, playHistory.mediaId, format, playHistory.playedDuration)
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertDailyStat(stat: ListeningDailyStatEntity): Long

    @Query(
        """
        UPDATE ListeningDailyStat SET playedDuration = playedDuration + :played, playCount = playCount + 1
        WHERE day = :day AND mediaId = :mediaId AND format = :format
        """,
    )
    fun incrementDailyStat(day: Long, mediaId: Long, format: String, played: Long)

    @Query(
        """
        INSERT OR IGNORE INTO SongPlayStat
            (mediaId, playCount, totalPlayedDuration, completedCount, lastPlayedTime, firstPlayedTime)
        VALUES (:mediaId, 0, 0, 0, :now, :now)
        """,
    )
    fun insertStatIfAbsent(mediaId: Long, now: Long)

    @Query(
        """
        UPDATE SongPlayStat SET
            playCount = playCount + 1,
            totalPlayedDuration = totalPlayedDuration + :played,
            completedCount = completedCount + :completed,
            lastPlayedTime = :now
        WHERE mediaId = :mediaId
        """,
    )
    fun incrementStat(mediaId: Long, played: Long, completed: Long, now: Long)

    // ── 保留窗裁剪（只删原始明细，绝不动汇总表）────────────────────────────────────
    @Query("DELETE FROM PlayHistory WHERE time < :cutoff")
    fun pruneByTime(cutoff: Long): Int

    @Query(
        "DELETE FROM PlayHistory WHERE id NOT IN " +
            "(SELECT id FROM PlayHistory ORDER BY time DESC LIMIT :keep)",
    )
    fun pruneByCount(keep: Int): Int

    // ── 删除操作同步汇总表 ─────────────────────────────────────────────────────────
    @Query("DELETE FROM SongPlayStat WHERE mediaId = :mediaId")
    fun deleteStatByMediaId(mediaId: Long)

    @Query("DELETE FROM SongPlayStat")
    fun deleteAllStat()

    @Query("DELETE FROM ListeningDailyStat WHERE mediaId = :mediaId")
    fun deleteDailyStatByMediaId(mediaId: Long)

    @Query("DELETE FROM ListeningDailyStat")
    fun deleteAllDailyStats()

    @Transaction
    fun deleteHistoryForSong(mediaId: Long) {
        deleteByMediaId(mediaId)
        deleteStatByMediaId(mediaId)
        deleteDailyStatByMediaId(mediaId)
    }

    @Transaction
    fun clearHistory() {
        deleteAll()
        deleteAllStat()
        deleteAllDailyStats()
    }

    data class DailyCoverage(val earliestDay: Long?, val playCount: Long)

    @Query("SELECT MIN(day) AS earliestDay, COALESCE(SUM(playCount), 0) AS playCount FROM ListeningDailyStat")
    fun getDailyCoverage(): DailyCoverage

    data class DailyTotals(val totalDuration: Long, val playCount: Long, val uniqueSongs: Long)

    @Query(
        """
        SELECT COALESCE(SUM(playedDuration), 0) AS totalDuration,
               COALESCE(SUM(playCount), 0) AS playCount, COUNT(DISTINCT mediaId) AS uniqueSongs
        FROM ListeningDailyStat WHERE day >= :from AND day < :until
        """,
    )
    fun getDailyTotals(from: Long, until: Long): DailyTotals

    data class DayDuration(val day: Long, val playedDuration: Long)

    @Query(
        """
        SELECT day, SUM(playedDuration) AS playedDuration FROM ListeningDailyStat
        WHERE day >= :from AND day < :until GROUP BY day ORDER BY day
        """,
    )
    fun getDayDurations(from: Long, until: Long): List<DayDuration>

    @Query(
        """
        SELECT mediaId, SUM(playedDuration) AS totalDuration, SUM(playCount) AS playCount
        FROM ListeningDailyStat WHERE day >= :from AND day < :until
        GROUP BY mediaId ORDER BY totalDuration DESC, playCount DESC, mediaId LIMIT :limit
        """,
    )
    fun getDailyTopSongs(from: Long, until: Long, limit: Int): List<TopSongEntity>

    data class FormatDuration(
        val format: String,
        val mimeType: String?,
        val sampleRate: Int?,
        val bitDepth: Int?,
        val channels: Int?,
        val bitRate: Int?,
        val playedDuration: Long,
    )

    @Query(
        """
        SELECT d.format, s.mimeType, s.sampleRate, s.digit AS bitDepth, s.channels, s.bitRate,
               SUM(d.playedDuration) AS playedDuration
        FROM ListeningDailyStat AS d LEFT JOIN Song AS s ON d.format = '' AND s.mediaStoreId = d.mediaId
        WHERE d.day >= :from AND d.day < :until AND d.playedDuration > 0
        GROUP BY d.format, s.mimeType, s.sampleRate, s.digit, s.channels, s.bitRate
        """,
    )
    fun getFormatDurations(from: Long, until: Long): List<FormatDuration>

    // ── 全时段聚合改读汇总表（成本 = 曲库大小，不随历史累计增长）─────────────────────
    @Query("SELECT SUM(totalPlayedDuration) FROM SongPlayStat")
    fun statTotalPlayedDuration(): Long?

    @Query("SELECT COALESCE(SUM(playCount), 0) FROM SongPlayStat")
    fun statTotalPlayEvents(): Long

    @Query("SELECT COUNT(*) FROM SongPlayStat")
    fun statDistinctMedia(): Long

    @Query(
        "SELECT mediaId as mediaId, totalPlayedDuration as totalDuration, playCount as playCount " +
            "FROM SongPlayStat ORDER BY totalDuration DESC LIMIT :limit",
    )
    fun statTopSongs(limit: Int): List<TopSongEntity>

    @Delete
    fun delete(playHistory: PlayHistoryEntity)

    @Query("SELECT * FROM PlayHistory WHERE mediaId == :mediaId")
    fun getPlayHistory(mediaId: Long): List<PlayHistoryEntity>

    @Query("SELECT COUNT(*) FROM PlayHistory WHERE mediaId == :mediaId")
    fun getPlayCount(mediaId: Long): Long

    @Query("SELECT * FROM PlayHistory WHERE mediaId == :mediaId ORDER BY time DESC LIMIT 1,1")
    fun getLasePlayHistory(mediaId: Long): PlayHistoryEntity?

    @Query("DELETE FROM PlayHistory WHERE mediaId = :mediaId")
    fun deleteByMediaId(mediaId: Long)

    @Query("DELETE FROM PlayHistory")
    fun deleteAll()

    @Query("SELECT * FROM PlayHistory ORDER BY time DESC")
    fun getAll(): List<PlayHistoryEntity>

    @Query("SELECT * FROM PlayHistory ORDER BY time DESC LIMIT :limit")
    fun getRecent(limit: Int): List<PlayHistoryEntity>

    @Query("SELECT SUM(playedDuration) FROM PlayHistory")
    fun totalPlayedDuration(): Long?

    @Query("SELECT COUNT(*) FROM PlayHistory")
    fun totalPlayEvents(): Long

    @Query("SELECT COUNT(DISTINCT mediaId) FROM PlayHistory")
    fun totalDistinctMedia(): Long

    data class TopSongEntity(val mediaId: Long, val totalDuration: Long, val playCount: Long)

    @Query("SELECT mediaId as mediaId, SUM(playedDuration) as totalDuration, COUNT(*) as playCount FROM PlayHistory WHERE time BETWEEN :from AND :to GROUP BY mediaId ORDER BY totalDuration DESC LIMIT :limit")
    fun topSongsRange(from: Long, to: Long, limit: Int): List<TopSongEntity>

    @Query("SELECT mediaId as mediaId, SUM(playedDuration) as totalDuration, COUNT(*) as playCount FROM PlayHistory GROUP BY mediaId ORDER BY totalDuration DESC LIMIT :limit")
    fun topSongsAllTime(limit: Int): List<TopSongEntity>
}
