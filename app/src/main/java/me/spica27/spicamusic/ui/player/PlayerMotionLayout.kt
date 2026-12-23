@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.constraintlayout.compose.ConstrainScope
import androidx.constraintlayout.compose.ConstraintSet
import androidx.constraintlayout.compose.Dimension
import androidx.constraintlayout.compose.ExperimentalMotionApi
import androidx.constraintlayout.compose.MotionLayout
import me.spica27.spicamusic.ui.theme.Spacing
import kotlin.math.abs

private const val PLAYER_FADE_END = .4f
private const val LYRICS_FADE_START = .55f

private const val COVER = "cover"
private const val INFO = "info"
private const val ACTIONS = "actions"
private const val PREVIEW = "preview"
private const val SEEK = "seek"
private const val TRANSPORT = "transport"
private const val BOTTOM = "bottom"
private const val HANDLE = "handle"
private const val HEADER = "header"
private const val LYRICS = "lyrics"

/** 同一组控件在播放和歌词两套约束之间移动。只在尺寸或字体变化时重建两端布局。 */
@OptIn(ExperimentalMotionApi::class)
@Composable
internal fun PlayerMotionLayout(
    progress: State<Float>,
    twoColumns: Boolean,
    compact: Boolean,
    hasDuration: Boolean,
    dragHandle: @Composable () -> Unit,
    cover: @Composable () -> Unit,
    songInfo: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    preview: @Composable () -> Unit,
    seek: @Composable (lyricsMode: Boolean, sliderHeight: Dp) -> Unit,
    transport: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    lyricsHeader: @Composable () -> Unit,
    lyrics: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier.widthIn(max = if (twoColumns) 1080.dp else 560.dp).fillMaxSize(),
    ) {
        val sizes =
            remember(maxWidth, maxHeight, twoColumns, compact, hasDuration, density, typography) {
                with(density) {
                    PlayerSizes(
                        width = maxWidth,
                        height = maxHeight,
                        wide = twoColumns && maxWidth >= 480.dp,
                        compact = compact,
                        hasDuration = hasDuration,
                        infoHeight =
                            maxOf(
                                56.dp,
                                typography.titleLarge.lineHeight.toDp() + typography.titleMedium.lineHeight.toDp() + Spacing.ExtraSmall,
                            ),
                        previewHeight = maxOf(20.dp, typography.bodyMedium.lineHeight.toDp()) + Spacing.Small,
                        timeHeight = typography.labelMedium.lineHeight.toDp() + Spacing.Medium,
                    )
                }
            }
        val player = remember(sizes) { sizes.constraints(expanded = false) }
        val expanded = remember(sizes) { sizes.constraints(expanded = true) }
        // 短窗口只滚动超出可视区的部分。约束画布保持原高，歌词展开时逐步收回多余的滚动范围。
        val scroll =
            if (sizes.layoutHeight > maxHeight) {
                Modifier
                    .verticalScroll(rememberScrollState())
                    .height(lerp(sizes.layoutHeight, sizes.lyricsHeight, progress.value))
                    .wrapContentHeight(Alignment.Top, unbounded = true)
            } else {
                Modifier
            }
        val showPlayer by remember(progress) { derivedStateOf { progress.value < PLAYER_FADE_END } }
        val showLyrics by remember(progress) { derivedStateOf { progress.value > LYRICS_FADE_START } }
        val lyricsSeek by remember(progress) { derivedStateOf { progress.value >= .5f } }
        val playerFade = Modifier.graphicsLayer { alpha = (1f - progress.value / PLAYER_FADE_END).coerceIn(0f, 1f) }
        val lyricsFade = Modifier.graphicsLayer { alpha = lyricsAlpha(progress.value) }
        MotionLayout(
            start = player,
            end = expanded,
            progress = progress.value,
            modifier = scroll.fillMaxWidth().height(sizes.layoutHeight),
        ) {
            // 阅读区在两端的测量边界相同，裁剪揭示正文，避免 LazyColumn 在动画中重新定位当前行。
            Box(
                Modifier.layoutId(LYRICS).then(lyricsFade).drawWithContent {
                    clipRect(top = size.height * (1f - lyricsAlpha(progress.value))) { this@drawWithContent.drawContent() }
                },
            ) {
                if (showLyrics) lyrics()
            }
            Box(Modifier.layoutId(HEADER).then(lyricsFade), contentAlignment = Alignment.Center) {
                if (showLyrics) lyricsHeader()
            }
            Box(Modifier.layoutId(HANDLE).then(playerFade)) {
                if (showPlayer) dragHandle()
            }
            Box(Modifier.layoutId(COVER), contentAlignment = Alignment.Center) { cover() }
            Box(Modifier.layoutId(INFO), contentAlignment = Alignment.CenterStart) { songInfo() }
            Box(Modifier.layoutId(ACTIONS).then(playerFade), contentAlignment = Alignment.Center) {
                if (showPlayer) actions()
            }
            Box(Modifier.layoutId(PREVIEW).then(playerFade)) {
                if (showPlayer) preview()
            }
            Box(
                Modifier.layoutId(SEEK).graphicsLayer { alpha = abs(progress.value * 2f - 1f) },
                contentAlignment = Alignment.Center,
            ) {
                seek(lyricsSeek, sizes.sliderHeight)
            }
            Box(Modifier.layoutId(TRANSPORT), contentAlignment = Alignment.Center) { transport() }
            Box(Modifier.layoutId(BOTTOM).then(playerFade)) {
                if (showPlayer) bottomBar()
            }
        }
    }
}

