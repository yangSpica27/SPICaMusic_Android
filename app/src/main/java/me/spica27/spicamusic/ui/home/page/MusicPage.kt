@file:Suppress("FunctionName")

package me.spica27.spicamusic.ui.home.page

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.basic_widget.SongRowPlayback
import me.spica27.spicamusic.ui.dialog.SortMenuOption
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.PopupAnchor
import me.spica27.spicamusic.ui.navigation.ScannerRoute
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.navigation.SortMenuDialogRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.ENTRANCE_GATE_MILLIS
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.ScaleEnterFrom
import me.spica27.spicamusic.ui.theme.ScaleExitTo
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.theme.entrance
import me.spica27.spicamusic.ui.widget.AnimatedCursorTextField
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.artistDisplay
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.combinedClickHighlight
import me.spica27.spicamusic.ui.widget.displayName
import org.koin.compose.viewmodel.koinActivityViewModel

/** 大标题收缩距离上限 */
private val MastheadCollapseDistance = 140.dp

/** 分类标签和工具按钮的最小触控尺寸 */
private val ControlHeight = 48.dp

/** 列表行封面尺寸 */
private val RowCoverSize = 48.dp

/** 首屏入场槽位：刊头 0、工具栏 1，条目从 2 起 */
private const val ENTRANCE_ORDER_ITEM_BASE = 2
private const val ENTRANCE_MAX_ORDER = 10
private const val SEARCH_DEBOUNCE_MILLIS = 300L
private const val SEARCH_TRANSITION_MILLIS = 240
private const val SEARCH_REVEAL_DELAY_MILLIS = 48

/** 搜索、排序等列表更新使用短淡入淡出；标签切换由 entrance 负责入场。 */
private val ItemFadeInSpec = tween<Float>(durationMillis = 160, easing = LinearOutSlowInEasing)
private val ItemFadeOutSpec = tween<Float>(durationMillis = 100, easing = LinearEasing)

/** 条目重排平稳归位，不越过目标位置或回弹。 */
private val ItemPlacementSpringSpec =
    spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

@Immutable
private enum class MusicBrowserTab(
    @param:StringRes val titleRes: Int,
    @param:StringRes val searchHintRes: Int,
    @param:StringRes val foundRes: Int,
) {
    Songs(
        titleRes = R.string.music_tab_songs,
        searchHintRes = R.string.music_search_songs_hint,
        foundRes = R.string.music_found_songs,
    ),
    Albums(
        titleRes = R.string.music_tab_albums,
        searchHintRes = R.string.music_search_albums_hint,
        foundRes = R.string.music_found_albums,
    ),
    Artists(
        titleRes = R.string.music_tab_artists,
        searchHintRes = R.string.music_search_artists_hint,
        foundRes = R.string.music_found_artists,
    ),
}

// 各标签页的排序方式。

@Immutable
private enum class SongSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Song>,
) {
    TitleAsc(
        SortMenuOption("title_asc", R.string.sort_song_title_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName },
    ),
    TitleDesc(
        SortMenuOption("title_desc", R.string.sort_song_title_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Song::displayName).reversed(),
    ),
    ArtistAsc(
        SortMenuOption("artist_asc", R.string.sort_song_artist_az, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist },
    ),
    ArtistDesc(
        SortMenuOption("artist_desc", R.string.sort_song_artist_za, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER, Song::artist).reversed(),
    ),
    DurationAsc(
        SortMenuOption("duration_asc", R.string.sort_song_duration_asc, Icons.Default.Schedule),
        compareBy { it.duration },
    ),
    DurationDesc(
        SortMenuOption("duration_desc", R.string.sort_song_duration_desc, Icons.Default.Schedule),
        compareByDescending { it.duration },
    ),
}

@Immutable
private enum class AlbumSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Album>,
) {
    TitleAsc(
        SortMenuOption("title_asc", R.string.sort_album_title_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    ),
    TitleDesc(
        SortMenuOption("title_desc", R.string.sort_album_title_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Album::title).reversed(),
    ),
    ArtistAsc(
        SortMenuOption("artist_asc", R.string.sort_album_artist_az, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist },
    ),
    ArtistDesc(
        SortMenuOption("artist_desc", R.string.sort_album_artist_za, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER, Album::artist).reversed(),
    ),
    CountDesc(
        SortMenuOption("count_desc", R.string.sort_album_count_desc, Icons.Default.FormatListNumbered),
        compareByDescending { it.numberOfSongs },
    ),
    CountAsc(
        SortMenuOption("count_asc", R.string.sort_album_count_asc, Icons.Default.FormatListNumbered),
        compareBy { it.numberOfSongs },
    ),
}

@Immutable
private enum class ArtistSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Artist>,
) {
    NameAsc(
        SortMenuOption("name_asc", R.string.sort_artist_name_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.name },
    ),
    NameDesc(
        SortMenuOption("name_desc", R.string.sort_artist_name_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Artist::name).reversed(),
    ),
    CountDesc(
        SortMenuOption("count_desc", R.string.sort_artist_count_desc, Icons.Default.FormatListNumbered),
        compareByDescending { it.songCount },
    ),
    CountAsc(
        SortMenuOption("count_asc", R.string.sort_artist_count_asc, Icons.Default.FormatListNumbered),
        compareBy { it.songCount },
    ),
}

