package me.spica27.spicamusic.ui.widget

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.getSentenceContent
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.ui.theme.Shapes
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ==================== 常量 ====================

/** 歌词排版与动效参数。时间以毫秒计，文字本身的不透明度还会受整行淡入淡出的影响。 */
private object LyricUIConstants {
    /** 歌词行没有可显示的正文时使用的占位文字。 */
    const val EMPTY_WORD_PLACEHOLDER = " · · · "

    /** 歌词列表的水平内边距，也是拖动预览控件的末端留白（dp）。 */
    const val SEEK_PREVIEW_END_PADDING = 16

    /** 歌词行退出高亮后恢复到的缩放倍数。 */
    const val INACTIVE_SCALE = 1f

    // 行切换动效参数

    /** 两行紧接或重叠时，滚动到下一行的最短时长。 */
    const val LINE_MOVE_MIN_DURATION_MS = 480
    /** 切行位移的最长时长。上一行缺少结束时间时也使用此值。 */
    const val LINE_MOVE_MAX_DURATION_MS = 750
    /** 上一行结束到下一行开始的间隔下限，低于此值时采用最短位移时长。 */
    const val LINE_GAP_MIN_MS = 200L
    /** 行间隔上限，两端阈值之间的位移时长按间隔线性插值。 */
    const val LINE_GAP_MAX_MS = 750L

    /** 当前行下方第一行的位移延迟，后续各行的延迟增量逐行递减。 */
    const val LINE_STAGGER_UNIT_MS = 25f
    /** 参与错峰计算的最大行距，超过这一行距的歌词使用相同延迟。 */
    const val LINE_STAGGER_MAX_DISTANCE = 4

    /** 普通逐行歌词进入高亮后，开始放大前的等待时间。 */
    const val ACTIVE_SCALE_DELAY_MS = 150
    /** 普通逐行歌词放大到当前行尺寸的时长。 */
    const val ACTIVE_SCALE_DURATION_MS = 500
    /** 普通逐行歌词退出高亮后，开始缩小前的等待时间。 */
    const val INACTIVE_SCALE_DELAY_MS = 50
    /** 普通逐行歌词恢复原始尺寸的时长。 */
    const val INACTIVE_SCALE_DURATION_MS = 350
    /** 普通逐行歌词进入高亮后，开始提亮前的等待时间。 */
    const val ACTIVE_ALPHA_DELAY_MS = 250
    /** 普通逐行歌词过渡到完全不透明的时长。 */
    const val ACTIVE_ALPHA_DURATION_MS = 250
    /** 普通逐行歌词退出高亮后，开始变暗前的等待时间。 */
    const val INACTIVE_ALPHA_DELAY_MS = 250
    /** 普通逐行歌词过渡到目标透明度的时长。 */
    const val INACTIVE_ALPHA_DURATION_MS = 350

    /** 逐字行退出高亮前的停留时间。拖动预览或下一句间隔过短时跳过。 */
    const val WORD_LINE_HOLD_MS = 90

    /** 与当前行的距离每增加一行，整行不透明度减少的量。 */
    const val EMPHASIS_FACTOR = 0.18f
    /** 远处歌词行的不透明度下限，保证仍能辨认上下文。 */
    const val MIN_EMPHASIS = 0.35f
    /** 行模糊半径的基准值（dp），实际半径按整行不透明度的下降幅度计算。 */
    const val MAX_BLUR_RADIUS = 6f

    /** 手动滚动停止后，保留时间预览和跳转按钮的时长。 */
    const val SEEK_OVERLAY_HIDE_DELAY = 450L

    /** 自动滚动时，目标行顶部距可见区域顶部的距离占可见高度的比例。 */
    const val SCROLL_VIEWPORT_OFFSET_RATIO = 0.28f

    // 逐字扫描使用两端的不透明度，蒙版在已唱和未唱之间连续过渡。

    /** 主句已唱部分的不透明度。 */
    const val WORD_SUNG_ALPHA = 1f
    /** 主句未唱部分的不透明度，也是逐字行退出高亮后的蒙版目标值。 */
    const val WORD_UNSUNG_ALPHA = 0.21f

    /** 逐字翻译已唱部分的不透明度。 */
    const val WORD_TRANSLATION_SUNG_ALPHA = 0.92f
    /** 逐字翻译未唱部分的不透明度。 */
    const val WORD_TRANSLATION_UNSUNG_ALPHA = 0.52f
    /** 逐字音译已唱部分的不透明度。 */
    const val WORD_TRANSLITERATION_SUNG_ALPHA = 0.91f
    /** 逐字音译未唱部分的不透明度。 */
    const val WORD_TRANSLITERATION_UNSUNG_ALPHA = 0.50f

    /** 伴唱正文已唱部分的不透明度，低于主句以区分声部。 */
    const val ACCOMPANIMENT_SUNG_ALPHA = 0.35f
    /** 伴唱正文未唱部分的不透明度。 */
    const val ACCOMPANIMENT_UNSUNG_ALPHA = 0.18f
    /** 伴唱翻译和音译的已唱不透明度，也用于没有逐字时间的伴唱辅助文字。 */
    const val ACCOMPANIMENT_SECONDARY_SUNG_ALPHA = 0.30f
    /** 伴唱翻译和音译未唱部分的不透明度。 */
    const val ACCOMPANIMENT_SECONDARY_UNSUNG_ALPHA = 0.16f

    /** 逐字行中没有独立时间轴的翻译文本不透明度。 */
    const val TRANSLATION_TEXT_ALPHA = 0.72f
    /** 逐字行中没有独立时间轴的音译文本不透明度。 */
    const val TRANSLITERATION_TEXT_ALPHA = 0.7f
    /** 普通逐行歌词处于高亮时的译文不透明度。 */
    const val ACTIVE_TRANSLATION_ALPHA = 0.85f
    /** 普通逐行歌词未高亮时的译文不透明度。 */
    const val INACTIVE_TRANSLATION_ALPHA = 0.8f
    /** 正文上方注音小字的不透明度。 */
    const val RUBY_TEXT_ALPHA = 0.68f

    /** 唱完后保留的垂直位移（dp），负值表示向上抬升。 */
    const val WORD_LIFT_DP = -1.5f

    /** 长音外发光达到峰值时的不透明度。 */
    const val WORD_GLOW_ALPHA = 0.3f
    /** 长音外发光的最大模糊半径（像素）。 */
    const val WORD_GLOW_BLUR_RADIUS = 16f

    /** 长音词放大时，蒙版在首行上方和末行下方额外覆盖的距离（像素）。 */
    const val MASK_ROW_OVERFLOW_PX = 16f

    /** 触发长音特效所需的最短整词时长。 */
    const val SLOW_WORD_MIN_DURATION_MS = 1_000L
    /** 平均每个字符的演唱时长还须超过此阈值，避免快速唱出的长单词触发特效。 */
    const val SLOW_WORD_CHAR_DURATION_THRESHOLD_MS = 200f
    /** 单个字符动画占整词时长的比例，剩余时间用于错开各字符的起点。 */
    const val SLOW_WORD_ANIMATION_DURATION_RATIO = 0.88f
    /** 长音字符相对原始尺寸的最大放大增量。 */
    const val SLOW_WORD_MAX_SCALE_INCREASE = 0.1f
    /** 字符向上越过基线的最大距离占浮动距离基准值的比例。 */
    const val SLOW_WORD_MAX_DIP = 0.5f
    /** 长音字符相对正文的浮动距离基准值（像素），独立于整词抬升。 */
    const val SLOW_WORD_MAX_FLOAT_OFFSET_PX = 4f

    /** 在伴唱开始前和结束后各延长的可见时间，为进出场动画留出余量。 */
    const val ACCOMPANIMENT_VISIBILITY_PADDING_MS = 600L
    /** 伴唱淡入淡出、缩放、滑动和展开收起共用的单次过渡时长。 */
    const val ACCOMPANIMENT_ANIMATION_DURATION_MS = 480

    /** 底部新歌词的初始下移距离。 */
    val BOTTOM_FLY_IN_OFFSET = 32.dp

    /** 在可见区域上下各多保留的布局高度，减少切行时歌词突然出现或消失。 */
    val KEEP_ALIVE_ZONE = 100.dp
}

// ==================== 行切换时序 ====================

/** 普通逐行歌词淡入和淡出共用的缓动曲线。 */
private val LyricLineAlphaEasing = CubicBezierEasing(0.39f, 0.575f, 0.565f, 1f)

/** 普通逐行歌词进入高亮时的放大动画，沿用切行位移的缓动曲线。 */
private val ActiveScaleSpec =
    tween<Float>(
        durationMillis = LyricUIConstants.ACTIVE_SCALE_DURATION_MS,
        delayMillis = LyricUIConstants.ACTIVE_SCALE_DELAY_MS,
        easing = LyricLineMoveEasing,
    )
/** 普通逐行歌词退出高亮时的缩小动画。 */
private val InactiveScaleSpec =
    tween<Float>(
        durationMillis = LyricUIConstants.INACTIVE_SCALE_DURATION_MS,
        delayMillis = LyricUIConstants.INACTIVE_SCALE_DELAY_MS,
        easing = LyricLineMoveEasing,
    )
/** 普通逐行歌词进入高亮时的淡入动画。 */
private val ActiveAlphaSpec =
    tween<Float>(
        durationMillis = LyricUIConstants.ACTIVE_ALPHA_DURATION_MS,
        delayMillis = LyricUIConstants.ACTIVE_ALPHA_DELAY_MS,
        easing = LyricLineAlphaEasing,
    )
/** 普通逐行歌词退出高亮时的淡出动画。 */
private val InactiveAlphaSpec =
    tween<Float>(
        durationMillis = LyricUIConstants.INACTIVE_ALPHA_DURATION_MS,
        delayMillis = LyricUIConstants.INACTIVE_ALPHA_DELAY_MS,
        easing = LyricLineAlphaEasing,
    )

