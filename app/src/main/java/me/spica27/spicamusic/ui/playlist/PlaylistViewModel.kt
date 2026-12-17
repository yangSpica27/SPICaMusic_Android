package me.spica27.spicamusic.ui.playlist

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Playlist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.feature.library.domain.PlaylistUseCases
import me.spica27.spicamusic.feature.library.domain.SongUseCases
import me.spica27.spicamusic.ui.model.PlaylistWithCover
import timber.log.Timber

/** 创建歌单页「顺便选几首」的候选歌曲数量上限 */
private const val CREATOR_CANDIDATE_LIMIT = 30

/** 常听歌曲最多返回 10 首，因此最多读取 40 首即可补齐 30 个不重复候选。 */
private const val CREATOR_CANDIDATE_FETCH_LIMIT = CREATOR_CANDIDATE_LIMIT + 10

/**
 * 歌单页面 ViewModel
 */
@Stable
class PlaylistViewModel(
    private val playlistRepository: PlaylistUseCases,
    private val songRepository: SongUseCases,
) : ViewModel() {
    // 所有歌单列表
    val playlists: StateFlow<List<Playlist>> =
        playlistRepository.getAllPlaylistsFlow().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    /**
     * 创建歌单页的候选歌曲：常听优先，不足 [CREATOR_CANDIDATE_LIMIT] 时用全部歌曲补齐。
     *
     * 只在创建页订阅，`WhileSubscribed` 会在离开页面后自动停掉上游。
     */
    val creatorCandidates: StateFlow<List<Song>> =
        combine(
            songRepository.getOftenListenSong10Flow(),
            songRepository.getAllSongsLimitedFlow(CREATOR_CANDIDATE_FETCH_LIMIT),
        ) { often, all ->
            val ordered = LinkedHashMap<Long, Song>(CREATOR_CANDIDATE_LIMIT)
            (often + all).forEach { song ->
                if (ordered.size >= CREATOR_CANDIDATE_LIMIT) return@forEach
                ordered.putIfAbsent(song.mediaStoreId, song)
            }
            ordered.values.toList()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    // null 表示浏览，空集合表示仍在编辑但已取消全选。
    private val _selection = MutableStateFlow<Set<Long>?>(null)
    val selection = _selection.asStateFlow()
    private val _isUpdating = MutableStateFlow(false)
    val isUpdating = _isUpdating.asStateFlow()
    private val _message = MutableStateFlow<Int?>(null)
    val message = _message.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val playlistsWithCover: StateFlow<List<PlaylistWithCover>?> =
        playlistRepository
            .getAllPlaylistsFlow()
            .distinctUntilChanged()
            .flatMapLatest { playlists ->
                val list = playlists.filter { it.playlistId != null }
                if (list.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(
                        list.map { playlist ->
                            val id = requireNotNull(playlist.playlistId)
                            combine(
                                playlistRepository.getPlaylistCoverMediaStoreIds(id),
                                playlistRepository.getSongSizeInPlaylist(id),
                            ) { albumIds, size ->
                                PlaylistWithCover(playlist, ImmutableList.copyOf(albumIds), size)
                            }
                        },
                    ) { it.toList() }
                }
            }.onEach { items ->
                _selection.value?.let { selected ->
                    _selection.value = if (items.isEmpty()) null else selected.intersect(items.playlistIds())
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null,
            )

    // 是否显示创建歌单对话框
    private val _showCreateDialog = MutableStateFlow(false)
    val showCreateDialog = _showCreateDialog.asStateFlow()

    /**
     * 显示创建歌单对话框
     */
    fun showCreateDialog() {
        _showCreateDialog.value = true
    }

    /**
     * 隐藏创建歌单对话框
     */
    fun hideCreateDialog() {
        _showCreateDialog.value = false
    }

    /**
     * 创建新歌单，并可选地把 [mediaIds] 一次性加进去。
     *
     * 建单与加歌串在同一个协程里：`createPlaylist` 返回新歌单 id 后立刻批量写入，
     * 批量接口是单事务，只触发一次数据失效，列表不会先闪一个空歌单再跳成 N 首。
     */
    fun createPlaylist(
        name: String,
        mediaIds: List<Long> = emptyList(),
    ) {
        if (name.isBlank()) {
            Timber.w("歌单名称不能为空")
            return
        }

        viewModelScope.launch {
            try {
                val playlistId = playlistRepository.createPlaylist(name.trim())
                if (mediaIds.isNotEmpty()) {
                    playlistRepository.addSongsToPlaylist(playlistId, mediaIds)
                }
                Timber.d("创建歌单成功: $name (ID: $playlistId, 歌曲 ${mediaIds.size} 首)")
                hideCreateDialog()
            } catch (e: Exception) {
                Timber.e(e, "创建歌单失败")
            }
        }
    }

    fun toggleSelection(id: Long) {
        val selected = _selection.value.orEmpty()
        _selection.value = if (id in selected) selected - id else selected + id
    }

    fun toggleSelectAll(visible: List<PlaylistWithCover>) {
        val selected = _selection.value ?: return
        val ids = visible.playlistIds()
        _selection.value = if (selected.containsAll(ids)) emptySet() else ids
    }

    fun exitEditMode() {
        _selection.value = null
    }

    private fun List<PlaylistWithCover>.playlistIds(): Set<Long> = mapNotNullTo(mutableSetOf()) { it.playlist.playlistId }

    fun clearMessage() {
        _message.value = null
    }

    fun deletePlaylists(ids: List<Long>) {
        if (ids.isEmpty()) return
        updatePlaylists(R.string.playlists_deleted) { playlistRepository.deletePlaylists(ids) }
    }

    fun renamePlaylist(
        id: Long,
        name: String,
    ): Boolean {
        if (!validateName(name, id)) return false
        updatePlaylists(R.string.playlist_renamed) { playlistRepository.renamePlaylist(id, name.trim()) }
        return true
    }

    fun mergePlaylists(
        ids: List<Long>,
        name: String,
    ): Boolean {
        if (ids.size < 2 || !validateName(name)) return false
        updatePlaylists(R.string.playlists_merged) { playlistRepository.mergePlaylists(ids, name.trim()) }
        return true
    }

    private fun validateName(
        name: String,
        exceptId: Long? = null,
    ): Boolean {
        val trimmed = name.trim()
        val error =
            when {
                trimmed.isEmpty() -> R.string.playlist_name_error_empty
                playlistsWithCover.value.orEmpty().any {
                    it.playlist.playlistId != exceptId && it.playlist.playlistName.equals(trimmed, ignoreCase = true)
                } -> R.string.playlist_name_error_duplicate
                else -> return true
            }
        _message.value = error
        return false
    }

    private fun updatePlaylists(
        successMessage: Int,
        action: suspend () -> Unit,
    ) {
        if (_isUpdating.value) return
        _isUpdating.value = true
        viewModelScope.launch {
            try {
                action()
                exitEditMode()
                _message.value = successMessage
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "更新歌单失败")
                _message.value = R.string.playlist_update_failed
            } finally {
                _isUpdating.value = false
            }
        }
    }
}