/** 音乐页的歌曲、专辑和歌手浏览。 */
@Composable
fun MusicPage(
    bottomContentPadding: Dp = 0.dp,
    active: Boolean = true,
) {
    val backStack = LocalBackStack.current
    val homeViewModel: HomeViewModel = koinActivityViewModel()
    val playerViewModel = LocalPlayerViewModel.current
    val reducedMotion = LocalReducedMotion.current
    val itemPlacementSpec = if (reducedMotion) null else ItemPlacementSpringSpec

    val allSongs by homeViewModel.allSongs.collectAsStateWithLifecycle()
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val currentMediaId = currentMediaItem?.mediaId
    // 与迷你播放器共用防抖后的状态，过滤切歌时短暂的停播回调。
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()

    // 专辑与艺人由应用按标签建立，同一位艺人的不同写法、多艺人署名都已合并
    val albums by homeViewModel.albums.collectAsStateWithLifecycle()
    val artists by homeViewModel.artists.collectAsStateWithLifecycle()
    val songSortId by homeViewModel.musicSongSortId.collectAsStateWithLifecycle()
    val albumSortId by homeViewModel.musicAlbumSortId.collectAsStateWithLifecycle()
    val artistSortId by homeViewModel.musicArtistSortId.collectAsStateWithLifecycle()
    val songSortMode =
        remember(songSortId) { SongSortMode.entries.firstOrNull { it.option.id == songSortId } ?: SongSortMode.TitleAsc }
    val albumSortMode =
        remember(albumSortId) { AlbumSortMode.entries.firstOrNull { it.option.id == albumSortId } ?: AlbumSortMode.TitleAsc }
    val artistSortMode =
        remember(artistSortId) { ArtistSortMode.entries.firstOrNull { it.option.id == artistSortId } ?: ArtistSortMode.NameAsc }

    var browseTab by rememberSaveable { mutableStateOf(MusicBrowserTab.Songs) }
    var searchTab by rememberSaveable { mutableStateOf(MusicBrowserTab.Songs) }
    var isSearchMode by rememberSaveable { mutableStateOf(false) }
    var requestSearchFocus by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }

    val selectedTab = if (isSearchMode) searchTab else browseTab
    val browseGridState = rememberLazyGridState()
    val searchGridState = rememberLazyGridState()
    val gridState = if (isSearchMode) searchGridState else browseGridState
    val scrollScope = key(gridState) { rememberCoroutineScope() }
    val searchTransition = updateTransition(isSearchMode, label = "musicSearchMode")

    // 刊头与工具栏只在首屏入场；列表在每次切换分类时重新入场。
    var playEntrance by remember { mutableStateOf(true) }
    var playItemEntrance by remember { mutableStateOf(true) }
    var itemEntranceReplayKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(itemEntranceReplayKey) {
        delay(ENTRANCE_GATE_MILLIS)
        playEntrance = false
        playItemEntrance = false
    }
    val itemEntranceOrderBase = if (itemEntranceReplayKey == 0) ENTRANCE_ORDER_ITEM_BASE else 0
    val itemFadeInSpec = if (playItemEntrance) null else ItemFadeInSpec

    fun selectTab(tab: MusicBrowserTab) {
        if (tab == selectedTab) {
            scrollScope.launch { gridState.animateScrollToItem(0) }
            return
        }
        playEntrance = false
        playItemEntrance = true
        itemEntranceReplayKey++
        if (isSearchMode) {
            searchGridState.requestScrollToItem(0)
            searchTab = tab
        } else {
            // 工具栏已贴顶时，切换分类也从列表顶部开始浏览。
            browseGridState.requestScrollToItem(if (browseGridState.firstVisibleItemIndex > 0) 1 else 0)
            browseTab = tab
        }
    }

    fun applySearchQuery(query: String) {
        if (debouncedQuery == query) return
        searchGridState.requestScrollToItem(0)
        debouncedQuery = query
    }

    LaunchedEffect(isSearchMode) {
        val previousGridState = if (isSearchMode) browseGridState else searchGridState
        // 两个网格在过渡中同时留在布局，停止旧网格的惯性滚动后再保留位置。
        if (previousGridState.isScrollInProgress) {
            previousGridState.stopScroll(MutatePriority.PreventUserInput)
        }
        if (isSearchMode) {
            snapshotFlow { searchQuery.trim() }.collectLatest { query ->
                if (query.isNotEmpty()) delay(SEARCH_DEBOUNCE_MILLIS)
                applySearchQuery(query)
            }
        }
    }

    val sortedSongs = remember(allSongs, songSortMode) { allSongs.sortedWith(songSortMode.comparator) }
    val sortedAlbums = remember(albums, albumSortMode) { albums.sortedWith(albumSortMode.comparator) }
    val sortedArtists = remember(artists, artistSortMode) { artists.sortedWith(artistSortMode.comparator) }
    val sortIsDefault =
        when (browseTab) {
            MusicBrowserTab.Songs -> songSortMode == SongSortMode.TitleAsc
            MusicBrowserTab.Albums -> albumSortMode == AlbumSortMode.TitleAsc
            MusicBrowserTab.Artists -> artistSortMode == ArtistSortMode.NameAsc
        }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val dismissKeyboard = {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    fun enterSearch() {
        if (isSearchMode) return
        // 搜索独立保存分类和滚动位置，取消后直接恢复浏览现场。
        searchTab = browseTab
        searchGridState.requestScrollToItem(0)
        searchQuery = ""
        debouncedQuery = ""
        playEntrance = false
        playItemEntrance = false
        requestSearchFocus = true
        isSearchMode = true
    }

    fun exitSearch() {
        if (!isSearchMode) return
        dismissKeyboard()
        requestSearchFocus = false
        isSearchMode = false
        playItemEntrance = false
    }

    BackHandler(enabled = active && isSearchMode, onBack = ::exitSearch)

    LaunchedEffect(isSearchMode, searchGridState, keyboardController, focusManager) {
        if (isSearchMode) {
            // 仅在用户拖动时收键盘，筛选结果主动回到顶部时保留输入焦点。
            searchGridState.interactionSource.interactions.filterIsInstance<DragInteraction.Start>().collect {
                dismissKeyboard()
            }
        }
    }

    // 排序菜单按触发按钮在窗口中的位置显示。
    fun openSortMenu(anchor: PopupAnchor) {
        if (isSearchMode) return
        dismissKeyboard.invoke()
        val route =
            when (browseTab) {
                MusicBrowserTab.Songs ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = SongSortMode.entries.map { it.option },
                        selectedId = songSortMode.option.id,
                        onSelect = homeViewModel::setMusicSongSortId,
                        anchor = anchor,
                    )

                MusicBrowserTab.Albums ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = AlbumSortMode.entries.map { it.option },
                        selectedId = albumSortMode.option.id,
                        onSelect = homeViewModel::setMusicAlbumSortId,
                        anchor = anchor,
                    )

                MusicBrowserTab.Artists ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = ArtistSortMode.entries.map { it.option },
                        selectedId = artistSortMode.option.id,
                        onSelect = homeViewModel::setMusicArtistSortId,
                        anchor = anchor,
                    )
            }
        backStack.add(route)
    }

    // 用户开始浏览时结束本轮入场，避免滚动中新出现或复用的条目继续等待入场。
    LaunchedEffect(gridState, itemEntranceReplayKey) {
        snapshotFlow { gridState.isScrollInProgress }
            .filter { it }
            .collect {
                playEntrance = false
                playItemEntrance = false
            }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .imePadding(),
    ) {
        // 退场时保留结果和输入内容，画面收起后再清空。
        LaunchedEffect(isSearchMode, searchTransition) {
            if (!isSearchMode) {
                snapshotFlow { !searchTransition.currentState && !searchTransition.isRunning }.first { it }
                searchQuery = ""
                debouncedQuery = ""
            }
        }

        searchTransition.AnimatedContent(
            transitionSpec = {
                if (reducedMotion) {
                    (EnterTransition.None togetherWith ExitTransition.None).using(null)
                } else {
                    val enterDelay = if (targetState) SEARCH_REVEAL_DELAY_MILLIS else 30
                    val enter = fadeIn(tween(SEARCH_TRANSITION_MILLIS - enterDelay, enterDelay, easing = EaseOutEmphasized))
                    val exit = fadeOut(tween(durationMillis = 150, delayMillis = 24)) + ExitTransition.KeepUntilTransitionsFinished
                    (enter togetherWith exit).using(null)
                }
            },
        ) { showingSearch ->
            val visibilityScope = this
            val isTarget = showingSearch == isSearchMode
            // 保留退场画面，但播歌、进详情等触摸操作仅由目标网格接收。
            val inputModifier =
                if (isTarget) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            val selectedTab = if (showingSearch) searchTab else browseTab
            val gridState = if (showingSearch) searchGridState else browseGridState
            val filterQuery = if (showingSearch) debouncedQuery else ""
            val filteredSongs = remember(sortedSongs, filterQuery) { sortedSongs.filterSongsBy(filterQuery) }
            val filteredAlbums = remember(sortedAlbums, filterQuery) { sortedAlbums.filterAlbumsBy(filterQuery) }
            val filteredArtists = remember(sortedArtists, filterQuery) { sortedArtists.filterArtistsBy(filterQuery) }
            val visibleCount =
                when (selectedTab) {
                    MusicBrowserTab.Songs -> filteredSongs.size
                    MusicBrowserTab.Albums -> filteredAlbums.size
                    MusicBrowserTab.Artists -> filteredArtists.size
                }

            val toolbarKey = if (showingSearch) "search_controls" else "browse_controls"
            val listTag =
                if (!showingSearch && isTarget && selectedTab == MusicBrowserTab.Songs) {
                    Modifier.semantics { testTagsAsResourceId = true }.testTag("song_list")
                } else {
                    Modifier
                }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().then(inputModifier).then(listTag),
                contentPadding =
                    PaddingValues(
                        start = LayoutTokens.MusicHeaderHorizontalPadding,
                        end = LayoutTokens.MusicHeaderHorizontalPadding,
                        bottom = bottomContentPadding + Spacing.Large,
                    ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
                // 滚动到边界时固定分类切换栏和内容区。
                overscrollEffect = null,
                userScrollEnabled = isTarget,
            ) {
                if (!showingSearch) {
                    item(key = "masthead", span = { GridItemSpan(maxLineSpan) }, contentType = "masthead") {
                        val titleTransition =
                            if (reducedMotion) {
                                Modifier
                            } else {
                                with(visibilityScope) {
                                    val origin = TransformOrigin(0f, 0f)
                                    val enterSpec = tween<Float>(durationMillis = 210, easing = EaseOutEmphasized)
                                    val exitSpec = tween<Float>(durationMillis = 165, easing = EaseOutEmphasized)
                                    // 刊头回到左上角收起，与搜索框的缩放各自独立。
                                    Modifier.animateEnterExit(
                                        enter = fadeIn(enterSpec) + scaleIn(enterSpec, initialScale = 0.88f, transformOrigin = origin),
                                        exit = fadeOut(exitSpec) + scaleOut(exitSpec, targetScale = 0.88f, transformOrigin = origin),
                                        label = "musicSearchMasthead",
                                    )
                                }
                            }
                        MusicMasthead(
                            songsCount = allSongs.size,
                            albumsCount = albums.size,
                            artistsCount = artists.size,
                            modifier =
                                Modifier
                                    .padding(vertical = Spacing.Large)
                                    .entrance(order = 0, play = playEntrance)
                                    .then(titleTransition)
                                    .graphicsLayer {
                                        val t = mastheadCollapse(browseGridState)
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        alpha = 1f - t
                                        translationY = -t * 16.dp.toPx()
                                        scaleX = 1f - 0.18f * t
                                        scaleY = 1f - 0.18f * t
                                    },
                        )
                    }
                }

                stickyHeader(key = toolbarKey, contentType = "music_controls") {
                    Column(
                        modifier =
                            Modifier
                                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding),
                    ) {
                        if (showingSearch) {
                            val inputReady = active && isTarget && searchTransition.currentState && !searchTransition.isRunning
                            val fieldTransition =
                                if (reducedMotion) {
                                    Modifier
                                } else {
                                    with(visibilityScope) {
                                        val origin = TransformOrigin(0.5f, 0f)
                                        val enterSpec =
                                            tween<Float>(
                                                durationMillis = SEARCH_TRANSITION_MILLIS - SEARCH_REVEAL_DELAY_MILLIS,
                                                delayMillis = SEARCH_REVEAL_DELAY_MILLIS,
                                                easing = EaseOutEmphasized,
                                            )
                                        val exitSpec = tween<Float>(durationMillis = 145, easing = EaseOutEmphasized)
                                        Modifier.animateEnterExit(
                                            enter = fadeIn(enterSpec) + scaleIn(enterSpec, initialScale = 0.88f, transformOrigin = origin),
                                            exit = fadeOut(exitSpec) + scaleOut(exitSpec, targetScale = 0.90f, transformOrigin = origin),
                                            label = "musicSearchField",
                                        )
                                    }
                                }
                            MusicSearchBar(
                                query = searchQuery,
                                hint = stringResource(selectedTab.searchHintRes),
                                requestFocus = inputReady && requestSearchFocus,
                                inputEnabled = inputReady,
                                onFocusRequested = { requestSearchFocus = false },
                                onQueryChange = { if (isSearchMode) searchQuery = it },
                                onBack = ::exitSearch,
                                onClear = {
                                    searchQuery = ""
                                    applySearchQuery("")
                                },
                                onSubmit = {
                                    applySearchQuery(searchQuery.trim())
                                    dismissKeyboard()
                                },
                                modifier = Modifier.padding(top = Spacing.Small).then(fieldTransition),
                            )
                            MusicSearchCategories(
                                selectedTab = selectedTab,
                                resultLabel = if (filterQuery.isNotEmpty()) stringResource(selectedTab.foundRes, visibleCount) else null,
                                onSelect = { if (isTarget) selectTab(it) },
                            )
                        } else {
                            val actionsTransition =
                                if (reducedMotion) {
                                    Modifier
                                } else {
                                    with(visibilityScope) {
                                        Modifier.animateEnterExit(
                                            enter = fadeIn(tween(durationMillis = 140, delayMillis = 44, easing = EaseOutEmphasized)),
                                            exit = fadeOut(tween(durationMillis = 112, easing = EaseOutEmphasized)),
                                            label = "musicSearchActions",
                                        )
                                    }
                                }
                            MusicBrowseToolbar(
                                selectedTab = selectedTab,
                                sortActive = !sortIsDefault,
                                onSelect = { if (isTarget) selectTab(it) },
                                onSearch = ::enterSearch,
                                onSort = ::openSortMenu,
                                modifier = Modifier.entrance(order = 1, play = playEntrance),
                                actionsModifier = actionsTransition,
                            )
                        }
                    }
                }

                when (selectedTab) {
                    MusicBrowserTab.Songs -> {
                        if (filteredSongs.isEmpty()) {
                            item(key = "songs_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (allSongs.isEmpty()) {
                                                R.string.music_no_songs_title
                                            } else {
                                                R.string.music_empty_songs_title
                                            },
                                        ),
                                    subtitle =
                                        stringResource(
                                            if (allSongs.isEmpty()) {
                                                R.string.music_no_songs_subtitle
                                            } else {
                                                R.string.music_empty_songs_subtitle
                                            },
                                        ),
                                    actionLabel = stringResource(R.string.scan_local_music).takeIf { allSongs.isEmpty() },
                                    onActionClick =
                                        {
                                            backStack.add(ScannerRoute)
                                            Unit
                                        }.takeIf { allSongs.isEmpty() },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredSongs,
                                key = { _, song -> "song:${song.mediaStoreId}" },
                                span = { _, _ -> GridItemSpan(maxLineSpan) },
                                contentType = { _, _ -> "song" },
                            ) { index, song ->
                                MusicSongRow(
                                    song = song,
                                    playback =
                                        when {
                                            currentMediaId != song.mediaStoreId.toString() -> SongRowPlayback.None
                                            isPlaying -> SongRowPlayback.CurrentPlaying
                                            else -> SongRowPlayback.CurrentPaused
                                        },
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        playerViewModel.updatePlaylistWithSongs(
                                            songs = filteredSongs,
                                            startSong = song,
                                            autoStart = true,
                                        )
                                    },
                                    onLongClick = { backStack.add(SongMenuRoute(song)) },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(index, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }

                    MusicBrowserTab.Albums -> {
                        if (filteredAlbums.isEmpty()) {
                            item(key = "albums_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (albums.isEmpty()) {
                                                R.string.music_no_albums_title
                                            } else {
                                                R.string.music_empty_albums_title
                                            },
                                        ),
                                    subtitle = stringResource(R.string.music_empty_albums_subtitle),
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredAlbums,
                                key = { _, album -> "album:${album.id}" },
                                contentType = { _, _ -> "album" },
                            ) { index, album ->
                                // 同排两张卡共用一个槽位
                                val row = index / 2
                                MusicAlbumCard(
                                    album = album,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(AlbumDetailRoute(album))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(row, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }

                    MusicBrowserTab.Artists -> {
                        if (filteredArtists.isEmpty()) {
                            item(key = "artists_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (artists.isEmpty()) {
                                                R.string.music_no_artists_title
                                            } else {
                                                R.string.music_empty_artists_title
                                            },
                                        ),
                                    subtitle = stringResource(R.string.music_empty_artists_subtitle),
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredArtists,
                                key = { _, artist -> "artist:${artist.artistId}" },
                                span = { _, _ -> GridItemSpan(maxLineSpan) },
                                contentType = { _, _ -> "artist" },
                            ) { index, artist ->
                                MusicArtistRow(
                                    artist = artist,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(ArtistDetailRoute(artist))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(index, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 大标题收缩进度：0f 展开，1f 收进顶栏；在绘制阶段读取 */
private fun Density.mastheadCollapse(gridState: LazyGridState): Float {
    if (gridState.firstVisibleItemIndex > 0) return 1f
    val layoutInfo = gridState.layoutInfo
    val masthead = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    val scrollOutDistance =
        (masthead.size.height + layoutInfo.mainAxisItemSpacing)
            .toFloat()
            .coerceIn(1f, MastheadCollapseDistance.toPx())
    return (gridState.firstVisibleItemScrollOffset / scrollOutDistance).coerceIn(0f, 1f)
}

/** 让条目越过网格水平内边距通栏铺满，内容由自身 padding 对齐回页边距 */
private fun Modifier.bleedHorizontal(amount: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = amount.roundToPx() * 2
        val placeable =
            measurable.measure(
                constraints.copy(
                    minWidth = constraints.minWidth + extra,
                    maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
                ),
            )
        val width = (placeable.width - extra).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, placeable.height) {
            placeable.place(-extra / 2, 0)
        }
    }

/** 刊头 meta 行：文案与决定滚动方向的计数 */
@Immutable
private data class MusicMeta(
    val text: String,
    val count: Int,
)

/** 刊头：大标题和曲库数量。 */
@Composable
private fun MusicMasthead(
    songsCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    modifier: Modifier = Modifier,
) {
    val summary = stringResource(R.string.music_summary_format, songsCount, albumsCount, artistsCount)
    val meta = MusicMeta(text = summary, count = songsCount + albumsCount + artistsCount)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.music_page_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedContent(
            targetState = meta,
            transitionSpec = {
                val direction = if (targetState.count >= initialState.count) 1 else -1
                (
                    slideInVertically { height -> direction * height / 2 } +
                        fadeIn(tween(durationMillis = 240))
                ) togetherWith
                    (
                        slideOutVertically { height -> -direction * height / 2 } +
                            fadeOut(tween(durationMillis = 160))
                    ) using SizeTransform(clip = false)
            },
            modifier = Modifier.padding(top = 6.dp),
            label = "musicMetaRoll",
        ) { state ->
            Text(
                text = state.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 浏览工具栏：分类文字与搜索、排序共用一行。 */
@Composable
private fun MusicBrowseToolbar(
    selectedTab: MusicBrowserTab,
    sortActive: Boolean,
    onSelect: (MusicBrowserTab) -> Unit,
    onSearch: () -> Unit,
    onSort: (PopupAnchor) -> Unit,
    modifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MusicCategoryTabs(selectedTab, onSelect, Modifier.weight(1f))
        Row(modifier = actionsModifier, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSearch, modifier = Modifier.size(ControlHeight)) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            MusicSortButton(active = sortActive, onClick = onSort)
        }
    }
}

@Composable
private fun MusicSearchCategories(
    selectedTab: MusicBrowserTab,
    resultLabel: String?,
    onSelect: (MusicBrowserTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        MusicCategoryTabs(selectedTab, onSelect, Modifier.weight(1f))
        if (resultLabel != null) {
            Text(
                text = resultLabel,
                modifier = Modifier.widthIn(max = 112.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 当前分类用主题色短下划线标记，可再次点击回到结果列表顶部。 */
@Composable
private fun MusicCategoryTabs(
    selectedTab: MusicBrowserTab,
    onSelect: (MusicBrowserTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicBrowserTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = ControlHeight)
                        .heightIn(min = ControlHeight)
                        .clip(Shapes.MediumCornerBasedShape)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = Spacing.ExtraSmall),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(tab.titleRes),
                    modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = Spacing.ExtraSmall)
                            .size(width = 18.dp, height = 2.dp)
                            .background(colors.primary, CircleShape),
                    )
                }
            }
        }
    }
}

/** 搜索输入独占一行，返回和清除直接放在输入框两端。 */
@Composable
private fun MusicSearchBar(
    query: String,
    hint: String,
    requestFocus: Boolean,
    inputEnabled: Boolean,
    onFocusRequested: () -> Unit,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
            onFocusRequested()
        }
    }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ControlHeight)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(ControlHeight)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.close_search_cd),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedCursorTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.Small),
            enabled = inputEnabled,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorColor = colors.primary,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onImeAction = onSubmit,
            focusRequester = focusRequester,
            placeholder = {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear, enabled = inputEnabled, modifier = Modifier.size(ControlHeight)) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = stringResource(R.string.clear_input),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Spacer(Modifier.width(Spacing.Large))
        }
    }
}

