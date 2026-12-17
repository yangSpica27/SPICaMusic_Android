package me.spica27.spicamusic.ui.playlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.model.PlaylistWithCover
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.PlaylistCoverView

/** 大标题收缩归一化距离的上限（实际取刊头实测滚出高度，见 playlistMastheadCollapse） */
private val MastheadCollapseDistance = 140.dp

/** 歌单行封面边长 */
private val PlaylistRowCoverSize = 56.dp

/** 歌单行增删/重排的位移弹簧 */
internal val PlaylistPlacementSpec: FiniteAnimationSpec<IntOffset> =
    spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

/**
 * 大标题收缩进度：0f=完全展开 1f=完全收进顶栏（在绘制阶段读取，避免滚动触发重组）
 */
internal fun Density.playlistMastheadCollapse(listState: LazyListState): Float {
    if (listState.firstVisibleItemIndex > 0) return 1f
    val layoutInfo = listState.layoutInfo
    val masthead = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    val scrollOutDistance =
        (masthead.size + layoutInfo.mainAxisItemSpacing)
            .toFloat()
            .coerceIn(1f, MastheadCollapseDistance.toPx())
    return (listState.firstVisibleItemScrollOffset / scrollOutDistance).coerceIn(0f, 1f)
}

internal fun Modifier.collapsingPlaylistMasthead(listState: LazyListState): Modifier =
    graphicsLayer {
        val t = playlistMastheadCollapse(listState)
        transformOrigin = TransformOrigin(0f, 0f)
        alpha = 1f - t
        translationY = -t * 16.dp.toPx()
        scaleX = 1f - 0.18f * t
        scaleY = 1f - 0.18f * t
    }

/** 页面顶部：大标题和歌单计数。 */
@Composable
internal fun PlaylistMasthead(
    title: String,
    playlistCount: Int,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RollingPlaylistCount(playlistCount = playlistCount)
            action?.invoke()
        }
    }
}

/** 歌单计数：数字变化时上下滚动切换 */
@Composable
private fun RollingPlaylistCount(
    playlistCount: Int,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = playlistCount,
        transitionSpec = {
            val direction = if (targetState >= initialState) 1 else -1
            (
                slideInVertically { height -> direction * height / 2 } +
                    fadeIn(tween(durationMillis = 240))
            ) togetherWith
                (
                    slideOutVertically { height -> -direction * height / 2 } +
                        fadeOut(tween(durationMillis = 160))
                ) using SizeTransform(clip = false)
        },
        modifier = modifier,
        label = "playlistCountRoll",
    ) { count ->
        Text(
            text = stringResource(R.string.library_summary_playlists, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 浏览时整行打开详情，编辑时左侧滑入选择指示器。 */
@Composable
internal fun PlaylistRow(
    item: PlaylistWithCover,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showDivider: Boolean = false,
    selected: Boolean? = null,
) {
    val coverSize = if (compact) 40.dp else PlaylistRowCoverSize
    Row(
        modifier = modifier.fillMaxWidth().padding(start = LayoutTokens.MusicHeaderHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        // 组合封面在空闲时才淡入，先铺容器底色避免快速滚动时露出空洞
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(visible = selected != null) {
                Box(modifier = Modifier.padding(end = Spacing.Medium)) {
                    SelectIndicator(selected = selected == true)
                }
            }
            PlaylistCoverView(
                coverMediaStoreIds = item.coverMediaStoreIds,
                modifier =
                    Modifier
                        .size(coverSize)
                        .clip(Shapes.MediumCornerBasedShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }
        val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = coverSize + if (compact) Spacing.Small else Spacing.Large)
                    .drawBehind {
                        if (showDivider) {
                            val width = 0.5.dp.toPx()
                            val y = size.height - width / 2
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), width)
                        }
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.playlist.playlistName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.songs_count, item.songCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(
                visible = selected == null,
                modifier = Modifier.padding(end = LayoutTokens.MusicHeaderHorizontalPadding),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** 歌单空态：开放排版无卡片，音符轻盈浮动 */
@Composable
internal fun PlaylistsEmptyState(
    modifier: Modifier = Modifier,
    onCreate: (() -> Unit)? = null,
) {
    val floatTransition = rememberInfiniteTransition(label = "libraryEmptyFloat")
    val bob by floatTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "libraryEmptyBob",
    )
    Column(
        modifier = modifier.padding(top = Spacing.ExtraLarge, bottom = Spacing.Huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        translationY = bob * 5.dp.toPx()
                        rotationZ = bob * 6f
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
            text = stringResource(R.string.no_playlists_yet),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (onCreate == null) {
            Text(
                text = stringResource(R.string.create_first_playlist_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Button(onClick = onCreate) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringResource(R.string.create_playlist_title), modifier = Modifier.padding(start = Spacing.ExtraSmall))
            }
        }
    }
}
