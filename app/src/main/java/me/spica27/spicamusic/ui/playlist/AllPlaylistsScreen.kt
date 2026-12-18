package me.spica27.spicamusic.ui.playlist

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.dialog.SortMenuOption
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.glass.liquidGlassSource
import me.spica27.spicamusic.ui.home.player_bar.FloatingBarDefaults
import me.spica27.spicamusic.ui.home.player_bar.playerBarSurface
import me.spica27.spicamusic.ui.navigation.ConfirmationDialogRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.PlaylistCreatorRoute
import me.spica27.spicamusic.ui.navigation.PlaylistDetailRoute
import me.spica27.spicamusic.ui.navigation.PopupAnchor
import me.spica27.spicamusic.ui.navigation.SortMenuDialogRoute
import me.spica27.spicamusic.ui.navigation.TextInputDialogRoute
import me.spica27.spicamusic.ui.theme.ENTRANCE_GATE_MILLIS
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.ListItemFadeInSpec
import me.spica27.spicamusic.ui.theme.ListItemFadeOutSpec
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.theme.entrance
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.combinedClickHighlight
import me.spica27.spicamusic.ui.widget.materialSharedAxisYIn
import me.spica27.spicamusic.ui.widget.materialSharedAxisYOut
import me.spica27.spicamusic.ui.widget.rememberSpringOverscroll
import me.spica27.spicamusic.ui.widget.springOverscrollItem
import org.koin.compose.viewmodel.koinViewModel
import java.text.Collator
import kotlin.time.Duration.Companion.milliseconds

private enum class PlaylistSortMode(
    val option: SortMenuOption,
) {
    Newest(SortMenuOption("newest", R.string.sort_playlist_newest, Icons.Default.Schedule)),
    Name(SortMenuOption("name", R.string.sort_playlist_name, Icons.Default.SortByAlpha)),
    SongCount(
        SortMenuOption(
            "count",
            R.string.sort_album_count_desc,
            Icons.Default.FormatListNumbered,
        ),
    ),
}

