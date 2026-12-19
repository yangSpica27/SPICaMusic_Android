package me.spica27.spicamusic.storage.api

import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.PlayStats
import me.spica27.spicamusic.common.entity.TopSong

/** 本地自然日区间，使用 LocalDate.toEpochDay()，结束日不包含在内。 */
data class ListeningDateRange(
    val fromDay: Long,
    val untilDay: Long,
)

data class ListeningDay(
    val day: Long,
    val playedDuration: Long,
    val losslessDuration: Long = 0L,
)

data class ListeningRank<T>(
    val item: T,
    val tracksHeard: Int,
    val totalDuration: Long,
    val playCount: Long,
)

data class ListeningFormat(
    val format: AudioSourceFormat,
    val playedDuration: Long,
    val estimated: Boolean,
)

data class ListeningStats(
    val totals: PlayStats,
    val days: List<ListeningDay>,
    val topSongs: List<TopSong>,
    val formats: List<ListeningFormat>,
    val comparison: ListeningComparison?,
    /** 老明细曾被裁剪，首个有记录的日期也可能只保留了一部分。 */
    val earliestAvailableDay: Long?,
    val hasIncompleteHistory: Boolean,
    val topArtists: List<ListeningRank<Artist>> = emptyList(),
    val topAlbums: List<ListeningRank<Album>> = emptyList(),
    val rankedByCount: Boolean = false,
)

data class ListeningComparison(
    val currentDuration: Long,
    val previousDuration: Long,
)
