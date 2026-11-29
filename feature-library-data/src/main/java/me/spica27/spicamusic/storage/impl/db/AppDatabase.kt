package me.spica27.spicamusic.storage.impl.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import me.spica27.spicamusic.storage.impl.dao.AlbumDao
import me.spica27.spicamusic.storage.impl.dao.ArtistDao
import me.spica27.spicamusic.storage.impl.dao.ExtraInfoDao
import me.spica27.spicamusic.storage.impl.dao.LibraryDao
import me.spica27.spicamusic.storage.impl.dao.PlayHistoryDao
import me.spica27.spicamusic.storage.impl.dao.PlaylistDao
import me.spica27.spicamusic.storage.impl.dao.ScanFolderDao
import me.spica27.spicamusic.storage.impl.dao.SongDao
import me.spica27.spicamusic.storage.impl.dao.TransferDao
import me.spica27.spicamusic.storage.impl.entity.AlbumArtistEntity
import me.spica27.spicamusic.storage.impl.entity.AlbumEntity
import me.spica27.spicamusic.storage.impl.entity.ArtistEntity
import me.spica27.spicamusic.storage.impl.entity.ExtraInfoEntity
import me.spica27.spicamusic.storage.impl.entity.LegacySongCarryOverEntity
import me.spica27.spicamusic.storage.impl.entity.LibraryStateEntity
import me.spica27.spicamusic.storage.impl.entity.ListeningDailyStatEntity
import me.spica27.spicamusic.storage.impl.entity.PlayHistoryEntity
import me.spica27.spicamusic.storage.impl.entity.PlaylistEntity
import me.spica27.spicamusic.storage.impl.entity.PlaylistSongCrossRefEntity
import me.spica27.spicamusic.storage.impl.entity.ScanFolderEntity
import me.spica27.spicamusic.storage.impl.entity.SongArtistEntity
import me.spica27.spicamusic.storage.impl.entity.SongEntity
import me.spica27.spicamusic.storage.impl.entity.SongPlayStatEntity
import me.spica27.spicamusic.storage.impl.entity.TransferIdentityEntity
import me.spica27.spicamusic.storage.impl.entity.TransferReceiptEntity

