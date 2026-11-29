package me.spica27.spicamusic.storage.impl.entity

import androidx.room.Entity
import androidx.room.Index

/** 按日、歌曲和源音质汇总，保留期独立于原始播放明细。 */
@Entity(
    tableName = "ListeningDailyStat",
    primaryKeys = ["day", "mediaId", "format"],
    indices = [Index("mediaId")],
)
data class ListeningDailyStatEntity(
    val day: Long,
    val mediaId: Long,
    // 空串是未保存快照的旧记录；新记录的未知规格也会保存为 JSON。
    val format: String,
    val playedDuration: Long,
    val playCount: Long,
)