/** 逐字行进入高亮时，缩放、已唱区域亮度、整行透明度和模糊同步过渡。 */
private val WordLineEnterSpec = tween<Float>(durationMillis = 450)
/** 正常切行时短暂保留末字的完整高亮，再同步淡出。 */
private val WordLineExitSpec = tween<Float>(durationMillis = 400, delayMillis = LyricUIConstants.WORD_LINE_HOLD_MS)
/** 快速切行或拖动预览时跳过停留，淡出时长保持不变。 */
private val WordLineFastExitSpec = tween<Float>(durationMillis = 400)

/** 计算当前行下方指定距离的位移延迟。 */
private fun lineStaggerDelayMillis(distanceBelow: Int): Int {
    val n = distanceBelow.coerceIn(0, LyricUIConstants.LINE_STAGGER_MAX_DISTANCE)
    if (n == 0) return 0
    return (LyricUIConstants.LINE_STAGGER_UNIT_MS * 0.25f * (5f * n - n * (n + 1) / 2f)).roundToInt()
}

/** 记录行切换时机、时长及指定时刻的演唱行。 */
private class LineTimeline private constructor(
    private val lines: List<LyricItem>,
    /** 进入第 i 行的位移时长。 */
    private val durationsMs: IntArray,
    /** 进入第 i 行的位移开始时刻，保持单调递增。 */
    private val transitionStartsMs: LongArray,
    /** 前 i 行的最晚结束时刻，用于缩小扫描范围。 */
    private val maxEndPrefixMs: LongArray,
) {
    /** 返回指定时刻对应的行，尚未开始时返回 Int.MAX_VALUE。 */
    fun indexAt(time: Long): Int {
        val index = transitionStartsMs.lastIndexAtOrBefore(time)
        return if (index < 0) Int.MAX_VALUE else index
    }

    fun durationAt(index: Int): Int = durationsMs.getOrElse(index) { LyricUIConstants.LINE_MOVE_MAX_DURATION_MS }

    /** 返回指定时刻正在演唱的逐字行，支持多行重叠。 */
    fun activeLinesAt(time: Long): Set<Int> {
        var index = lines.indexOfLastStartedAt(time)
        if (index < 0) return emptySet()
        val active = mutableSetOf<Int>()
        while (index >= 0 && maxEndPrefixMs[index] >= time) {
            if (lines[index].isActiveAt(time)) active += index
            index--
        }
        return active
    }

    companion object {
        fun of(lines: List<LyricItem>): LineTimeline {
            val durations = IntArray(lines.size)
            val starts = LongArray(lines.size)
            val maxEnds = LongArray(lines.size)
            var maxEnd = Long.MIN_VALUE
            for (index in lines.indices) {
                val line = lines[index]
                // 逐字行使用自身结束时间，普通行使用最长时长。
                val previousEnd = (lines.getOrNull(index - 1) as? LyricItem.WordsLyric)?.endTime
                val duration =
                    if (previousEnd ==
                        null
                    ) {
                        LyricUIConstants.LINE_MOVE_MAX_DURATION_MS
                    } else {
                        transitionDuration(line.time - previousEnd)
                    }
                durations[index] = duration
                starts[index] = line.time - duration
                // 提前后可能倒序，取单调上界保证二分查找有效。
                if (index > 0 && starts[index] < starts[index - 1]) starts[index] = starts[index - 1]
                maxEnd = max(maxEnd, (line as? LyricItem.WordsLyric)?.endTime ?: Long.MIN_VALUE)
                maxEnds[index] = maxEnd
            }
            return LineTimeline(lines, durations, starts, maxEnds)
        }

        /** 根据相邻行间隔计算位移时长。 */
        private fun transitionDuration(gapMs: Long): Int {
            val gap = gapMs.coerceIn(LyricUIConstants.LINE_GAP_MIN_MS, LyricUIConstants.LINE_GAP_MAX_MS)
            val fraction =
                (gap - LyricUIConstants.LINE_GAP_MIN_MS).toFloat() /
                    (LyricUIConstants.LINE_GAP_MAX_MS - LyricUIConstants.LINE_GAP_MIN_MS)
            return lerp(
                LyricUIConstants.LINE_MOVE_MIN_DURATION_MS.toFloat(),
                LyricUIConstants.LINE_MOVE_MAX_DURATION_MS.toFloat(),
                fraction,
            ).roundToInt()
        }
    }
}