@Database(
    entities = [
        SongEntity::class, PlaylistEntity::class, PlaylistSongCrossRefEntity::class,
        ExtraInfoEntity::class, PlayHistoryEntity::class, AlbumEntity::class,
        ScanFolderEntity::class, SongPlayStatEntity::class,
        TransferIdentityEntity::class, TransferReceiptEntity::class,
        ArtistEntity::class, SongArtistEntity::class, AlbumArtistEntity::class,
        LibraryStateEntity::class, LegacySongCarryOverEntity::class,
        ListeningDailyStatEntity::class,
    ],
    version = 24,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun lyricDao(): ExtraInfoDao

    abstract fun playHistoryDao(): PlayHistoryDao

    abstract fun albumDao(): AlbumDao

    abstract fun artistDao(): ArtistDao

    abstract fun libraryDao(): LibraryDao

    abstract fun scanFolderDao(): ScanFolderDao

    abstract fun transferDao(): TransferDao

    companion object {
        /** v23 → v24: 从留存明细回填按日统计。已裁剪明细的累计仍由 SongPlayStat 提供。 */
        val MIGRATION_23_24 =
            object : Migration(23, 24) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `ListeningDailyStat` (
                            `day` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `format` TEXT NOT NULL,
                            `playedDuration` INTEGER NOT NULL, `playCount` INTEGER NOT NULL,
                            PRIMARY KEY(`day`, `mediaId`, `format`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_ListeningDailyStat_mediaId` ON `ListeningDailyStat` (`mediaId`)")
                    // 旧事件只有结算时间，按迁移时的本地日期归档。
                    db.execSQL(
                        """
                        INSERT INTO ListeningDailyStat (day, mediaId, format, playedDuration, playCount)
                        SELECT CAST(strftime('%s', date(time / 1000, 'unixepoch', 'localtime')) AS INTEGER) / 86400 AS day,
                               mediaId, '', SUM(playedDuration), COUNT(*)
                        FROM PlayHistory GROUP BY day, mediaId
                        """.trimIndent(),
                    )
                }
            }

        /**
         * v22 -> v23: 曲库按 TagLib 标签自建艺人与专辑。
         * 歌曲表与系统专辑缓存直接丢弃，启动后重新扫描；喜欢 / 导入标记按 MediaStore ID 暂存，
         * 重扫入库时回填。歌单、歌词、播放历史、统计按 MediaStore ID 关联，表不动。
         * CREATE 语句与 schemas/23.json 一致，修改 Entity 后须同步。
         */
        val MIGRATION_22_23 =
            object : Migration(22, 23) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `LegacySongCarryOver` (`mediaStoreId` INTEGER NOT NULL, `isLiked` INTEGER NOT NULL DEFAULT 0, `isImported` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaStoreId`))",
                    )
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO LegacySongCarryOver (mediaStoreId, isLiked, isImported)
                        SELECT s.mediaStoreId, s.`like`,
                               EXISTS (SELECT 1 FROM TransferIdentity AS t
                                       WHERE t.kind = 'imported_track' AND t.localId = s.songId)
                        FROM Song AS s
                        WHERE s.`like` = 1
                           OR EXISTS (SELECT 1 FROM TransferIdentity AS t
                                      WHERE t.kind = 'imported_track' AND t.localId = s.songId)
                        """.trimIndent(),
                    )
                    // 歌曲类传输身份关联旧 songId，随重建失效；歌单身份保留
                    db.execSQL("DELETE FROM TransferIdentity WHERE kind IN ('track', 'imported_track')")
                    db.execSQL("DROP TABLE IF EXISTS `Song`")
                    db.execSQL("DROP TABLE IF EXISTS `AlbumEntity`")

                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `Album` (`albumId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `groupKey` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `sortName` TEXT NOT NULL, `year` INTEGER NOT NULL DEFAULT 0, `isCompilation` INTEGER NOT NULL DEFAULT 0)",
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_Album_groupKey` ON `Album` (`groupKey`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_Album_sortName` ON `Album` (`sortName`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `Song` (`songId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaStoreId` INTEGER NOT NULL, `path` TEXT NOT NULL, `size` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, `dateModified` INTEGER NOT NULL, `displayName` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `artistTags` TEXT NOT NULL DEFAULT '[]', `albumArtistTags` TEXT NOT NULL DEFAULT '[]', `composerTags` TEXT NOT NULL DEFAULT '[]', `lyricistTags` TEXT NOT NULL DEFAULT '[]', `trackNumber` INTEGER NOT NULL DEFAULT 0, `discNumber` INTEGER NOT NULL DEFAULT 0, `year` INTEGER NOT NULL DEFAULT 0, `isCompilation` INTEGER NOT NULL DEFAULT 0, `duration` INTEGER NOT NULL, `sampleRate` INTEGER NOT NULL DEFAULT 0, `bitRate` INTEGER NOT NULL DEFAULT 0, `channels` INTEGER NOT NULL DEFAULT 0, `digit` INTEGER NOT NULL DEFAULT 0, `codec` TEXT NOT NULL, `tagStatus` TEXT NOT NULL, `tagVersion` INTEGER NOT NULL, `albumId` INTEGER, `sortName` TEXT NOT NULL, `like` INTEGER NOT NULL DEFAULT 0, `isIgnore` INTEGER NOT NULL DEFAULT 0, `isImported` INTEGER NOT NULL DEFAULT 0, `sort` INTEGER NOT NULL DEFAULT 0, `waveformData` TEXT, FOREIGN KEY(`albumId`) REFERENCES `Album`(`albumId`) ON UPDATE NO ACTION ON DELETE SET NULL )",
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_Song_mediaStoreId` ON `Song` (`mediaStoreId`)")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_Song_albumId_discNumber_trackNumber` ON `Song` (`albumId`, `discNumber`, `trackNumber`)",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_Song_sortName` ON `Song` (`sortName`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_Song_displayName` ON `Song` (`displayName`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_Song_isIgnore` ON `Song` (`isIgnore`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `Artist` (`artistId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nameKey` TEXT NOT NULL, `name` TEXT NOT NULL, `sortName` TEXT NOT NULL, `kind` TEXT NOT NULL DEFAULT 'NORMAL')",
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_Artist_nameKey` ON `Artist` (`nameKey`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_Artist_sortName` ON `Artist` (`sortName`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `SongArtist` (`songId` INTEGER NOT NULL, `role` TEXT NOT NULL, `artistId` INTEGER NOT NULL, `creditOrder` INTEGER NOT NULL, PRIMARY KEY(`songId`, `role`, `artistId`), FOREIGN KEY(`songId`) REFERENCES `Song`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`artistId`) REFERENCES `Artist`(`artistId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_SongArtist_artistId_role` ON `SongArtist` (`artistId`, `role`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `AlbumArtist` (`albumId` INTEGER NOT NULL, `artistId` INTEGER NOT NULL, `creditOrder` INTEGER NOT NULL, PRIMARY KEY(`albumId`, `artistId`), FOREIGN KEY(`albumId`) REFERENCES `Album`(`albumId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`artistId`) REFERENCES `Artist`(`artistId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_AlbumArtist_artistId` ON `AlbumArtist` (`artistId`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `LibraryState` (`id` INTEGER NOT NULL, `pendingRebuild` INTEGER NOT NULL DEFAULT 0, `indexPolicy` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))",
                    )
                    db.execSQL("INSERT OR REPLACE INTO LibraryState (id, pendingRebuild, indexPolicy) VALUES (1, 1, '')")
                }
            }

        val MIGRATION_21_22 =
            object : Migration(21, 22) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE extra_info ADD COLUMN lyricsSuppressed INTEGER NOT NULL DEFAULT 0")
                }
            }

        val MIGRATION_20_21 =
            object : Migration(20, 21) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS TransferIdentity (kind TEXT NOT NULL, stableId TEXT NOT NULL, localId INTEGER NOT NULL, sourcesJson TEXT NOT NULL, PRIMARY KEY(kind, stableId))",
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_TransferIdentity_kind_localId ON TransferIdentity(kind, localId)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS TransferReceipt (taskId TEXT NOT NULL, archiveId TEXT NOT NULL, songCount INTEGER NOT NULL, playlistCount INTEGER NOT NULL, PRIMARY KEY(taskId))",
                    )
                    db.execSQL("ALTER TABLE extra_info ADD COLUMN restoredSnapshot INTEGER NOT NULL DEFAULT 0")
                }
            }

        /** v5 → v6: Song 表新增 dateModified 列，用于增量扫描 */
        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE Song ADD COLUMN dateModified INTEGER NOT NULL DEFAULT 0")
                }
            }

        /** v9 → v10: 新增 ScanFolder 表，支持额外扫描文件夹和忽略文件夹 */
        val MIGRATION_9_10 =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS ScanFolder (
                            id          INTEGER PRIMARY KEY AUTOINCREMENT,
                            uriString   TEXT    NOT NULL,
                            displayName TEXT    NOT NULL,
                            folderType  INTEGER NOT NULL DEFAULT 0,
                            pathPrefix  TEXT,
                            addedAt     INTEGER NOT NULL DEFAULT 0,
                            isAccessible INTEGER NOT NULL DEFAULT 1
                        )
                        """.trimIndent(),
                    )
                }
            }

        /** v12 → v13: Song 表新增 waveformData 列，存储波形数据 */
        val MIGRATION_12_13 =
            object : Migration(12, 13) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        ALTER TABLE Song ADD COLUMN waveformData TEXT
                        """.trimIndent(),
                    )
                }
            }

        /** v13 -> v14: PlaylistSongCrossRef 新增 sortOrder，用于自定义歌单手动排序 */
        val MIGRATION_13_14 =
            object : Migration(13, 14) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        ALTER TABLE PlaylistSongCrossRef
                        ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0
                        """.trimIndent(),
                    )
                    db.execSQL("UPDATE PlaylistSongCrossRef SET sortOrder = insertTime * 1000000")
                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS index_PlaylistSongCrossRef_playlistId_sortOrder
                        ON PlaylistSongCrossRef(playlistId, sortOrder)
                        """.trimIndent(),
                    )
                }
            }

        /**
         * v14 -> v15: 补链用的空迁移。
         *
         * v15 当初是靠 fallbackToDestructiveMigration 落地的（没有对应的 Migration 对象），
         * 表结构与 v14 实际一致。这里补一个空实现把链条接上，
         * 否则停留在 v14 的设备升级时仍会走破坏性回退、整库被抹掉。
         */
        val MIGRATION_14_15 =
            object : Migration(14, 15) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 无结构变更，仅补全版本链
                }
            }

        /** v15 -> v16: Song 表新增响度归一化字段（EBU R128） */
        val MIGRATION_15_16 =
            object : Migration(15, 16) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 积分响度（LUFS），可空表示尚未测得
                    db.execSQL("ALTER TABLE Song ADD COLUMN integratedLufs REAL")
                    // 采样峰值（线性幅度 0..1），用于提升时限制增益防削波
                    db.execSQL("ALTER TABLE Song ADD COLUMN samplePeak REAL")
                    db.execSQL(
                        "ALTER TABLE Song ADD COLUMN loudnessSource INTEGER NOT NULL DEFAULT 0",
                    )
                }
            }

        /** v16 -> v17: 移除 EBU R128 响度归一化字段，改用纯 AGC 方案 */
        val MIGRATION_16_17 =
            object : Migration(16, 17) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // SQLite 不支持 ALTER TABLE DROP COLUMN（需要 API 30+）
                    // 使用重建表的方式删除响度字段
                    db.execSQL(
                        """
                        CREATE TABLE Song_new (
                            songId INTEGER PRIMARY KEY AUTOINCREMENT,
                            mediaStoreId INTEGER NOT NULL,
                            path TEXT NOT NULL,
                            displayName TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            size INTEGER NOT NULL,
                            `like` INTEGER NOT NULL,
                            duration INTEGER NOT NULL,
                            sort INTEGER NOT NULL,
                            sortName TEXT NOT NULL,
                            mimeType TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            album TEXT NOT NULL,
                            sampleRate INTEGER NOT NULL,
                            bitRate INTEGER NOT NULL,
                            channels INTEGER NOT NULL,
                            digit INTEGER NOT NULL,
                            isIgnore INTEGER NOT NULL,
                            dateModified INTEGER NOT NULL DEFAULT 0,
                            codec TEXT NOT NULL,
                            waveformData TEXT
                        )
                        """.trimIndent(),
                    )

                    // 复制数据（排除响度字段）
                    db.execSQL(
                        """
                        INSERT INTO Song_new
                        SELECT songId, mediaStoreId, path, displayName, artist, size, `like`,
                               duration, sort, sortName, mimeType, albumId, album, sampleRate,
                               bitRate, channels, digit, isIgnore, dateModified, codec, waveformData
                        FROM Song
                        """.trimIndent(),
                    )

                    // 删除旧表
                    db.execSQL("DROP TABLE Song")

                    // 重命名新表
                    db.execSQL("ALTER TABLE Song_new RENAME TO Song")

                    // 重建索引
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_Song_displayName ON Song(displayName)")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_Song_mediaStoreId ON Song(mediaStoreId)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_Song_isIgnore ON Song(isIgnore)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_Song_sortName ON Song(sortName)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_Song_songId ON Song(songId)")
                }
            }

        /**
         * v17 -> v18: 播放历史治理。
         * 1) 删除 PlayHistory 上从不参与查询的 4 个索引（actionType/contextType/sessionId/isCompleted），
         *    降低每次插入的写放大与文件体积。
         * 2) 新增按歌聚合的 SongPlayStat 表，并从存量事件一次性回填，
         *    供“常听/最常播放/全时段统计”读取，使这些聚合不再全表扫描 PlayHistory。
         * 注：不在迁移里 VACUUM（大库会阻塞首次打开）；空闲页由后续插入复用，文件增长自然收敛到平台。
         */
        val MIGRATION_17_18 =
            object : Migration(17, 18) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 1) 删无用索引（名称为 Room 生成规则 index_<表>_<列>）
                    db.execSQL("DROP INDEX IF EXISTS index_PlayHistory_actionType")
                    db.execSQL("DROP INDEX IF EXISTS index_PlayHistory_contextType")
                    db.execSQL("DROP INDEX IF EXISTS index_PlayHistory_sessionId")
                    db.execSQL("DROP INDEX IF EXISTS index_PlayHistory_isCompleted")

                    // 2) 建汇总表
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS SongPlayStat (
                            mediaId             INTEGER NOT NULL PRIMARY KEY,
                            playCount           INTEGER NOT NULL DEFAULT 0,
                            totalPlayedDuration INTEGER NOT NULL DEFAULT 0,
                            completedCount      INTEGER NOT NULL DEFAULT 0,
                            lastPlayedTime      INTEGER NOT NULL DEFAULT 0,
                            firstPlayedTime     INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )

                    // 3) 从存量事件回填（口径与运行时增量维护一致）
                    db.execSQL(
                        """
                        INSERT INTO SongPlayStat
                            (mediaId, playCount, totalPlayedDuration, completedCount, lastPlayedTime, firstPlayedTime)
                        SELECT
                            mediaId,
                            COUNT(*),
                            COALESCE(SUM(playedDuration), 0),
                            SUM(CASE WHEN isCompleted THEN 1 ELSE 0 END),
                            MAX(time),
                            MIN(time)
                        FROM PlayHistory
                        GROUP BY mediaId
                        """.trimIndent(),
                    )
                }
            }

        /** v18 -> v19: Song 表新增 trackNumber 列，存储专辑内曲目序号，用于专辑详情正确排序 */
        val MIGRATION_18_19 =
            object : Migration(18, 19) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE Song ADD COLUMN trackNumber INTEGER NOT NULL DEFAULT 0")
                }
            }

        /**
         * v19 -> v20: 歌词多来源改造。extra_info 增加三列
         */
        val MIGRATION_19_20 =
            object : Migration(19, 20) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE extra_info ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'ONLINE'")
                    db.execSQL("ALTER TABLE extra_info ADD COLUMN isManual INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE extra_info ADD COLUMN sourceUri TEXT NOT NULL DEFAULT ''")
                    // 存量行都来自旧切换面板的显式选择（唯一写入方是用户确认），
                    // 回填 isManual=1 保住用户既有选择，避免升级后被自动优先级改成内嵌。
                    db.execSQL("UPDATE extra_info SET isManual = 1 WHERE lyrics <> ''")
                }
            }
    }
}