private fun lyricsAlpha(progress: Float): Float = ((progress - LYRICS_FADE_START) / (1f - LYRICS_FADE_START)).coerceIn(0f, 1f)

private class PlayerSizes(
    width: Dp,
    height: Dp,
    val wide: Boolean,
    compact: Boolean,
    hasDuration: Boolean,
    val infoHeight: Dp,
    val previewHeight: Dp,
    timeHeight: Dp,
) {
    val sliderHeight = if (compact) 56.dp else 80.dp
    val seekHeight = sliderHeight + timeHeight
    val lyricsSeekHeight = if (hasDuration) 48.dp else 0.dp
    val headerHeight = infoHeight + if (height < 600.dp) 8.dp else 24.dp
    val smallCover = if (height < 600.dp) 44.dp else 52.dp
    val wideLyrics = wide && width >= 640.dp
    val headerCover = !wideLyrics || height < 600.dp
    val bottomPadding = if (compact) Spacing.Small else Spacing.Large
    val bottomGap = if (compact) Spacing.Medium else Spacing.ExtraLarge
    val seekGap = if (compact) Spacing.Small else Spacing.Large
    val previewGap = if (compact) Spacing.ExtraSmall else Spacing.Medium
    val handleHeight = 48.dp
    val transportHeight = 56.dp
    val bottomHeight = 48.dp
    val infoUnderCover = !wide || compact
    val lyricsControlsHeight = bottomPadding + transportHeight + lyricsSeekHeight + Spacing.Small
    private val infoBlock = infoHeight + previewHeight + previewGap
    private val controlsBlock = bottomPadding + bottomHeight + bottomGap + transportHeight + seekGap + seekHeight
    private val rightColumnHeight = controlsBlock + if (infoUnderCover) 0.dp else infoBlock
    private val minimumPlayerHeight =
        if (wide) {
            handleHeight + maxOf(rightColumnHeight, infoBlock + 80.dp)
        } else {
            handleHeight + controlsBlock + infoBlock + 80.dp
        }

    // 极短窗口或大字号下允许整组控件滚动，避免封面和标题被挤到屏幕外。
    val lyricsHeight = maxOf(height, headerHeight + lyricsControlsHeight + 80.dp)
    val layoutHeight = maxOf(minimumPlayerHeight, lyricsHeight)
    val lyricsBottomInset = layoutHeight - lyricsHeight
    val playerBottom = bottomPadding + if (wide) (layoutHeight - handleHeight - rightColumnHeight) / 2 else 0.dp

    // 右栏至少容纳 5 个 48dp 按钮、组内间距和两侧边距。
    val split = if (wide) minOf(width / 2, width - 284.dp) else width
}