@Composable
fun AllPlaylistsScreen() {
    val backStack = LocalBackStack.current
    val viewModel: PlaylistViewModel = koinViewModel()
    val playlists by viewModel.playlistsWithCover.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val editing = selection != null
    val selectedIds = selection.orEmpty()
    val isUpdating by viewModel.isUpdating.collectAsStateWithLifecycle()
    val messageRes by viewModel.message.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val keyword = query.trim()
    // Activity 以宽度为基准适配密度，横屏时按 Compose 实际可用高度切换为紧凑行。
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val compact = with(LocalDensity.current) { windowHeight.toDp() < 480.dp }
    var sortMode by rememberSaveable { mutableStateOf(PlaylistSortMode.Newest) }
    val sorted =
        remember(playlists, sortMode) {
            val items = playlists.orEmpty()
            when (sortMode) {
                PlaylistSortMode.Newest -> items.sortedByDescending { it.playlist.createTimestamp }
                PlaylistSortMode.Name -> items.sortedWith(compareBy(Collator.getInstance()) { it.playlist.playlistName })
                PlaylistSortMode.SongCount -> items.sortedByDescending { it.songCount }
            }
        }
    val visible =
        remember(sorted, keyword) {
            if (keyword.isEmpty()) {
                sorted
            } else {
                sorted.filter {
                    it.playlist.playlistName.contains(
                        keyword,
                        ignoreCase = true,
                    )
                }
            }
        }

    LaunchedEffect(listState, focusManager) {
        listState.interactionSource.interactions.filterIsInstance<DragInteraction.Start>().collect {
            focusManager.clearFocus()
        }
    }

    messageRes?.let { resId ->
        val context = LocalContext.current
        val text = stringResource(resId)
        LaunchedEffect(resId) {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    fun goBack() {
        if (isUpdating) return
        focusManager.clearFocus()
        if (editing) viewModel.exitEditMode() else backStack.removeLastOrNull()
    }

    BackHandler(onBack = ::goBack)

    // 弹窗文案与操作共用当前可见选区，合并时保持列表的显示顺序。
    val actionIds =
        remember(visible, selectedIds) {
            if (selectedIds.isEmpty()) {
                emptyList()
            } else {
                visible.mapNotNull { it.playlist.playlistId?.takeIf(selectedIds::contains) }
            }
        }
    val singleId = actionIds.singleOrNull()
    val editTitle = stringResource(if (singleId != null) R.string.rename_playlist_dialog_title else R.string.playlist_merge_title)
    val editLabel = stringResource(if (singleId != null) R.string.rename else R.string.playlist_merge)
    val mergeHint = if (actionIds.size > 1) stringResource(R.string.playlist_merge_hint) else null
    val playlistNameLabel = stringResource(R.string.playlist_name_label)
    val deleteTitle = stringResource(R.string.delete_playlist_title)
    val deleteMessage = stringResource(R.string.confirm_delete_playlists, actionIds.size)
    val deleteLabel = stringResource(R.string.delete)
    val cancelLabel = stringResource(R.string.cancel)

    fun editSelected() {
        if (actionIds.isEmpty()) return
        val initialName = singleId?.let { id -> visible.first { it.playlist.playlistId == id }.playlist.playlistName }
        backStack.add(
            TextInputDialogRoute(
                title = editTitle,
                initialValue = initialName.orEmpty(),
                supportingText = mergeHint,
                label = playlistNameLabel,
                confirmLabel = editLabel,
                dismissLabel = cancelLabel,
                onConfirm = { name, dismiss ->
                    val accepted =
                        if (singleId != null) {
                            viewModel.renamePlaylist(singleId, name)
                        } else {
                            viewModel.mergePlaylists(actionIds, name)
                        }
                    if (accepted) dismiss()
                },
            ),
        )
    }

    fun confirmDelete() {
        if (actionIds.isEmpty()) return
        backStack.add(
            ConfirmationDialogRoute(
                title = deleteTitle,
                message = deleteMessage,
                confirmLabel = deleteLabel,
                dismissLabel = cancelLabel,
                icon = if (compact) null else Icons.Default.Delete,
                destructive = true,
                onConfirm = { dismiss ->
                    viewModel.deletePlaylists(actionIds)
                    dismiss()
                },
            ),
        )
    }

    val overscroll = rememberSpringOverscroll(listState)
    val hazeState = rememberHazeState()
    val topBarHeight = if (compact) 48.dp else 56.dp
    val barGap = if (compact) Spacing.ExtraSmall else FloatingBarDefaults.BottomMargin
    val selectionBarSpace = 56.dp + barGap * 2
    val barHeightPx = with(LocalDensity.current) { selectionBarSpace.roundToPx() }
    val title = stringResource(if (editing) R.string.manage_playlists else R.string.my_playlists)
    var entering by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(ENTRANCE_GATE_MILLIS.milliseconds)
        entering = false
    }

    fun toggleSelection(id: Long) {
        val selecting = id !in selectedIds
        viewModel.toggleSelection(id)
        if (!selecting) return
        scope.launch {
            // 等浮栏的底部留白生效后，只滚动被遮挡的距离。
            withFrameNanos { }
            val layout = listState.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.key == id } ?: return@launch
            val overlap = row.offset + row.size + barHeightPx - layout.viewportEndOffset
            if (overlap > 0) listState.animateScrollBy(overlap.toFloat())
        }
    }

    val sortButton: @Composable () -> Unit = {
        if (sorted.size > 1) {
            PlaylistSortButton(
                sortMode = sortMode,
                compact = compact,
                enabled = !isUpdating,
                onSelect = {
                    if (sortMode != it) {
                        sortMode = it
                        listState.requestScrollToItem(0)
                    }
                },
            )
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = topBarHeight)
                    .liquidGlassSource(hazeState),
            contentPadding = PaddingValues(bottom = if (actionIds.isEmpty()) Spacing.Large else selectionBarSpace),
            overscrollEffect = overscroll,
        ) {
            if (!compact) {
                item(key = "playlist_masthead") {
                    PlaylistMasthead(
                        title = title,
                        playlistCount = visible.size,
                        action = sortButton,
                        modifier =
                            Modifier
                                .springOverscrollItem(overscroll, "playlist_masthead")
                                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding)
                                .padding(top = Spacing.Large, bottom = Spacing.Medium)
                                .entrance(order = 0, play = entering)
                                .collapsingPlaylistMasthead(listState),
                    )
                }
            }

            stickyHeader(key = "playlist_search", contentType = "search") {
                AnimatedVisibility(
                    visible = !editing || keyword.isNotEmpty(),
                    enter = materialSharedAxisYIn(true),
                    exit = materialSharedAxisYOut(true),
                ) {
                    PlaylistSearchBar(
                        query = query,
                        editing = editing,
                        onQueryChange = {
                            query = it
                            listState.requestScrollToItem(0)
                        },
                        onSearch = { focusManager.clearFocus() },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding)
                                .padding(vertical = if (compact) Spacing.ExtraSmall else Spacing.Small)
                                .entrance(order = 1, play = entering),
                    )
                }
            }

            if (playlists == null) {
                item(key = "playlist_loading") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(Spacing.Huge),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            } else if (sorted.isEmpty()) {
                item(key = "playlists_empty") {
                    PlaylistsEmptyState(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateItem(),
                        onCreate = {
                            focusManager.clearFocus()
                            backStack.add(PlaylistCreatorRoute)
                        },
                    )
                }
            } else if (visible.isEmpty()) {
                item(key = "playlist_no_results") {
                    Text(
                        text = stringResource(R.string.search_no_results_format, keyword),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(Spacing.ExtraLarge),
                    )
                }
            }

            itemsIndexed(
                items = visible,
                key = { _, item -> requireNotNull(item.playlist.playlistId) },
                contentType = { _, _ -> "playlist" },
            ) { index, item ->
                val id = requireNotNull(item.playlist.playlistId)
                val selected = id in selectedIds
                val interaction =
                    if (editing) {
                        Modifier.toggleable(
                            value = selected,
                            enabled = !isUpdating,
                            role = Role.Checkbox,
                            onValueChange = { toggleSelection(id) },
                        )
                    } else {
                        Modifier.combinedClickHighlight(
                            role = Role.Button,
                            onClickLabel =
                                stringResource(
                                    R.string.playlist_view_details,
                                    item.playlist.playlistName,
                                ),
                            onLongClickLabel = stringResource(R.string.manage_playlists),
                            onClick = {
                                focusManager.clearFocus()
                                backStack.add(PlaylistDetailRoute(item.playlist))
                            },
                            onLongClick = {
                                focusManager.clearFocus()
                                toggleSelection(id)
                            },
                        )
                    }
                PlaylistRow(
                    item = item,
                    isScrolling = listState.isScrollInProgress,
                    compact = compact,
                    showDivider = index < visible.lastIndex,
                    selected = selected.takeIf { editing },
                    modifier =
                        Modifier
                            .springOverscrollItem(overscroll, id)
                            .animateItem(
                                fadeInSpec = ListItemFadeInSpec,
                                placementSpec = PlaylistPlacementSpec,
                                fadeOutSpec = ListItemFadeOutSpec,
                            ).entrance(order = index + 2, play = entering && index < 8)
                            .then(interaction),
                )
            }
        }

        PlaylistManagementTopBar(
            title = title,
            listState = listState,
            compact = compact,
            editing = editing,
            selectedCount = actionIds.size,
            playlistCount = visible.size,
            height = topBarHeight,
            enabled = !isUpdating,
            onBack = ::goBack,
            onSelectAll = { viewModel.toggleSelectAll(visible) },
            onCreate = {
                focusManager.clearFocus()
                backStack.add(PlaylistCreatorRoute)
            },
            sortButton = sortButton,
        )

        AnimatedContent(
            targetState = actionIds.size,
            contentKey = { it > 0 },
            transitionSpec = {
                (slideInVertically { it } + fadeIn()) togetherWith
                    (slideOutVertically { it } + fadeOut(tween(160))) using null
            },
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.align(Alignment.BottomCenter),
            label = "playlistSelectionBar",
        ) { count ->
            if (count > 0) {
                val background = MaterialTheme.colorScheme.background
                PlaylistSelectionBar(
                    selectedCount = count,
                    isUpdating = isUpdating,
                    hazeState = hazeState,
                    onEdit = ::editSelected,
                    onDelete = ::confirmDelete,
                    modifier =
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    0f to background.copy(alpha = 0f),
                                    0.45f to background.copy(alpha = 0.8f),
                                    1f to background,
                                ),
                            ).padding(
                                horizontal = FloatingBarDefaults.HorizontalMargin,
                                vertical = barGap,
                            ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistManagementTopBar(
    title: String,
    listState: LazyListState,
    compact: Boolean,
    editing: Boolean,
    selectedCount: Int,
    playlistCount: Int,
    height: Dp,
    enabled: Boolean,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onCreate: () -> Unit,
    sortButton: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val collapsed by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val allSelected = selectedCount > 0 && selectedCount == playlistCount
    Box {
        CenterAlignedTopAppBar(
            expandedHeight = height,
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            title = {
                AnimatedVisibility(
                    visible = compact || collapsed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                Row(
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickHighlight(enabled = enabled, role = Role.Button, onClick = onBack)
                            .heightIn(min = 48.dp)
                            .padding(start = Spacing.ExtraSmall, end = Spacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (editing) {
                        Text(
                            text = stringResource(R.string.cancel),
                            modifier = Modifier.padding(start = Spacing.Small),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        if (!compact && !collapsed) {
                            Text(
                                text = stringResource(R.string.library_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.primary,
                            )
                        }
                    }
                }
            },
            actions = {
                if (compact) sortButton()
                if (!editing) {
                    IconButton(onClick = onCreate, enabled = enabled) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.create_playlist_title),
                            tint = colors.primary,
                        )
                    }
                } else if (playlistCount > 0) {
                    Text(
                        text = stringResource(if (allSelected) R.string.deselect_all else R.string.playlist_select_all),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .clickHighlight(
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = onSelectAll,
                                ).padding(horizontal = Spacing.Medium, vertical = Spacing.Medium),
                    )
                }
            },
        )
        if (compact || collapsed) {
            HorizontalDivider(
                modifier = Modifier.align(Alignment.BottomCenter),
                color = colors.outlineVariant.copy(alpha = 0.24f),
                thickness = 0.5.dp,
            )
        }
    }
}

@Composable
private fun PlaylistSearchBar(
    query: String,
    editing: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(R.string.playlist_search_hint)
    // 批量编辑期间固定搜索范围，避免全选、合并或删除作用于隐藏的歌单。
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        enabled = !editing,
        modifier =
            modifier
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
                .heightIn(min = 44.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { input ->
            Row(
                modifier = Modifier.padding(start = Spacing.Large, end = Spacing.ExtraSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    input()
                }
                if (!editing && query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = stringResource(R.string.clear_input),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun PlaylistSortButton(
    sortMode: PlaylistSortMode,
    compact: Boolean,
    enabled: Boolean,
    onSelect: (PlaylistSortMode) -> Unit,
) {
    val backStack = LocalBackStack.current
    var anchor by remember { mutableStateOf<PopupAnchor?>(null) }
    val label = stringResource(R.string.music_sort_cd)
    Row(
        modifier =
            Modifier
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInWindow()
                    anchor =
                        PopupAnchor(
                            position.x,
                            position.y,
                            coordinates.size.width.toFloat(),
                            coordinates.size.height.toFloat(),
                        )
                }.clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickHighlight(enabled = enabled, role = Role.Button, onClickLabel = label) {
                    backStack.add(
                        SortMenuDialogRoute(
                            anchorIcon = Icons.AutoMirrored.Filled.Sort,
                            options = PlaylistSortMode.entries.map { it.option },
                            selectedId = sortMode.option.id,
                            onSelect = { id -> onSelect(PlaylistSortMode.entries.first { it.option.id == id }) },
                            anchor = anchor,
                        ),
                    )
                }.padding(horizontal = Spacing.Medium, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = MaterialTheme.colorScheme.primary
        if (compact) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = label,
                modifier = Modifier.size(18.dp),
                tint = tint,
            )
        } else {
            Text(
                text = stringResource(sortMode.option.labelRes),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint,
            )
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = tint,
            )
        }
    }
}

/** 与首页悬浮栏共享背景、投影和玻璃开关。单选与多选共用左侧的操作位置。 */
@Composable
private fun PlaylistSelectionBar(
    selectedCount: Int,
    isUpdating: Boolean,
    hazeState: HazeState,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val glassEnabled = LocalLiquidGlassConfig.current.enabled
    Row(
        modifier =
            modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .playerBarSurface(
                    hazeState = hazeState,
                    containerColor = colors.surfaceContainerHigh,
                    glassEnabled = glassEnabled,
                    shape = FloatingBarDefaults.Shape,
                    isFloating = true,
                ).background(colors.surfaceContainerHigh.copy(alpha = if (glassEnabled) 0.76f else 0f))
                // 操作之间的空白也属于浮栏，不能点穿到下方歌单。
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = Spacing.Small, vertical = Spacing.ExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val enabled = !isUpdating && selectedCount > 0
        AnimatedContent(
            targetState = selectedCount > 1,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            modifier = Modifier.weight(1f),
            label = "playlistEditAction",
        ) { merge ->
            SelectionAction(
                icon = if (merge) Icons.AutoMirrored.Filled.PlaylistAdd else Icons.Outlined.Edit,
                text = stringResource(if (merge) R.string.playlist_merge else R.string.rename),
                color = colors.primary,
                enabled = enabled,
                onClick = onEdit,
            )
        }
        if (isUpdating) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(
                text = stringResource(R.string.playlist_selected_count, selectedCount),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            SelectionAction(
                icon = Icons.Outlined.Delete,
                text = stringResource(R.string.delete),
                color = colors.error,
                enabled = enabled,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun SelectionAction(
    icon: ImageVector,
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .clip(CircleShape)
                .clickHighlight(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = Spacing.Small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = color)
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