/** 排序按钮：非默认排序时图标转主题色 */
@Composable
private fun MusicSortButton(
    active: Boolean,
    onClick: (PopupAnchor) -> Unit,
    modifier: Modifier = Modifier,
) {
    var anchor by remember { mutableStateOf<PopupAnchor?>(null) }
    val tint by animateColorAsState(
        targetValue =
            if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        animationSpec = tween(durationMillis = 200, easing = EaseOutEmphasized),
        label = "musicSortTint",
    )
    val label = stringResource(R.string.music_sort_cd)
    Box(
        modifier =
            modifier
                .size(ControlHeight)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    anchor =
                        PopupAnchor(
                            x = pos.x,
                            y = pos.y,
                            width = coords.size.width.toFloat(),
                            height = coords.size.height.toFloat(),
                        )
                }.clip(CircleShape)
                .clickHighlight(
                    onClickLabel = label,
                    role = Role.Button,
                    onClick = { anchor?.let(onClick) },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Sort,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 当前曲目保持高亮，播放与暂停只改变行尾指示器。 */
@Composable
private fun MusicSongRow(
    song: Song,
    playback: SongRowPlayback,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isCurrent = playback != SongRowPlayback.None
    val highlight by animateColorAsState(
        targetValue = colors.primaryContainer.copy(alpha = if (isCurrent) 0.35f else 0f),
        label = "musicSongHighlight",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isCurrent) colors.primary else colors.onSurface,
        label = "musicSongTitle",
    )
    Row(
        modifier =
            modifier
                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                .fillMaxWidth()
                .drawBehind { drawRect(highlight) }
                .combinedClickHighlight(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding, vertical = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        AudioCover(
            artwork = song.artwork(),
            modifier =
                Modifier
                    .size(RowCoverSize)
                    .clip(Shapes.MediumCornerBasedShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    listOf(song.artist.ifBlank { stringResource(R.string.unknown_artist) }, song.album)
                        .filter(String::isNotBlank)
                        .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedContent(
            // 播放与暂停复用指示器，切歌时旧行按退场前的状态淡出。
            targetState = playback,
            contentKey = { it != SongRowPlayback.None },
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = 200, easing = EaseOutEmphasized)) +
                        scaleIn(
                            animationSpec = tween(durationMillis = 200, easing = EaseOutEmphasized),
                            initialScale = ScaleEnterFrom,
                        )
                ) togetherWith
                    (
                        fadeOut(tween(durationMillis = 120)) +
                            scaleOut(animationSpec = tween(durationMillis = 120), targetScale = ScaleExitTo)
                    )
            },
            label = "musicSongTrailing",
        ) { state ->
            if (state != SongRowPlayback.None) {
                PlayingBarsIndicator(
                    isPlaying = state == SongRowPlayback.CurrentPlaying,
                    modifier = Modifier.widthIn(min = 36.dp),
                )
            } else {
                Text(
                    text = song.getFormattedDuration(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 36.dp),
                )
            }
        }
    }
}