/** 返回升序数组中最后一个不大于指定值的下标。 */
private fun LongArray.lastIndexAtOrBefore(value: Long): Int {
    var low = 0
    var high = lastIndex
    var result = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (this[mid] <= value) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

/** 返回按开始时刻排序的行列表中最后一个已开始的行。 */
private fun List<LyricItem>.indexOfLastStartedAt(time: Long): Int {
    var low = 0
    var high = lastIndex
    var result = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (this[mid].time <= time) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

// ==================== 显示模式 ====================

/** 歌词展示形态。 */
enum class LyricsDisplayMode {
    Fullscreen,
    Compact,
}

/** 歌词变体显示模式。 */
enum class LyricsVariantDisplayMode {
    First,
    All,
}

/** 歌词显示配置。 */
@Immutable
data class LyricsDisplayOptions(
    val translationMode: LyricsVariantDisplayMode = LyricsVariantDisplayMode.First,
    val transliterationMode: LyricsVariantDisplayMode = LyricsVariantDisplayMode.First,
    val preferredTranslationLanguage: String? = null,
    val preferredTransliterationLanguage: String? = null,
    val showRuby: Boolean = true,
    val showEmptyBeat: Boolean = false,
    val obscureObscene: Boolean = false,
    val showSongPart: Boolean = false,
    val showAgentLabel: Boolean = false,
)

/** 随展示形态变化的排版参数。 */
@Immutable
private data class LyricsUIStyle(
    val mainTextStyle: TextStyle,
    val translationTextStyle: TextStyle,
    val wordsTextStyle: TextStyle,
    val wordsTranslationTextStyle: TextStyle,
    val phoneticTextStyle: TextStyle,
    val rubyTextStyle: TextStyle,
    val accompanimentTextStyle: TextStyle,
    val activeScale: Float,
    val itemSpacing: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    /** 逐字扫描前沿的羽化宽度。 */
    val sweepFeather: Dp,
)

@Composable
private fun rememberLyricsUIStyle(displayMode: LyricsDisplayMode): LyricsUIStyle {
    val typography = MaterialTheme.typography
    return remember(typography, displayMode) {
        val mainFontWeight = FontWeight.W900
        when (displayMode) {
            LyricsDisplayMode.Fullscreen ->
                LyricsUIStyle(
                    mainTextStyle = typography.headlineMedium.copy(fontWeight = mainFontWeight),
                    translationTextStyle = typography.titleMedium,
                    wordsTextStyle = typography.headlineSmall.copy(fontWeight = mainFontWeight),
                    wordsTranslationTextStyle = typography.bodySmall,
                    phoneticTextStyle = typography.bodySmall,
                    rubyTextStyle = typography.labelSmall.copy(fontSize = 10.sp),
                    accompanimentTextStyle = typography.titleMedium,
                    activeScale = 1.12f,
                    itemSpacing = 12.dp,
                    horizontalPadding = 24.dp,
                    verticalPadding = 16.dp,
                    sweepFeather = 30.dp,
                )

            LyricsDisplayMode.Compact ->
                LyricsUIStyle(
                    mainTextStyle = typography.titleLarge.copy(fontWeight = mainFontWeight),
                    translationTextStyle = typography.bodyMedium,
                    wordsTextStyle = typography.titleLarge.copy(fontWeight = mainFontWeight),
                    wordsTranslationTextStyle = typography.bodySmall,
                    phoneticTextStyle = typography.labelSmall,
                    rubyTextStyle = typography.labelSmall.copy(fontSize = 8.sp),
                    accompanimentTextStyle = typography.bodyMedium,
                    activeScale = 1.06f,
                    itemSpacing = 6.dp,
                    horizontalPadding = 16.dp,
                    verticalPadding = 8.dp,
                    sweepFeather = 18.dp,
                )
        }
    }
}

// ==================== 主组件 ====================

/** 歌词显示组件，支持逐行、逐字高亮、拖动定位和点按跳转。 */
@Composable
fun LyricsUI(
    modifier: Modifier = Modifier,
    lyric: ImmutableList<LyricItem>,
    currentTimeProvider: () -> Long,
    displayMode: LyricsDisplayMode = LyricsDisplayMode.Fullscreen,
    displayOptions: LyricsDisplayOptions = LyricsDisplayOptions(),
    isSynced: Boolean = true,
    onSeekToTime: (Long) -> Unit = {},
) {
    val lyricLines = remember(lyric) { lyric.sortedBy { it.time } }

    if (lyricLines.isEmpty()) {
        EmptyLyricState(modifier)
        return
    }

    // 无时间戳歌词静态展示，不高亮、不跟随、不可跳转。
    if (!isSynced) {
        PlainLyricsList(
            modifier = modifier,
            lines = lyricLines,
            displayMode = displayMode,
            displayOptions = displayOptions,
        )
        return
    }

    val style = rememberLyricsUIStyle(displayMode)
    val maxBlurPx = with(LocalDensity.current) { LyricUIConstants.MAX_BLUR_RADIUS.dp.toPx() }
    val blurEffects = remember(maxBlurPx) { LineBlurEffects(maxBlurPx) }
    val lazyListState = rememberLazyListState()
    var isAutoScrolling by remember { mutableStateOf(false) }
    val isManualScrolling by remember {
        derivedStateOf { lazyListState.isScrollInProgress && !isAutoScrolling }
    }
    var showSeekOverlay by remember { mutableStateOf(false) }
    // 首次显示精确定位，后续切换使用动画滚动。
    var hasSyncedInitialPosition by remember(lyricLines) { mutableStateOf(false) }
    // 将时间读取延后到派生状态和绘制阶段，避免驱动整个组件重组。
    val currentTimeProviderState = rememberUpdatedState(currentTimeProvider)
    val currentTimeState =
        remember {
            object : State<Long> {
                override val value: Long
                    get() = currentTimeProviderState.value()
            }
        }
    // 滚动按时间表提前开始，逐字高亮仍使用真实时间。
    val timeline = remember(lyricLines) { LineTimeline.of(lyricLines) }
    val playingIndex by remember(timeline) {
        derivedStateOf { timeline.indexAt(currentTimeState.value) }
    }
    val activeLineIndices by remember(timeline) {
        derivedStateOf { timeline.activeLinesAt(currentTimeState.value) }
    }
    val voiceIds =
        remember(lyricLines) {
            lyricLines
                .flatMap { it.voiceAgents() }
                .map { it.id }
                .distinct()
        }
    val voiceIndexById =
        remember(voiceIds) {
            voiceIds.withIndex().associate { (index, id) -> id to index }
        }

    // 仅长音词逐字符测量，其余词交给文本排版；关闭测量缓存以隔离字符阴影状态。
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)

    val previewIndex by remember(lyricLines) {
        derivedStateOf {
            val layoutInfo = lazyListState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset) + (layoutInfo.viewportSize.height / 2)
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                playingIndex
            } else {
                visible
                    .minByOrNull { item ->
                        val itemCenter = item.offset + item.size / 2
                        abs(itemCenter - viewportCenter)
                    }?.index ?: playingIndex
            }
        }
    }

    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.isScrollInProgress }.collectLatest { inProgress ->
            if (inProgress && !isAutoScrolling) {
                // 用户手动定位后，后续切换直接使用动画滚动。
                hasSyncedInitialPosition = true
                showSeekOverlay = true
            } else if (!inProgress) {
                if (!isAutoScrolling) {
                    delay(LyricUIConstants.SEEK_OVERLAY_HIDE_DELAY)
                }
                showSeekOverlay = false
                isAutoScrolling = false
            }
        }
    }

    LookaheadScope {
        BoxWithConstraints(modifier = modifier) {
            val colorScheme = MaterialTheme.colorScheme
            val density = LocalDensity.current
            // 选择线位于视口中央，边缘歌词保留半个视口空白。
            val selectionPadding = with(density) { constraints.maxHeight.toDp() / 2 }
            val playbackAnchorOffsetPx =
                constraints.maxHeight * LyricUIConstants.SCROLL_VIEWPORT_OFFSET_RATIO
            val bottomFlyInOffsetPx = with(density) { LyricUIConstants.BOTTOM_FLY_IN_OFFSET.roundToPx() }
            val keepAliveZone = LyricUIConstants.KEEP_ALIVE_ZONE
            val keepAliveZonePx = with(density) { keepAliveZone.toPx() }

            LaunchedEffect(playingIndex, showSeekOverlay, lyricLines) {
                val target = playingIndex
                if (showSeekOverlay || target == Int.MAX_VALUE || target !in lyricLines.indices) {
                    return@LaunchedEffect
                }
                isAutoScrolling = true
                try {
                    if (hasSyncedInitialPosition) {
                        lazyListState.syncToLyricIndex(
                            targetIndex = target,
                            anchorOffsetPx = (playbackAnchorOffsetPx + keepAliveZonePx).roundToInt(),
                        )
                    } else {
                        // 首次同步直接精确跳转，避免动画估算误差。
                        lazyListState.snapToLyricIndex(
                            targetIndex = target,
                            anchorOffsetPx = (playbackAnchorOffsetPx + keepAliveZonePx).roundToInt(),
                        )
                    }
                    hasSyncedInitialPosition = true
                } finally {
                    isAutoScrolling = false
                }
            }

            val highlightedIndex = if (showSeekOverlay) previewIndex else playingIndex
            // 当前行切换时长及下方各行的错峰延迟。
            val lineMoveDurationMillis = timeline.durationAt(playingIndex)

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val extraHeightPx = (keepAliveZone * 2).roundToPx()
                            val placeable =
                                measurable.measure(
                                    constraints.copy(maxHeight = constraints.maxHeight + extraHeightPx),
                                )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, -keepAliveZone.roundToPx())
                            }
                        },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(style.itemSpacing),
                contentPadding =
                    PaddingValues(
                        vertical = selectionPadding + keepAliveZone,
                        horizontal = LyricUIConstants.SEEK_PREVIEW_END_PADDING.dp,
                    ),
                state = lazyListState,
            ) {
                itemsIndexed(
                    items = lyricLines,
                    key = { _, line -> line.key },
                    contentType = { _, line -> line::class },
                ) { index, line ->
                    val isActive =
                        index == highlightedIndex ||
                            (!showSeekOverlay && index in activeLineIndices)
                    val distanceFromActive = if (isActive) 0 else calculateDistance(index, highlightedIndex)
                    val emphasis = calculateEmphasis(distanceFromActive)
                    val staggerDelayMillis =
                        if (playingIndex in lyricLines.indices && index > playingIndex) {
                            lineStaggerDelayMillis(index - playingIndex)
                        } else {
                            0
                        }
                    val songPart = line.songPartLabel()
                    val previousSongPart = lyricLines.getOrNull(index - 1)?.songPartLabel()
                    val showSongPart =
                        displayOptions.showSongPart &&
                            !songPart.isNullOrBlank() &&
                            songPart != previousSongPart
                    val placementModifier =
                        Modifier.linePlacement(
                            lookaheadScope = this@LookaheadScope,
                            itemKey = line.key,
                            isManualScrolling = isManualScrolling,
                            durationMillis = lineMoveDurationMillis,
                            delayMillis = staggerDelayMillis,
                            initialOffsetY =
                                if (index > playingIndex) bottomFlyInOffsetPx else 0,
                        )

                    val lineAgents = line.voiceAgents()
                    val lineVoiceIndex = lineAgents.firstOrNull()?.id?.let(voiceIndexById::get)
                    val lineAccent =
                        if (voiceIds.size > 1) voiceAccent(lineVoiceIndex, colorScheme) else null
                    val alignEnd = lineVoiceIndex?.let(::voiceAlignEnd) == true
                    when (line) {
                        is LyricItem.NormalLyric -> {
                            val scaleState =
                                animateFloatAsState(
                                    targetValue = if (isActive) style.activeScale else LyricUIConstants.INACTIVE_SCALE,
                                    label = "lyricScale",
                                    animationSpec = if (isActive) ActiveScaleSpec else InactiveScaleSpec,
                                )
                            val alphaState =
                                animateFloatAsState(
                                    targetValue = emphasis,
                                    label = "lyricAlpha",
                                    animationSpec = if (isActive) ActiveAlphaSpec else InactiveAlphaSpec,
                                )
                            LyricLine(
                                lyric = line,
                                isActive = isActive,
                                alphaProvider = { alphaState.value },
                                scaleProvider = { scaleState.value },
                                blurRadius = ((1f - emphasis) * LyricUIConstants.MAX_BLUR_RADIUS).dp,
                                style = style,
                                voiceAccent = lineAccent,
                                alignEnd = alignEnd,
                                agents = lineAgents,
                                showSongPart = showSongPart,
                                songPart = songPart,
                                displayOptions = displayOptions,
                                modifier = placementModifier,
                            )
                        }
                        is LyricItem.WordsLyric -> {
                            val nextStart = lyricLines.getOrNull(index + 1)?.time
                            val spec =
                                when {
                                    isActive -> WordLineEnterSpec
                                    showSeekOverlay ||
                                        (nextStart != null && nextStart - line.endTime < LyricUIConstants.WORD_LINE_HOLD_MS) -> WordLineFastExitSpec
                                    else -> WordLineExitSpec
                                }
                            val activeProgress =
                                animateFloatAsState(
                                    targetValue = if (isActive) 1f else 0f,
                                    animationSpec = spec,
                                    label = "lyricSungLit",
                                )
                            val alphaState =
                                animateFloatAsState(
                                    targetValue = emphasis,
                                    animationSpec = spec,
                                    label = "lyricEmphasis",
                                )
                            WordsLyricLine(
                                lyric = line,
                                currentTimeState = currentTimeState,
                                litFractionState = activeProgress,
                                alphaState = alphaState,
                                blurEffects = blurEffects,
                                style = style,
                                textMeasurer = textMeasurer,
                                agents = lineAgents,
                                voiceAccent = lineAccent,
                                alignEnd = alignEnd,
                                voiceIndexById = voiceIndexById,
                                colorScheme = colorScheme,
                                showSongPart = showSongPart,
                                songPart = songPart,
                                displayOptions = displayOptions,
                                modifier = placementModifier,
                            )
                        }
                    }
                }
                item {
                    Spacer(
                        modifier = Modifier.height(200.dp),
                    )
                }
            }

            if (showSeekOverlay) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                )
            }

            AnimatedVisibility(
                modifier = Modifier.align(Alignment.CenterEnd),
                visible = showSeekOverlay && previewIndex in lyricLines.indices,
                enter = materialSharedAxisXIn(true),
                exit = materialSharedAxisXOut(true),
            ) {
                val previewLine = lyricLines.getOrNull(previewIndex)
                if (previewLine != null) {
                    SeekPreview(
                        timeText = formatLyricTime(previewLine.time),
                        onSeek = { onSeekToTime(previewLine.time) },
                    )
                }
            }
        }
    }
}

// ==================== 辅助组件 ====================

