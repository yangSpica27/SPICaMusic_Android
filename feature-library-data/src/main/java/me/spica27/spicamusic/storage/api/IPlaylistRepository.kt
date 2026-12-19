package me.spica27.spicamusic.storage.api

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import me.spica27.spicamusic.common.entity.Playlist
import me.spica27.spicamusic.common.entity.PlaylistWithSongs
import me.spica27.spicamusic.common.entity.Song

/**
 * 歌单仓库接口
 * 提供歌单数据的增删改查操作
 */
interface IPlaylistRepository {
    /**
     * 获取所有歌单（分页），按创建时间倒序
     */
    fun getAllPlaylistsPagingFlow(): Flow<PagingData<Playlist>>

    /**
     * 在指定歌单内按关键字过滤歌曲（曲名 / 艺术家），预备用于歌单详情快速搜索
     */
    fun searchSongsByPlaylistId(playlistId: Long, keyword: String): Flow<List<Song>>

    /**
     * 根据歌单ID获取歌曲列表 Flow
     */
    fun getSongsByPlaylistIdFlow(playlistId: Long, keyword: String): Flow<PagingData<Song>>

    /**
     * 根据歌单ID一次性获取完整有序歌曲列表
     */
    suspend fun getSongsByPlaylistIdList(playlistId: Long): List<Song>

    /**
     * 根据歌单ID获取歌单信息 Flow
     */
    fun getPlaylistByIdFlow(playlistId: Long): Flow<Playlist?>

    /**
     * 获取所有歌单 Flow
     */
    fun getAllPlaylistsFlow(): Flow<List<Playlist>>

    /**
     * 获取包含指定歌曲的歌单列表
     */
    fun getPlaylistsHavingSong(mediaId: Long): Flow<List<Playlist>>

    /**
     * 获取不包含指定歌曲的歌单列表
     */
    fun getPlaylistsNotHavingSong(mediaId: Long): Flow<List<Playlist>>

    /**
     * 获取歌单详情（包含歌曲）Flow
     */
    fun getPlaylistWithSongsFlow(playlistId: Long): Flow<PlaylistWithSongs?>

    /**
     * 增加歌单播放次数
     */
    suspend fun incrementPlaylistPlayTime(playlistId: Long)

    /**
     * 创建新歌单
     * @return 新创建的歌单ID
     */
    suspend fun createPlaylist(name: String): Long

    /** 按传入顺序保存仍在曲库且未隐藏的歌曲。没有可用歌曲时返回 null，不创建空歌单。 */
    suspend fun createPlaylistWithSongs(name: String, mediaIds: List<Long>): Long?

    /**
     * 删除歌单
     */
    suspend fun deletePlaylist(id: Long)

    /** 在同一事务中删除歌单及其关联，不删除曲库中的歌曲。 */
    suspend fun deletePlaylists(playlistIds: List<Long>)

    /** 按传入的歌单顺序合并到新歌单，重复歌曲只保留第一次出现的位置。 */
    suspend fun mergePlaylists(playlistIds: List<Long>, name: String): Long

    /**
     * 重命名歌单
     */
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    /**
     * 添加歌曲到歌单
     */
    suspend fun addSongToPlaylist(playlistId: Long, mediaId: Long)

    /**
     * 从歌单中移除歌曲
     */
    suspend fun removeSongFromPlaylist(playlistId: Long, mediaId: Long)

    /**
     * 批量从歌单中移除歌曲（单事务，只触发一次数据失效）
     */
    suspend fun removeSongsFromPlaylist(playlistId: Long, mediaIds: List<Long>)

    /**
     * 批量添加歌曲到歌单
     */
    suspend fun addSongsToPlaylist(playlistId: Long, mediaIds: List<Long>)

    /**
     * 调整歌单内歌曲顺序
     */
    suspend fun reorderPlaylistSong(
        playlistId: Long,
        fromMediaId: Long,
        toMediaId: Long,
        insertAfterTarget: Boolean,
    )

    /**
     * 按传入的完整歌曲 ID 顺序保存歌单排序
     */
    suspend fun reorderPlaylistSongs(playlistId: Long, orderedMediaIds: List<Long>)

    /**
     * 获取歌单组合封面的代表曲 mediaStoreId（Flow）：最近加入的 5 个不同专辑各取一首。
     * 结果列表长度 0–5，调用方根据长度选择渲染策略。
     */
    fun getPlaylistCoverMediaStoreIds(playlistId: Long): Flow<List<Long>>


    /**
     * 获取歌单内歌曲数量 Flow
     */
    fun getSongSizeInPlaylist(playlistId: Long): Flow<Int>

    /**
     * 获取歌单内歌曲数量
     */
    suspend fun getSongSizeInPlaylistOnce(playlistId: Long): Int

    /**
     * 获取歌单内所有歌曲ID Flow
     */
    fun getMediaIdsInPlaylist(playlistId: Long): List<Long>
}