private fun PlayerSizes.constraints(expanded: Boolean) =
    ConstraintSet {
        val cover = createRefFor(COVER)
        val info = createRefFor(INFO)
        val actions = createRefFor(ACTIONS)
        val preview = createRefFor(PREVIEW)
        val seek = createRefFor(SEEK)
        val transport = createRefFor(TRANSPORT)
        val bottomBar = createRefFor(BOTTOM)
        val handle = createRefFor(HANDLE)
        val header = createRefFor(HEADER)
        val lyrics = createRefFor(LYRICS)
        val divider = createGuidelineFromStart(split)

        fun ConstrainScope.controlsWidth() {
            start.linkTo(if (wide && !expanded) divider else parent.start, Spacing.Large)
            end.linkTo(if (wideLyrics && expanded) divider else parent.end, Spacing.Large)
            width = Dimension.fillToConstraints
        }

        constrain(handle) {
            top.linkTo(parent.top)
            width = Dimension.matchParent
            height = Dimension.value(handleHeight)
        }
        constrain(header) {
            start.linkTo(parent.start, Spacing.Small)
            end.linkTo(if (wideLyrics) divider else parent.end, Spacing.Small)
            top.linkTo(parent.top)
            width = Dimension.fillToConstraints
            height = Dimension.value(headerHeight)
        }
        constrain(lyrics) {
            start.linkTo(if (wideLyrics) divider else parent.start)
            end.linkTo(parent.end)
            top.linkTo(if (wideLyrics) parent.top else header.bottom)
            bottom.linkTo(parent.bottom, lyricsBottomInset + if (wideLyrics) 0.dp else lyricsControlsHeight)
            width = Dimension.fillToConstraints
            height = Dimension.fillToConstraints
        }
        constrain(bottomBar) {
            controlsWidth()
            bottom.linkTo(parent.bottom, if (expanded) 0.dp else playerBottom)
            height = Dimension.value(bottomHeight)
        }
        constrain(transport) {
            controlsWidth()
            if (expanded) bottom.linkTo(parent.bottom, lyricsBottomInset + bottomPadding) else bottom.linkTo(bottomBar.top, bottomGap)
            height = Dimension.value(transportHeight)
        }
        constrain(seek) {
            controlsWidth()
            bottom.linkTo(transport.top, if (expanded) Spacing.Small else seekGap)
            height = Dimension.value(if (expanded) lyricsSeekHeight else seekHeight)
        }
        constrain(preview) {
            start.linkTo(if (wide && !infoUnderCover) divider else parent.start, Spacing.Large)
            end.linkTo(if (wide && infoUnderCover) divider else parent.end, Spacing.Large)
            if (wide && infoUnderCover) bottom.linkTo(parent.bottom, bottomPadding) else bottom.linkTo(seek.top, previewGap)
            width = Dimension.fillToConstraints
            height = Dimension.value(previewHeight)
        }
        constrain(actions) {
            end.linkTo(if (wide && infoUnderCover) divider else parent.end, Spacing.Large)
            centerVerticallyTo(info)
            width = Dimension.value(96.dp)
            height = Dimension.value(48.dp)
        }
        constrain(info) {
            if (expanded) {
                start.linkTo(if (headerCover) cover.end else header.start, if (headerCover) Spacing.Medium else 56.dp)
                end.linkTo(header.end, 56.dp)
                centerVerticallyTo(header)
            } else {
                start.linkTo(if (wide && !infoUnderCover) divider else parent.start, Spacing.Large)
                end.linkTo(actions.start, Spacing.Small)
                bottom.linkTo(preview.top)
            }
            width = Dimension.fillToConstraints
            height = Dimension.value(infoHeight)
        }
        constrain(cover) {
            if (expanded && headerCover) {
                start.linkTo(header.start, 48.dp)
                centerVerticallyTo(header)
                width = Dimension.value(smallCover)
                height = Dimension.value(smallCover)
            } else {
                start.linkTo(parent.start, Spacing.Large)
                end.linkTo(if (wide) divider else parent.end, Spacing.Large)
                top.linkTo(if (expanded) header.bottom else handle.bottom)
                when {
                    expanded -> bottom.linkTo(seek.top, Spacing.Large)
                    infoUnderCover -> bottom.linkTo(info.top, bottomGap)
                    else -> bottom.linkTo(parent.bottom, bottomPadding)
                }
                width = Dimension.fillToConstraints
                height = Dimension.fillToConstraints
            }
        }
    }