/** 展示无时间戳的纯文本歌词。 */
@Composable
private fun PlainLyricsList(
    modifier: Modifier = Modifier,
    lines: List<LyricItem>,
    displayMode: LyricsDisplayMode,
    displayOptions: LyricsDisplayOptions,
) {
    val style = rememberLyricsUIStyle(displayMode)
    val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(style.itemSpacing),
        contentPadding =
            PaddingValues(
                horizontal = style.horizontalPadding,
                vertical = style.verticalPadding,
            ),
    ) {
        itemsIndexed(
            items = lines,
            key = { _, line -> line.key },
            contentType = { _, line -> line::class },
        ) { _, line ->
            val content =
                when (line) {
                    is LyricItem.NormalLyric -> line.content
                    is LyricItem.WordsLyric ->
                        line
                            .wordsForDisplay(displayOptions.obscureObscene)
                            .joinToString(separator = "") { it.content }
                            .ifBlank { line.getSentenceContent() }
                }.ifBlank { LyricUIConstants.EMPTY_WORD_PLACEHOLDER }
            Text(
                text = content,
                style = style.mainTextStyle,
                color = textColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 展示空歌词状态。 */
@Composable
private fun EmptyLyricState(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.no_lyrics),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
    }
}

// ==================== 普通歌词 ====================

/** 创建歌词行的模糊效果。 */
@Composable
private fun rememberLineBlurEffect(blurRadius: Dp): RenderEffect? {
    val density = LocalDensity.current
    return remember(blurRadius, density) {
        val radiusPx = with(density) { blurRadius.toPx() }
        if (radiusPx > 0f) BlurEffect(radiusPx, radiusPx, TileMode.Decal) else null
    }
}

/** 计算行缩放锚点，固定在文字对齐边的中部。 */
private fun lineTransformOrigin(
    alignEnd: Boolean,
    paddingFraction: Float,
): TransformOrigin =
    TransformOrigin(
        pivotFractionX = if (alignEnd) 1f - paddingFraction else paddingFraction,
        pivotFractionY = 0.5f,
    )

/** 展示普通歌词行。 */
@Composable
private fun LyricLine(
    lyric: LyricItem.NormalLyric,
    isActive: Boolean,
    alphaProvider: () -> Float,
    scaleProvider: () -> Float,
    blurRadius: Dp,
    style: LyricsUIStyle,
    voiceAccent: Color?,
    alignEnd: Boolean,
    agents: List<LyricItem.Agent>,
    showSongPart: Boolean,
    songPart: String?,
    displayOptions: LyricsDisplayOptions,
    modifier: Modifier = Modifier,
) {
    val inactiveTextColor = MaterialTheme.colorScheme.onSurface
    val activeTextColor = voiceAccent ?: MaterialTheme.colorScheme.onSurface
    val horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    val textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
    val blurEffect = rememberLineBlurEffect(blurRadius)

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.alpha = alphaProvider()
                    val scale = scaleProvider()
                    scaleX = scale
                    scaleY = scale
                    // 绕对齐边缩放，保持对齐边位置不变。
                    transformOrigin =
                        lineTransformOrigin(
                            alignEnd = alignEnd,
                            paddingFraction = if (size.width > 0f) style.horizontalPadding.toPx() / size.width else 0f,
                        )
                    renderEffect = blurEffect
                }.padding(
                    horizontal = style.horizontalPadding,
                    vertical = style.verticalPadding,
                ),
    ) {
        if (showSongPart || (displayOptions.showAgentLabel && agents.hasUsefulLabels())) {
            LineContextLabel(
                songPart = songPart.takeIf { showSongPart },
                agents = agents.takeIf { displayOptions.showAgentLabel },
                textAlign = textAlign,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Text(
            text = lyric.content.ifBlank { LyricUIConstants.EMPTY_WORD_PLACEHOLDER },
            style = style.mainTextStyle,
            color = if (isActive) activeTextColor else inactiveTextColor,
            textAlign = textAlign,
            overflow = TextOverflow.Ellipsis,
        )

        val translations =
            lyric.translationVariantsFor(
                displayOptions.translationMode,
                displayOptions.preferredTranslationLanguage,
            )
        translations.forEach { translation ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = translation.content,
                style = style.translationTextStyle,
                color =
                    if (isActive) {
                        activeTextColor.copy(alpha = LyricUIConstants.ACTIVE_TRANSLATION_ALPHA)
                    } else {
                        inactiveTextColor.copy(alpha = LyricUIConstants.INACTIVE_TRANSLATION_ALPHA)
                    },
                textAlign = textAlign,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!lyric.phonetic.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lyric.phonetic!!,
                style = style.phoneticTextStyle,
                color = (if (isActive) activeTextColor else inactiveTextColor).copy(alpha = 0.72f),
                textAlign = textAlign,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ==================== 逐字歌词 ====================

/** 用整词时长超出字符时长阈值总和的秒数计算长音强度，缩放和浮动分别限制峰值。 */
private fun slowWordAnimationIntensity(word: LyricItem.WordsLyric.WordWithTiming): Float {
    val characterCount = word.content.length
    val duration = word.endTime - word.startTime
    if (
        characterCount == 0 ||
        duration < LyricUIConstants.SLOW_WORD_MIN_DURATION_MS ||
        duration.toFloat() / characterCount <= LyricUIConstants.SLOW_WORD_CHAR_DURATION_THRESHOLD_MS ||
        word.content.shouldUseSimpleWordAnimation()
    ) {
        return 0f
    }

    return (
        duration -
            LyricUIConstants.SLOW_WORD_CHAR_DURATION_THRESHOLD_MS * characterCount
    ) / 1_000f
}

private fun slowWordScaleAmplitude(word: LyricItem.WordsLyric.WordWithTiming): Float =
    (LyricUIConstants.SLOW_WORD_MAX_SCALE_INCREASE * slowWordAnimationIntensity(word))
        .coerceIn(0f, LyricUIConstants.SLOW_WORD_MAX_SCALE_INCREASE)

private fun slowWordDipAmplitude(word: LyricItem.WordsLyric.WordWithTiming): Float =
    (LyricUIConstants.SLOW_WORD_MAX_DIP * slowWordAnimationIntensity(word))
        .coerceIn(0f, LyricUIConstants.SLOW_WORD_MAX_DIP)

/** 将整词进度换算为单个字符的进度。多字符依次启动，单字符的动画居中播放。 */
private fun slowWordCharacterAnimationProgress(
    word: LyricItem.WordsLyric.WordWithTiming,
    wordProgress: Float,
    characterIndex: Int,
    characterCount: Int,
): Float {
    if (characterCount == 0) return 1f

    val duration = (word.endTime - word.startTime).coerceAtLeast(1L).toFloat()
    val animationDuration = duration * LyricUIConstants.SLOW_WORD_ANIMATION_DURATION_RATIO
    val characterRatio =
        if (characterCount > 1) characterIndex.toFloat() / (characterCount - 1) else 0.5f
    val startOffset = (duration - animationDuration) * characterRatio
    return ((wordProgress * duration - startOffset) / animationDuration).coerceIn(0f, 1f)
}

private fun slowWordCharacterScale(
    animationProgress: Float,
    amplitude: Float,
): Float {
    if (amplitude <= 0f) return 1f

    return 1f + amplitude * lyricPulse(animationProgress)
}

private fun slowWordCharacterFloatOffset(
    animationProgress: Float,
    dipAmplitude: Float,
): Float {
    if (dipAmplitude <= 0f) return 0f
    // 从原来的下沉起点平滑抬升，越过基线后再平稳回落。
    val offset =
        if (animationProgress < 0.6f) {
            lerp(1f, -dipAmplitude, smoothStep(animationProgress / 0.6f))
        } else {
            lerp(-dipAmplitude, 0f, smoothStep((animationProgress - 0.6f) / 0.4f))
        }
    return LyricUIConstants.SLOW_WORD_MAX_FLOAT_OFFSET_PX * offset
}

/** 判断去除空白和标点后各字符所属的书写系统。 */
private fun String.significantScripts(): List<Character.UnicodeScript> =
    filterNot { it.isWhitespace() || it.isLyricPunctuation() }
        .map { Character.UnicodeScript.of(it.code) }

/** 汉字和平假名、片假名，与下方单独判断的韩文一起使用整词动画。 */
private val CjkScripts =
    setOf(
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
    )

private fun String.shouldUseSimpleWordAnimation(): Boolean {
    val scripts = significantScripts()
    if (scripts.isEmpty()) return false

    val isPureCjk = scripts.all { it in CjkScripts || it == Character.UnicodeScript.HANGUL }
    return isPureCjk ||
        scripts.any {
            it == Character.UnicodeScript.ARABIC || it == Character.UnicodeScript.DEVANAGARI
        }
}

private fun Char.isLyricPunctuation(): Boolean =
    when (Character.getType(this)) {
        Character.CONNECTOR_PUNCTUATION.toInt(),
        Character.DASH_PUNCTUATION.toInt(),
        Character.END_PUNCTUATION.toInt(),
        Character.FINAL_QUOTE_PUNCTUATION.toInt(),
        Character.INITIAL_QUOTE_PUNCTUATION.toInt(),
        Character.OTHER_PUNCTUATION.toInt(),
        Character.START_PUNCTUATION.toInt(),
        -> true

        else -> false
    }

// ==================== 逐字扫描蒙版 ====================
// 词文本保持静态，由行图层在内容绘制后叠加横向渐变蒙版表示播放进度。

/** 登记蒙版宿主中的文本块和长音发光项。 */
private class SweepMaskRegistry(
    val litFraction: State<Float>,
) {
    var hostCoordinates: LayoutCoordinates? = null

    /** 文本块列表变化时触发宿主重绘。 */
    val blocks = mutableStateListOf<MaskBlock>()

    /** 长音词发光在扫描蒙版后单独叠加。 */
    val glows = mutableStateListOf<SlowWordGlow>()
}

/** 将当前节点注册为蒙版宿主，在内容绘制后叠加扫描蒙版。 */
private fun Modifier.sweepMaskHost(
    registry: SweepMaskRegistry,
    featherPx: Float,
): Modifier =
    onPlaced { registry.hostCoordinates = it }
        .drawWithContent {
            drawContent()
            drawSweepMasks(registry, featherPx)
            // 发光置于扫描蒙版之后，保持整词均匀晕开。
            drawSlowWordGlows(registry)
        }

/**
 * 一段逐字正文、译文或音译对应一个蒙版块。词的位置在排版时登记，绘制时换算到宿主坐标。
 * 同一布局内播放进度只改变渐变中心，无需逐帧重新分行。
 */
private class MaskBlock(
    val sweep: State<SweepPosition>,
    val dimAlpha: Float,
    private val rowOverflow: Float,
    private val words: List<LyricItem.WordsLyric.WordWithTiming>,
    private val lift: Float,
) {
    private val coordinates = arrayOfNulls<LayoutCoordinates>(words.size)
    private var cachedRuns: List<LyricSweepRun>? = null
    private var cachedWidth = 0f
    private var cachedFeather = 0f
    private var cachedRtl = false
    private var brush: Brush? = null
    private var brushColor = Color.Unspecified
    private var brushForward = true

    fun place(
        index: Int,
        position: LayoutCoordinates,
    ) {
        coordinates[index] = position
        invalidateLayout()
    }

    fun invalidateLayout() {
        cachedRuns = null
    }

    fun runs(
        host: LayoutCoordinates,
        width: Float,
        feather: Float,
        rtl: Boolean,
    ): List<LyricSweepRun> {
        // 切换全屏和紧凑模式会改变羽化宽度，同时影响画笔和首尾词的扫描范围。
        if (cachedFeather != feather) {
            cachedFeather = feather
            brush = null
            invalidateLayout()
        }
        if (cachedWidth == width && cachedRtl == rtl) cachedRuns?.let { return it }
        cachedWidth = width
        cachedRtl = rtl
        cachedRuns = null
        val boxes =
            List(words.size) { index ->
                val word = coordinates[index]?.takeIf { it.isAttached } ?: return emptyList()
                host.localBoundingBoxOf(word, clipBounds = false)
            }
        return lyricSweepRuns(words, boxes, width, feather, lift, rowOverflow, rtl).also { cachedRuns = it }
    }

    // 渐变保持在原点，逐帧移动画布。颜色、方向或羽化宽度变化时才重建画笔。
    fun gradient(
        lit: Color,
        dim: Color,
        forward: Boolean,
        feather: Float,
    ): Brush {
        if (brushForward == forward && brushColor == lit) brush?.let { return it }
        brushForward = forward
        brushColor = lit
        return Brush
            .horizontalGradient(
                colors = if (forward) listOf(lit, dim) else listOf(dim, lit),
                endX = feather,
            ).also { brush = it }
    }
}

/** 按视觉行连续扫描。一次渐变同时覆盖当前词和邻词。 */
private fun DrawScope.drawSweepMasks(
    registry: SweepMaskRegistry,
    feather: Float,
) {
    val host = registry.hostCoordinates?.takeIf { it.isAttached } ?: return
    val litFraction = registry.litFraction.value
    for (block in registry.blocks) {
        val sweep = block.sweep.value
        val dim = Color.Black.copy(alpha = block.dimAlpha)
        val lit = Color.Black.copy(alpha = lerp(block.dimAlpha, 1f, litFraction))
        for (run in block.runs(host, size.width, feather, layoutDirection == LayoutDirection.Rtl)) {
            val bounds = run.bounds
            when {
                sweep.wordIndex < run.first || lit == dim ->
                    drawRect(dim, bounds.topLeft, bounds.size, blendMode = BlendMode.DstIn)

                sweep.wordIndex > run.last || (sweep.wordIndex == run.last && sweep.progress >= 1f) ->
                    if (lit.alpha < 1f) drawRect(lit, bounds.topLeft, bounds.size, blendMode = BlendMode.DstIn)

                else -> {
                    val startX = run.centerAt(sweep) - feather / 2
                    val brush = block.gradient(lit, dim, run.leftToRight, feather)
                    translate(left = startX) {
                        drawRect(
                            brush = brush,
                            topLeft = Offset(bounds.left - startX, bounds.top),
                            size = bounds.size,
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
            }
        }
    }
}

/** 获取单词在文本布局中的边界框。 */
private fun wordBoundingBox(
    layout: TextLayoutResult,
    start: Int,
    end: Int,
): Rect {
    val safeStart = start.coerceIn(0, layout.layoutInput.text.length)
    val safeEnd = end.coerceIn(safeStart, layout.layoutInput.text.length)
    if (safeEnd <= safeStart) return Rect.Zero

    var rect = layout.getBoundingBox(safeStart)
    for (index in (safeStart + 1) until safeEnd) {
        val box = layout.getBoundingBox(index)
        rect =
            Rect(
                left = min(rect.left, box.left),
                top = min(rect.top, box.top),
                right = max(rect.right, box.right),
                bottom = max(rect.bottom, box.bottom),
            )
    }
    return rect
}

/** 所有逐字行共享 1/4 像素间隔的模糊效果，避免在图层更新时反复构造。 */
private class LineBlurEffects(
    private val maxRadius: Float,
) {
    private val effects = arrayOfNulls<RenderEffect>((maxRadius * 4).roundToInt() + 1)

    fun forAlpha(alpha: Float): RenderEffect? {
        val step = ((1f - alpha.coerceIn(0f, 1f)) * maxRadius * 4).roundToInt()
        if (step == 0) return null
        return effects[step] ?: BlurEffect(step / 4f, step / 4f, TileMode.Decal).also { effects[step] = it }
    }
}

/** 展示支持单词级进度的逐字歌词行。 */
@Composable
private fun WordsLyricLine(
    lyric: LyricItem.WordsLyric,
    currentTimeState: State<Long>,
    litFractionState: State<Float>,
    alphaState: State<Float>,
    blurEffects: LineBlurEffects,
    style: LyricsUIStyle,
    textMeasurer: TextMeasurer,
    agents: List<LyricItem.Agent>,
    voiceAccent: Color?,
    alignEnd: Boolean,
    voiceIndexById: Map<String, Int>,
    colorScheme: ColorScheme,
    showSongPart: Boolean,
    songPart: String?,
    displayOptions: LyricsDisplayOptions,
    modifier: Modifier = Modifier,
) {
    val textColor = voiceAccent ?: colorScheme.onSurface
    val translationColor = textColor.copy(alpha = LyricUIConstants.TRANSLATION_TEXT_ALPHA)
    val transliterationColor = textColor.copy(alpha = LyricUIConstants.TRANSLITERATION_TEXT_ALPHA)
    val horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    val textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
    val renderWords =
        remember(lyric, displayOptions.obscureObscene) {
            lyric.wordsForDisplay(displayOptions.obscureObscene)
        }
    val sentence =
        remember(renderWords, lyric.content) {
            renderWords
                .joinToString(separator = "") { it.content }
                .ifBlank { lyric.getSentenceContent() }
        }
    val (beforeAccompaniment, afterAccompaniment) =
        remember(lyric) {
            lyric.accompaniment
                .sortedBy { it.startTime }
                .partition { it.startTime < lyric.startTime }
        }

    // 整行在同一个离屏图层中完成透明度、缩放、模糊和扫描。
    val maskRegistry = remember(litFractionState) { SweepMaskRegistry(litFractionState) }
    val sweepFeatherPx = with(LocalDensity.current) { style.sweepFeather.toPx() }
    Column(
        horizontalAlignment = horizontalAlignment,
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = alphaState.value
                    val scale = lerp(LyricUIConstants.INACTIVE_SCALE, style.activeScale, litFractionState.value)
                    scaleX = scale
                    scaleY = scale
                    // 绕对齐边缩放，保持对齐边位置不变。
                    transformOrigin =
                        lineTransformOrigin(
                            alignEnd = alignEnd,
                            paddingFraction = if (size.width > 0f) style.horizontalPadding.toPx() / size.width else 0f,
                        )
                    renderEffect = blurEffects.forAlpha(alpha)
                    // 扫描蒙版只作用于本行离屏缓冲，避免穿透背景。
                    compositingStrategy = CompositingStrategy.Offscreen
                }.sweepMaskHost(maskRegistry, sweepFeatherPx)
                .padding(
                    horizontal = style.horizontalPadding,
                    vertical = style.verticalPadding,
                ),
    ) {
        if (showSongPart || (displayOptions.showAgentLabel && agents.hasUsefulLabels())) {
            LineContextLabel(
                songPart = songPart.takeIf { showSongPart },
                agents = agents.takeIf { displayOptions.showAgentLabel },
                textAlign = textAlign,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        beforeAccompaniment.forEach { background ->
            AccompanimentLine(
                background = background,
                currentTimeState = currentTimeState,
                litFraction = litFractionState,
                placement = AccompanimentPlacement.Before,
                style = style,
                textMeasurer = textMeasurer,
                parentAgents = agents,
                voiceIndexById = voiceIndexById,
                colorScheme = colorScheme,
                fallbackAccent = voiceAccent,
                fallbackAlignEnd = alignEnd,
                displayOptions = displayOptions,
            )
        }

        if (sentence.isNotBlank()) {
            ProgressiveWordsText(
                text = sentence,
                words = renderWords,
                currentTimeState = currentTimeState,
                textStyle = style.wordsTextStyle,
                color = textColor,
                sungAlpha = LyricUIConstants.WORD_SUNG_ALPHA,
                unsungAlpha = LyricUIConstants.WORD_UNSUNG_ALPHA,
                maskRegistry = maskRegistry,
                textMeasurer = textMeasurer,
                modifier = Modifier.fillMaxWidth(),
                alignEnd = alignEnd,
                rubyTextStyle = style.rubyTextStyle,
                showRuby = displayOptions.showRuby,
                showEmptyBeat = displayOptions.showEmptyBeat,
            )
        }

        val transliterations =
            lyric.transliterations.visibleTransliterations(
                displayOptions.transliterationMode,
                displayOptions.preferredTransliterationLanguage,
            )
        if (transliterations.isNotEmpty()) {
            transliterations.forEach { transliteration ->
                Spacer(modifier = Modifier.height(4.dp))
                TranslationLine(
                    translation = transliteration,
                    currentTimeState = currentTimeState,
                    style = style,
                    color = transliterationColor,
                    sungAlpha = LyricUIConstants.WORD_TRANSLITERATION_SUNG_ALPHA,
                    unsungAlpha = LyricUIConstants.WORD_TRANSLITERATION_UNSUNG_ALPHA,
                    textAlign = textAlign,
                    maskRegistry = maskRegistry,
                    textMeasurer = textMeasurer,
                    displayOptions = displayOptions,
                    textStyle = style.phoneticTextStyle,
                )
            }
        } else if (!lyric.phonetic.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lyric.phonetic!!,
                style = style.phoneticTextStyle,
                color = transliterationColor,
                textAlign = textAlign,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val translations =
            lyric.translationVariantsFor(
                displayOptions.translationMode,
                displayOptions.preferredTranslationLanguage,
            )
        translations.forEach { translation ->
            Spacer(modifier = Modifier.height(6.dp))
            TranslationLine(
                translation = translation,
                currentTimeState = currentTimeState,
                style = style,
                color = translationColor,
                sungAlpha = LyricUIConstants.WORD_TRANSLATION_SUNG_ALPHA,
                unsungAlpha = LyricUIConstants.WORD_TRANSLATION_UNSUNG_ALPHA,
                textAlign = textAlign,
                maskRegistry = maskRegistry,
                textMeasurer = textMeasurer,
                displayOptions = displayOptions,
            )
        }

        afterAccompaniment.forEach { background ->
            AccompanimentLine(
                background = background,
                currentTimeState = currentTimeState,
                litFraction = litFractionState,
                placement = AccompanimentPlacement.After,
                style = style,
                textMeasurer = textMeasurer,
                parentAgents = agents,
                voiceIndexById = voiceIndexById,
                colorScheme = colorScheme,
                fallbackAccent = voiceAccent,
                fallbackAlignEnd = alignEnd,
                displayOptions = displayOptions,
            )
        }
    }
}

private enum class AccompanimentPlacement {
    Before,
    After,
}

@Composable
private fun LineContextLabel(
    songPart: String?,
    agents: List<LyricItem.Agent>?,
    textAlign: TextAlign,
) {
    val labels =
        buildList {
            songPart?.takeIf(String::isNotBlank)?.let(::add)
            agents
                ?.map { it.label }
                ?.filter(String::isNotBlank)
                ?.distinct()
                ?.joinToString(" / ")
                ?.takeIf(String::isNotBlank)
                ?.let(::add)
        }
    if (labels.isEmpty()) return
    Text(
        text = labels.joinToString(" / "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun List<LyricItem.Agent>.hasUsefulLabels(): Boolean = size > 1 || any { !it.name.isNullOrBlank() }

private fun LyricItem.songPartLabel(): String? =
    when (this) {
        is LyricItem.NormalLyric -> songPart
        is LyricItem.WordsLyric -> songPart
    }

private fun LyricItem.WordsLyric.WordWithTiming.displayContent(obscureObscene: Boolean): String =
    if (!obscureObscene || !obscene) {
        content
    } else {
        content.map { character -> if (character.isWhitespace()) character else '*' }.joinToString("")
    }

private fun List<LyricItem.WordsLyric.WordWithTiming>.displayWordsWithFullText(
    fullText: String?,
    obscureObscene: Boolean,
): List<LyricItem.WordsLyric.WordWithTiming> {
    val sorted = sortedBy { it.startTime }
    val normalizedText =
        fullText?.takeIf(String::isNotBlank)
            ?: return sorted.map { it.displayCopy(obscureObscene) }
    if (sorted.isEmpty()) return sorted

    val result = mutableListOf<LyricItem.WordsLyric.WordWithTiming>()
    var cursor = 0
    var matched = false
    var pendingPrefix = ""
    sorted.forEach { original ->
        val raw = original.content
        val trimmed = raw.trim()
        val match =
            normalizedText.indexOf(raw, cursor).takeIf { it >= cursor }
                ?: normalizedText.indexOf(trimmed, cursor).takeIf { it >= cursor }
        if (match != null) {
            matched = true
            val gap = normalizedText.substring(cursor, match)
            if (gap.isNotEmpty()) {
                if (result.isNotEmpty()) {
                    val previous = result.last()
                    result[result.lastIndex] =
                        previous.copy(
                            content = previous.content + gap,
                            endsWithSpace = previous.endsWithSpace || gap.last().isWhitespace(),
                        )
                } else {
                    pendingPrefix += gap
                }
            }
            cursor = match + if (normalizedText.startsWith(raw, match)) raw.length else trimmed.length
        }
        val display = original.displayCopy(obscureObscene)
        result += display.copy(content = pendingPrefix + display.content)
        pendingPrefix = ""
    }
    if (matched && cursor < normalizedText.length && result.isNotEmpty()) {
        val tail = normalizedText.substring(cursor)
        val previous = result.last()
        result[result.lastIndex] =
            previous.copy(
                content = previous.content + tail,
                endsWithSpace = previous.endsWithSpace || tail.last().isWhitespace(),
            )
    }
    return if (matched) result else sorted.map { it.displayCopy(obscureObscene) }
}

private fun LyricItem.WordsLyric.wordsForDisplay(obscureObscene: Boolean): List<LyricItem.WordsLyric.WordWithTiming> =
    words.displayWordsWithFullText(content, obscureObscene)

private fun LyricItem.WordsLyric.WordWithTiming.displayCopy(obscureObscene: Boolean): LyricItem.WordsLyric.WordWithTiming {
    val visibleContent = displayContent(obscureObscene)
    return copy(
        content = if (endsWithSpace && !visibleContent.endsWith(' ')) "$visibleContent " else visibleContent,
        ruby = if (obscureObscene && obscene) emptyList() else ruby,
    )
}

/** 首选语言优先，再按显示模式截取列表。 */
private fun List<LyricItem.WordsLyric.Translation>.orderedForDisplay(
    mode: LyricsVariantDisplayMode,
    preferredLanguage: String?,
): List<LyricItem.WordsLyric.Translation> {
    val ordered =
        if (preferredLanguage.isNullOrBlank()) {
            this
        } else {
            sortedBy { if (it.lang.equals(preferredLanguage, ignoreCase = true)) 0 else 1 }
        }
    return if (mode == LyricsVariantDisplayMode.All) ordered else ordered.take(1)
}

private fun List<LyricItem.WordsLyric.Translation>.visibleVariants(
    mode: LyricsVariantDisplayMode,
    includeBackground: Boolean = false,
    preferredLanguage: String? = null,
): List<LyricItem.WordsLyric.Translation> =
    asSequence()
        .filter { it.content.isNotBlank() || it.words.isNotEmpty() }
        .filter { includeBackground || !it.isBackground }
        .distinct()
        .toList()
        .orderedForDisplay(mode, preferredLanguage)

/** 获取主句和伴唱共用的音译列表。 */
private fun List<LyricItem.WordsLyric.Translation>.visibleTransliterations(
    mode: LyricsVariantDisplayMode,
    preferredLanguage: String?,
): List<LyricItem.WordsLyric.Translation> =
    asSequence()
        .filter { it.content.isNotBlank() || it.words.isNotEmpty() }
        .distinct()
        .toList()
        .orderedForDisplay(mode, preferredLanguage)

private fun LyricItem.NormalLyric.translationVariantsFor(
    mode: LyricsVariantDisplayMode,
    preferredLanguage: String? = null,
): List<LyricItem.WordsLyric.Translation> {
    val variants =
        translationVariants
            .ifEmpty {
                translation
                    ?.takeIf(String::isNotBlank)
                    ?.let { listOf(LyricItem.WordsLyric.Translation(content = it)) }
                    .orEmpty()
            }
    return variants.visibleVariants(mode, preferredLanguage = preferredLanguage)
}

private fun LyricItem.WordsLyric.translationVariantsFor(
    mode: LyricsVariantDisplayMode,
    preferredLanguage: String? = null,
): List<LyricItem.WordsLyric.Translation> =
    (translationVariants.ifEmpty { translation }).visibleVariants(mode, preferredLanguage = preferredLanguage)

private fun LyricItem.WordsLyric.AccompanimentLyric.translationVariantsFor(
    mode: LyricsVariantDisplayMode,
    preferredLanguage: String? = null,
): List<LyricItem.WordsLyric.Translation> =
    (translationVariants.ifEmpty { translation }).visibleVariants(
        mode,
        includeBackground = true,
        preferredLanguage = preferredLanguage,
    )

@Composable
private fun TranslationLine(
    translation: LyricItem.WordsLyric.Translation,
    currentTimeState: State<Long>,
    style: LyricsUIStyle,
    /** 无逐字时间轴时的静态文本颜色。 */
    color: Color,
    /** 有逐字时间轴时已唱和未唱的透明度。 */
    sungAlpha: Float,
    unsungAlpha: Float,
    textAlign: TextAlign,
    maskRegistry: SweepMaskRegistry,
    textMeasurer: TextMeasurer,
    displayOptions: LyricsDisplayOptions,
    textStyle: TextStyle = style.wordsTranslationTextStyle,
) {
    val words =
        remember(translation, displayOptions.obscureObscene) {
            translation.words.displayWordsWithFullText(
                translation.content,
                displayOptions.obscureObscene,
            )
        }
    val text =
        remember(translation, words) {
            words.joinToString(separator = "") { it.content }.ifBlank { translation.content }
        }
    if (words.isNotEmpty()) {
        ProgressiveWordsText(
            text = text,
            words = words,
            currentTimeState = currentTimeState,
            textStyle = textStyle,
            color = color,
            sungAlpha = sungAlpha,
            unsungAlpha = unsungAlpha,
            maskRegistry = maskRegistry,
            textMeasurer = textMeasurer,
            modifier = Modifier.fillMaxWidth(),
            alignEnd = textAlign == TextAlign.End,
            rubyTextStyle = style.rubyTextStyle,
            showRuby = displayOptions.showRuby,
            showEmptyBeat = displayOptions.showEmptyBeat,
        )
    } else {
        Text(
            text = text,
            style = textStyle,
            color = color,
            textAlign = textAlign,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AccompanimentLine(
    background: LyricItem.WordsLyric.AccompanimentLyric,
    currentTimeState: State<Long>,
    litFraction: State<Float>,
    placement: AccompanimentPlacement,
    style: LyricsUIStyle,
    textMeasurer: TextMeasurer,
    parentAgents: List<LyricItem.Agent>,
    voiceIndexById: Map<String, Int>,
    colorScheme: ColorScheme,
    fallbackAccent: Color?,
    fallbackAlignEnd: Boolean,
    displayOptions: LyricsDisplayOptions,
) {
    val backgroundAgents = background.voiceAgents().ifEmpty { parentAgents }
    val voiceIndex = backgroundAgents.firstOrNull()?.id?.let(voiceIndexById::get)
    val textColor = voiceIndex?.let { voiceAccent(it, colorScheme) } ?: fallbackAccent ?: colorScheme.onSurface
    val secondaryColor = textColor.copy(alpha = LyricUIConstants.ACCOMPANIMENT_SECONDARY_SUNG_ALPHA)
    val alignEnd = voiceIndex?.let(::voiceAlignEnd) ?: fallbackAlignEnd
    val horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    val textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
    val words =
        remember(background, displayOptions.obscureObscene) {
            background.words.displayWordsWithFullText(
                background.content,
                displayOptions.obscureObscene,
            )
        }
    if (words.isEmpty()) return

    val visible by remember(background, currentTimeState) {
        derivedStateOf {
            val currentTime = currentTimeState.value
            currentTime >= background.startTime - LyricUIConstants.ACCOMPANIMENT_VISIBILITY_PADDING_MS &&
                currentTime <= background.endTime + LyricUIConstants.ACCOMPANIMENT_VISIBILITY_PADDING_MS
        }
    }
    val pivotX = if (alignEnd) 1f else 0f
    val pivotY = if (placement == AccompanimentPlacement.Before) 0f else 1f
    val alignment = if (placement == AccompanimentPlacement.Before) Alignment.Top else Alignment.Bottom

    // 伴唱动画可能覆盖主句和翻译，因此使用独立离屏宿主承载蒙版。
    val maskRegistry = remember(litFraction) { SweepMaskRegistry(litFraction) }
    val sweepFeatherPx = with(LocalDensity.current) { style.sweepFeather.toPx() }

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxWidth(),
        enter =
            fadeIn(tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS)) +
                scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(pivotX, pivotY),
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ) +
                slideInVertically(
                    initialOffsetY = { height -> if (placement == AccompanimentPlacement.Before) -height / 3 else height / 3 },
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ) +
                expandVertically(
                    expandFrom = alignment,
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ),
        exit =
            fadeOut(tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS)) +
                scaleOut(
                    targetScale = 0.88f,
                    transformOrigin = TransformOrigin(pivotX, pivotY),
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ) +
                slideOutVertically(
                    targetOffsetY = { height -> if (placement == AccompanimentPlacement.Before) -height / 3 else height / 3 },
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ) +
                shrinkVertically(
                    shrinkTowards = alignment,
                    animationSpec = tween(LyricUIConstants.ACCOMPANIMENT_ANIMATION_DURATION_MS),
                ),
    ) {
        Column(
            horizontalAlignment = horizontalAlignment,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .sweepMaskHost(maskRegistry, sweepFeatherPx),
        ) {
            if (displayOptions.showAgentLabel && backgroundAgents.hasUsefulLabels()) {
                LineContextLabel(
                    songPart = null,
                    agents = backgroundAgents,
                    textAlign = textAlign,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            ProgressiveWordsText(
                text =
                    words
                        .joinToString(separator = "") { it.content }
                        .ifBlank { background.content.orEmpty() },
                words = words,
                currentTimeState = currentTimeState,
                textStyle = style.accompanimentTextStyle,
                color = textColor,
                sungAlpha = LyricUIConstants.ACCOMPANIMENT_SUNG_ALPHA,
                unsungAlpha = LyricUIConstants.ACCOMPANIMENT_UNSUNG_ALPHA,
                maskRegistry = maskRegistry,
                textMeasurer = textMeasurer,
                modifier = Modifier.fillMaxWidth(),
                alignEnd = alignEnd,
                rubyTextStyle = style.rubyTextStyle,
                showRuby = displayOptions.showRuby,
                showEmptyBeat = displayOptions.showEmptyBeat,
            )

            val transliterations =
                background.transliterations.visibleTransliterations(
                    displayOptions.transliterationMode,
                    displayOptions.preferredTransliterationLanguage,
                )
            if (transliterations.isNotEmpty()) {
                transliterations.forEach { transliteration ->
                    Spacer(modifier = Modifier.height(2.dp))
                    TranslationLine(
                        translation = transliteration,
                        currentTimeState = currentTimeState,
                        style = style,
                        color = secondaryColor,
                        sungAlpha = LyricUIConstants.ACCOMPANIMENT_SECONDARY_SUNG_ALPHA,
                        unsungAlpha = LyricUIConstants.ACCOMPANIMENT_SECONDARY_UNSUNG_ALPHA,
                        textAlign = textAlign,
                        maskRegistry = maskRegistry,
                        textMeasurer = textMeasurer,
                        displayOptions = displayOptions,
                        textStyle = style.phoneticTextStyle,
                    )
                }
            } else if (!background.phonetic.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = background.phonetic!!,
                    style = style.phoneticTextStyle,
                    color = secondaryColor,
                    textAlign = textAlign,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val translations =
                background.translationVariantsFor(
                    displayOptions.translationMode,
                    displayOptions.preferredTranslationLanguage,
                )
            translations.forEach { translation ->
                Spacer(modifier = Modifier.height(2.dp))
                TranslationLine(
                    translation = translation,
                    currentTimeState = currentTimeState,
                    style = style,
                    color = secondaryColor,
                    sungAlpha = LyricUIConstants.ACCOMPANIMENT_SECONDARY_SUNG_ALPHA,
                    unsungAlpha = LyricUIConstants.ACCOMPANIMENT_SECONDARY_UNSUNG_ALPHA,
                    textAlign = textAlign,
                    maskRegistry = maskRegistry,
                    textMeasurer = textMeasurer,
                    displayOptions = displayOptions,
                )
            }
        }
    }
}

/**
 * 逐字文本块：词文本静态排版，播放进度由扫描蒙版显示。
 * 词间空白改用边缘内间距，保证换行后的对齐边整齐。
 *
 * @param color 文字颜色，透明度由 [sungAlpha] 和 [unsungAlpha] 控制
 */
@Composable
private fun ProgressiveWordsText(
    text: String,
    words: List<LyricItem.WordsLyric.WordWithTiming>,
    currentTimeState: State<Long>,
    textStyle: TextStyle,
    color: Color,
    sungAlpha: Float,
    unsungAlpha: Float,
    maskRegistry: SweepMaskRegistry,
    textMeasurer: TextMeasurer,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    rubyTextStyle: TextStyle? = null,
    showRuby: Boolean = false,
    showEmptyBeat: Boolean = false,
) {
    if (words.isEmpty()) {
        Text(
            text = text,
            style = textStyle,
            color = color.copy(alpha = unsungAlpha),
            modifier = modifier,
        )
        return
    }

    // 扫描与抬升均读取同一播放时钟，暂停和跳转时无需追赶动画。
    val sweepState =
        remember(words, currentTimeState) {
            derivedStateOf { words.sweepAt(currentTimeState.value) }
        }
    val wordLiftPx = with(LocalDensity.current) { LyricUIConstants.WORD_LIFT_DP.dp.toPx() }
    val drawColor = color.copy(alpha = sungAlpha)
    val wordStyle = remember(textStyle, drawColor) { textStyle.copy(color = drawColor) }
    val dimAlpha = if (sungAlpha > 0f) (unsungAlpha / sungAlpha).coerceIn(0f, 1f) else 0f
    val renderWords = remember(words) { words.toRenderWords() }
    val slowWordLayouts =
        remember(words, renderWords, textStyle, textMeasurer) {
            words.mapIndexed { index, word ->
                measureSlowWord(textMeasurer, word, renderWords[index].text, textStyle)
            }
        }
    val hasSlowWord = slowWordLayouts.any { it != null }
    val maskBlock =
        remember(sweepState, dimAlpha, hasSlowWord, wordLiftPx) {
            MaskBlock(
                sweep = sweepState,
                dimAlpha = dimAlpha,
                rowOverflow = if (hasSlowWord) LyricUIConstants.MASK_ROW_OVERFLOW_PX else 0f,
                words = words,
                lift = -wordLiftPx,
            )
        }
    DisposableEffect(maskRegistry, maskBlock) {
        maskRegistry.blocks.add(maskBlock)
        onDispose { maskRegistry.blocks.remove(maskBlock) }
    }
    val density = LocalDensity.current
    val wordGap =
        remember(textStyle, textMeasurer, density) {
            with(density) {
                textMeasurer
                    .measure(" ", textStyle)
                    .getBoundingBox(0)
                    .width
                    .toDp()
            }
        }

    FlowRow(
        modifier = modifier.onPlaced { maskBlock.invalidateLayout() },
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
    ) {
        // 计算当前词与下一个词之间的空白和空拍。
        fun gapAfter(index: Int): Dp {
            val space = if (renderWords[index].gapAfter) wordGap else 0.dp
            val nextBeat = words.getOrNull(index + 1)?.emptyBeat ?: 0
            val beat = if (showEmptyBeat) (nextBeat.coerceIn(0, 32) * 4).dp else 0.dp
            return space + beat
        }

        words.forEachIndexed { index, word ->
            val renderWord = renderWords[index]
            val rubyText =
                if (showRuby && rubyTextStyle != null) {
                    word.ruby
                        .joinToString(separator = "") { it.text }
                        .trim()
                } else {
                    ""
                }
            // 间隔放在远离对齐边的一侧，避免换行后出现隐形留白。
            val leadingGap = if (alignEnd && index > 0) gapAfter(index - 1) else 0.dp
            val trailingGap = if (!alignEnd && index < words.lastIndex) gapAfter(index) else 0.dp
            val liftProgress =
                remember(words, currentTimeState, index) {
                    val lift = WordLift(words, index)
                    derivedStateOf { lift.progressAt(currentTimeState.value) }
                }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .padding(start = leadingGap, end = trailingGap)
                        .onPlaced { maskBlock.place(index, it) }
                        .graphicsLayer { translationY = liftProgress.value * wordLiftPx },
            ) {
                if (rubyText.isNotBlank()) {
                    Text(
                        text = rubyText,
                        style = rubyTextStyle!!,
                        color = color.copy(alpha = LyricUIConstants.RUBY_TEXT_ALPHA),
                        maxLines = 1,
                        // 注音超出词宽时向两侧悬出，不改变对齐位置。
                        modifier =
                            Modifier.layout { measurable, _ ->
                                val placeable = measurable.measure(Constraints())
                                layout(0, placeable.height) {
                                    placeable.place(-placeable.width / 2, 0)
                                }
                            },
                    )
                }
                val slowWordLayout = slowWordLayouts[index]
                if (slowWordLayout != null) {
                    SlowWordGlyphs(
                        word = word,
                        layout = slowWordLayout,
                        sweepState = sweepState,
                        index = index,
                        color = drawColor,
                        registry = maskRegistry,
                    )
                } else {
                    BasicText(
                        text = renderWord.text,
                        style = wordStyle,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** 渲染用的词，去除首尾空白并保留词间间隔标记。 */
private class RenderWord(
    val text: String,
    val gapAfter: Boolean,
)

private fun List<LyricItem.WordsLyric.WordWithTiming>.toRenderWords(): List<RenderWord> =
    mapIndexed { index, word ->
        val text = word.content.trim()
        val next = getOrNull(index + 1)
        RenderWord(
            text = text,
            // 纯空白词不重复计算间隔。
            gapAfter =
                text.isNotEmpty() &&
                    next != null &&
                    (
                        word.endsWithSpace ||
                            word.content.lastOrNull()?.isWhitespace() == true ||
                            next.content.firstOrNull()?.isWhitespace() == true
                    ),
        )
    }

/** 绘制随进度缩放和下沉的长音词字形。 */
@Composable
private fun SlowWordGlyphs(
    word: LyricItem.WordsLyric.WordWithTiming,
    layout: SlowWordLayout,
    sweepState: State<SweepPosition>,
    index: Int,
    color: Color,
    registry: SweepMaskRegistry,
) {
    val glow =
        remember(layout, word, sweepState, index, color) {
            SlowWordGlow(layout, word, sweepState, index, color)
        }
    DisposableEffect(registry, glow) {
        registry.glows.add(glow)
        onDispose { registry.glows.remove(glow) }
    }
    val progressState = remember(sweepState, index) { derivedStateOf { sweepState.value.progressOf(index) } }
    val density = LocalDensity.current
    val canvasSize =
        remember(layout, density) {
            with(density) {
                DpSize(
                    layout.layout.size.width
                        .toDp(),
                    layout.layout.size.height
                        .toDp(),
                )
            }
        }
    Canvas(
        modifier =
            Modifier
                .size(canvasSize)
                .onPlaced { glow.coordinates = it },
    ) {
        drawSlowWordChars(layout, word, progressState.value, color, shadow = null)
    }
}

/** 记录长音词外发光所需的数据。 */
private class SlowWordGlow(
    val layout: SlowWordLayout,
    val word: LyricItem.WordsLyric.WordWithTiming,
    val sweep: State<SweepPosition>,
    val index: Int,
    val color: Color,
) {
    var coordinates: LayoutCoordinates? = null
}

/** 在字形本地坐标中逐字符绘制长音词。 */
private fun DrawScope.drawSlowWordChars(
    layout: SlowWordLayout,
    word: LyricItem.WordsLyric.WordWithTiming,
    progress: Float,
    color: Color,
    shadow: Shadow?,
) {
    val characterCount = layout.characterLayouts.size
    val wordPivot = Offset(layout.box.center.x, layout.box.bottom)
    layout.characterLayouts.forEachIndexed { characterIndex, characterLayout ->
        val characterBox = layout.characterBounds[characterIndex]
        val animationProgress =
            slowWordCharacterAnimationProgress(
                word = word,
                wordProgress = progress,
                characterIndex = characterIndex,
                characterCount = characterCount,
            )
        val scale =
            slowWordCharacterScale(
                animationProgress = animationProgress,
                amplitude = layout.scaleAmplitude,
            )
        val floatOffset = slowWordCharacterFloatOffset(animationProgress, layout.dipAmplitude)
        val characterPosition =
            Offset(
                x = characterBox.left + (characterBox.width - characterLayout.size.width) / 2f,
                y = characterBox.top + floatOffset,
            )
        withTransform({ scale(scaleX = scale, scaleY = scale, pivot = wordPivot) }) {
            drawText(
                textLayoutResult = characterLayout,
                color = color,
                topLeft = characterPosition,
                shadow = shadow,
            )
        }
    }
}

/** 在扫描蒙版后叠加随进度变化的长音词外发光。 */
private fun DrawScope.drawSlowWordGlows(registry: SweepMaskRegistry) {
    val host = registry.hostCoordinates?.takeIf { it.isAttached } ?: return
    for (glow in registry.glows) {
        val coordinates = glow.coordinates?.takeIf { it.isAttached } ?: continue
        val progress = glow.sweep.value.progressOf(glow.index)
        val swell = lyricPulse(progress)
        if (swell <= 0f) continue
        val glowColor = glow.color.copy(alpha = LyricUIConstants.WORD_GLOW_ALPHA * swell)
        val shadow =
            Shadow(
                color = glowColor,
                blurRadius = LyricUIConstants.WORD_GLOW_BLUR_RADIUS * swell,
            )
        val origin = host.localPositionOf(coordinates, Offset.Zero)
        translate(origin.x, origin.y) {
            drawSlowWordChars(glow.layout, glow.word, progress, glowColor, shadow)
        }
    }
}

/** 长音词的逐字符测量结果，普通词返回空值。 */
private fun measureSlowWord(
    textMeasurer: TextMeasurer,
    word: LyricItem.WordsLyric.WordWithTiming,
    text: String,
    textStyle: TextStyle,
): SlowWordLayout? {
    val scaleAmplitude = slowWordScaleAmplitude(word)
    val dipAmplitude = slowWordDipAmplitude(word)
    if (text.isEmpty() || (scaleAmplitude <= 0f && dipAmplitude <= 0f)) return null
    val layout = textMeasurer.measure(text = text, style = textStyle)
    return SlowWordLayout(
        layout = layout,
        box = wordBoundingBox(layout, 0, text.length),
        scaleAmplitude = scaleAmplitude,
        dipAmplitude = dipAmplitude,
        characterLayouts =
            text.map { character ->
                textMeasurer.measure(text = character.toString(), style = textStyle)
            },
        characterBounds = text.indices.map(layout::getBoundingBox),
    )
}

private class SlowWordLayout(
    val layout: TextLayoutResult,
    val box: Rect,
    val scaleAmplitude: Float,
    val dipAmplitude: Float,
    val characterLayouts: List<TextLayoutResult>,
    val characterBounds: List<Rect>,
)

// ==================== 界面辅助组件 ====================

/** 展示拖动定位预览和播放按钮。 */
@Composable
private fun SeekPreview(
    timeText: String,
    onSeek: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(end = LyricUIConstants.SEEK_PREVIEW_END_PADDING.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .clip(Shapes.ExtraLarge1CornerBasedShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        IconButton(
            onClick = onSeek,
            modifier =
                Modifier
                    .width(88.dp)
                    .height(44.dp),
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.seek_to_lyric_line),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

// ==================== 工具函数 ====================

/** 计算目标行对齐视口锚点所需的滚动距离。 */
private fun LazyListState.distanceToAnchor(
    itemOffset: Int,
    anchorOffsetPx: Int,
): Float {
    val anchorY = layoutInfo.viewportStartOffset + anchorOffsetPx
    return (itemOffset - anchorY).toFloat()
}

/** 无动画精确定位到目标歌词行。 */
private suspend fun LazyListState.snapToLyricIndex(
    targetIndex: Int,
    anchorOffsetPx: Int,
) {
    if (anchorOffsetPx < 0 || targetIndex < 0) return
    scrollToItem(targetIndex, -anchorOffsetPx)
    val targetItem =
        snapshotFlow {
            layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        }.first { it != null } ?: return
    scrollBy(distanceToAnchor(targetItem.offset, anchorOffsetPx))
}

private suspend fun LazyListState.syncToLyricIndex(
    targetIndex: Int,
    anchorOffsetPx: Int,
) {
    if (targetIndex < 0 || anchorOffsetPx < 0) return

    val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
    if (targetItem != null) {
        val distance = distanceToAnchor(targetItem.offset, anchorOffsetPx)
        if (abs(distance) >= 0.5f) {
            scrollBy(distance)
        }
    } else {
        scrollToItem(targetIndex, -anchorOffsetPx)
        val settledItem =
            withTimeoutOrNull(500L) {
                snapshotFlow {
                    layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                }.first { it != null }
            }

        if (settledItem == null) {
            snapToLyricIndex(targetIndex, anchorOffsetPx)
            return
        }

        val residual = distanceToAnchor(settledItem.offset, anchorOffsetPx)
        if (abs(residual) >= 0.5f) {
            scrollBy(residual)
        }
    }
}

/** 将歌词时间格式化为分:秒。 */
private fun formatLyricTime(time: Long): String {
    val totalSeconds = (time / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

// ==================== 计算辅助函数 ====================

private fun LyricItem.isActiveAt(time: Long): Boolean =
    when (this) {
        is LyricItem.NormalLyric -> false
        is LyricItem.WordsLyric -> time >= startTime && time <= endTime
    }

/** 返回歌手对应的文字颜色。 */
private fun voiceAccent(
    index: Int?,
    colorScheme: ColorScheme,
): Color {
    val palette = listOf(colorScheme.onSurface)
    return palette[(index ?: 0).coerceAtLeast(0) % palette.size]
}

private fun voiceAlignEnd(index: Int): Boolean = index % 2 == 1

/** 计算歌词项与当前项的距离。 */
private fun calculateDistance(
    index: Int,
    highlightedIndex: Int,
): Int =
    if (highlightedIndex == Int.MAX_VALUE) {
        Int.MAX_VALUE
    } else {
        abs(index - highlightedIndex)
    }

/** 根据距离计算透明度和模糊程度。 */
private fun calculateEmphasis(distance: Int): Float =
    (1f - distance * LyricUIConstants.EMPHASIS_FACTOR).coerceIn(
        LyricUIConstants.MIN_EMPHASIS,
        1f,
    )