/** 专辑卡：方形封面 + 标题 + 「歌手 · N 首」 */
@Composable
private fun MusicAlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .padding(bottom = Spacing.Medium)
                .clip(Shapes.ExtraLargeCornerBasedShape)
                .clickHighlight(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        AudioCover(
            artwork = album.artwork(),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(Shapes.ExtraLargeCornerBasedShape),
        )
        Column(
            modifier = Modifier.padding(bottom = Spacing.Small),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${album.artistDisplay()} · ${stringResource(R.string.songs_count_format, album.numberOfSongs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 通栏歌手行：圆形封面 + 名称 + 歌曲数 */
@Composable
private fun MusicArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                .fillMaxWidth()
                .clickHighlight(onClick = onClick)
                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding, vertical = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        AudioCover(
            artwork = artist.artwork(),
            modifier =
                Modifier
                    .size(RowCoverSize)
                    .clip(CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.displayName(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.songs_count_format, artist.songCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp),
        )
    }
}

private const val PAUSE_TRANSITION_MILLIS = 300
private const val PAUSE_STAGGER_MILLIS = 30
private val stillBarHeights = floatArrayOf(8f, 13f, 6f)
private val pausedBarHeights = floatArrayOf(3f, 6f, 12f)
private val pausedBarAlphas = floatArrayOf(0.38f, 0.68f, 1f)
private val barSettleEasing = CubicBezierEasing(0.24f, 0.88f, 0.34f, 1.28f)

/** 暂停时每根律动条分成一对，中央保留暂停符号，两侧波纹依次回落。 */
@Composable
private fun PlayingBarsIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val color = MaterialTheme.colorScheme.primary
    val description = stringResource(if (isPlaying) R.string.now_playing_indicator else R.string.playback_paused_indicator)
    val pauseProgress =
        animateFloatAsState(
            targetValue = if (isPlaying) 0f else 1f,
            animationSpec = if (reducedMotion) snap() else tween(PAUSE_TRANSITION_MILLIS, easing = LinearEasing),
            label = "musicWaveToPause",
        )
    // 波纹落定就移除无限动画，每帧的高度只在绘制时读取。
    val waveVisible by remember { derivedStateOf { pauseProgress.value < 1f } }
    val heights =
        if (!reducedMotion && waveVisible) {
            val transition = rememberInfiniteTransition(label = "musicPlayingBars")
            List(3) { index ->
                transition.animateFloat(
                    initialValue = 4f,
                    targetValue = 14f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = 420 + index * 130, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "bar$index",
                )
            }
        } else {
            null
        }

    Box(modifier.semantics { stateDescription = description }, contentAlignment = Alignment.CenterEnd) {
        Canvas(Modifier.size(width = 28.dp, height = 16.dp)) {
            val pause = pauseProgress.value
            val spread = FastOutSlowInEasing.transform(pause)
            val elapsed = pause * PAUSE_TRANSITION_MILLIS
            val barDuration = PAUSE_TRANSITION_MILLIS - 2 * PAUSE_STAGGER_MILLIS
            val barWidth = 3.dp.toPx()
            val step = 5.dp.toPx()
            repeat(6) { index ->
                val echo = index % 2 == 0
                if (echo && pause == 0f) return@repeat
                val source = index / 2
                val level = minOf(index, 5 - index)
                val waveHeight = (heights?.get(source)?.value ?: stillBarHeights[source]).dp.toPx()
                val restHeight = pausedBarHeights[level].dp.toPx()
                val delay = (2 - level) * PAUSE_STAGGER_MILLIS
                val time = ((elapsed - delay) / barDuration).coerceIn(0f, 1f)
                val settle = barSettleEasing.transform(time)
                val height = lerp(waveHeight, restHeight, settle)
                val start = lerp(size.width - barWidth - (2 - source) * step, index * step, spread)
                val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - barWidth - start
                val top = lerp(size.height - waveHeight, (size.height - restHeight) / 2f, settle)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(barWidth / 2f),
                    alpha = lerp(if (echo) 0f else 1f, pausedBarAlphas[level], spread),
                )
            }
        }
    }
}

/** 空态：浮动音符 + 文案，可选引导药丸 */
@Composable
private fun MusicEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val floatTransition = rememberInfiniteTransition(label = "musicEmptyFloat")
    val bob by floatTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "musicEmptyBob",
    )
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = Spacing.ExtraLarge, bottom = Spacing.Huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        if (!reducedMotion) {
                            translationY = bob * 5.dp.toPx()
                            rotationZ = bob * 6f
                        }
                    }.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onActionClick != null) {
            Row(
                modifier =
                    Modifier
                        .padding(top = Spacing.ExtraSmall)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickHighlight(onClick = onActionClick)
                        .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
            ) {
                Icon(
                    imageVector = Icons.Default.Scanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

private fun List<Song>.filterSongsBy(query: String): List<Song> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { song ->
        song.displayName.contains(normalized, ignoreCase = true) ||
            song.artist.contains(normalized, ignoreCase = true) ||
            song.album.contains(normalized, ignoreCase = true)
    }
}

private fun List<Album>.filterAlbumsBy(query: String): List<Album> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { album ->
        album.title.contains(normalized, ignoreCase = true) ||
            album.artist.contains(normalized, ignoreCase = true)
    }
}

private fun List<Artist>.filterArtistsBy(query: String): List<Artist> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { artist ->
        artist.name.contains(normalized, ignoreCase = true)
    }
}
