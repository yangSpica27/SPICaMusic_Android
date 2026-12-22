package me.spica27.spicamusic.ui.widget

import androidx.compose.ui.geometry.Rect
import me.spica27.spicamusic.common.entity.LyricItem.WordsLyric.WordWithTiming
import kotlin.math.PI
import kotlin.math.sin

/** 单个词提前抬升或延后结束的单侧上限（毫秒）。只影响位移，不改变高亮时间。 */
private const val MAX_LIFT_EXTENSION_MS = 40L

/** 两词之间不超过此值的空隙（毫秒）视为时间戳取整误差，沿用同一段渐变。 */
private const val TIMESTAMP_TOLERANCE_MS = 10L

/** 将进度限制在 0 到 1，曲线两端的速度均为零，避免文字突然起步或停下。 */
internal fun smoothStep(progress: Float): Float {
    val t = progress.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** 长音缩放和发光共用的强度曲线。中点达到峰值 1，起止处平滑归零。 */
internal fun lyricPulse(progress: Float): Float {
    if (progress <= 0f || progress >= 1f) return 0f
    val wave = sin(PI * progress).toFloat()
    return wave * wave
}

/**
 * 同一文本块的扫描位置。高 32 位保存词下标，低 32 位保存浮点进度的原始位，
 * 让蒙版和长音特效能够从同一个值读取同一帧的下标与进度。
 */
@JvmInline
internal value class SweepPosition(
    val packed: Long,
) {
    val wordIndex: Int get() = (packed shr 32).toInt()
    val progress: Float get() = Float.fromBits(packed.toInt())

    /** 返回指定词的播放比例：已唱为 1，未唱为 0。 */
    fun progressOf(index: Int): Float =
        when {
            index < wordIndex -> 1f
            index == wordIndex -> progress
            else -> 0f
        }

    companion object {
        fun of(
            wordIndex: Int,
            progress: Float,
        ): SweepPosition =
            SweepPosition(
                (wordIndex.toLong() shl 32) or (progress.toRawBits().toLong() and 0xFFFF_FFFFL),
            )

        /** 首词尚未开始，所有词都按未唱状态显示。 */
        val Before = of(-1, 0f)
    }
}

/**
 * 在按开始时间升序排列的词列表中，查找播放时刻 [time]（毫秒）已经开始的最后一个词。
 * 休止期间保留前一词的完成状态。每次都按绝对时间定位，向前或向后拖动均可直接求值。
 */
internal fun List<WordWithTiming>.sweepAt(time: Long): SweepPosition {
    var low = 0
    var high = lastIndex
    var index = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (this[mid].startTime <= time) {
            index = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    if (index < 0) return SweepPosition.Before
    val duration = durationAt(index)
    val progress = ((time - this[index].startTime).toFloat() / duration).coerceIn(0f, 1f)
    return SweepPosition.of(index, progress)
}

/** 连唱时用后一词的开始校正重叠和取整误差，保证扫描和抬升使用同一个有效时长。 */
private fun List<WordWithTiming>.durationAt(index: Int): Long {
    val word = this[index]
    val end = if (connectedAt(index + 1)) this[index + 1].startTime else word.endTime
    // 重复或倒置的时间戳也要保留正时长，避免计算进度和扫描速度时除以零。
    return (end - word.startTime).coerceAtLeast(1L)
}

/** 忽略逐字时间戳取整造成的微小空隙，真实休止仍分开绘制。 */
private fun List<WordWithTiming>.connectedAt(index: Int): Boolean =
    index in 1..lastIndex && this[index].startTime - this[index - 1].endTime <= TIMESTAMP_TOLERANCE_MS

/** 相邻词各借用较短词的 10%，有停顿时两个词各自完整收尾。 */
private fun List<WordWithTiming>.liftExtensionAt(index: Int): Long =
    if (connectedAt(index)) {
        minOf(MAX_LIFT_EXTENSION_MS, minOf(durationAt(index - 1), durationAt(index)) / 10)
    } else {
        0L
    }

/**
 * 单个词的抬升时间范围。起点根据前一词提前，终点根据后一词延后，
 * 使相邻词能同时移动，句首和句尾仍对齐演唱时间。
 */
internal class WordLift(
    words: List<WordWithTiming>,
    index: Int,
) {
    private val start = words[index].startTime - words.liftExtensionAt(index)
    private val end = words[index].startTime + words.durationAt(index) + words.liftExtensionAt(index + 1)

    /** 按播放时间（毫秒）计算抬升比例。唱完后保持在最高位置，回退时随时间还原。 */
    fun progressAt(time: Long): Float =
        when {
            time <= start -> 0f
            time >= end -> 1f
            else -> smoothStep((time - start).toFloat() / (end - start))
        }
}

/**
 * 同一视觉行内连续演唱的一段。词下标沿用原文本块的顺序，横坐标随阅读方向增减。
 *
 * @param first 这一段的首词下标。
 * @param last 这一段的末词下标，包含在扫描范围内。
 * @param bounds 蒙版在宿主图层内的绘制区域（像素）。
 * @param edges 渐变中心依次经过的横坐标（像素）。相邻词共用交界点，故比词数多一个。
 */
internal class LyricSweepRun(
    val first: Int,
    val last: Int,
    val bounds: Rect,
    val leftToRight: Boolean,
    private val edges: FloatArray,
    private val words: List<WordWithTiming>,
) {
    /** 各交界点的水平速度（像素/毫秒），从右向左扫描时为负。 */
    private val velocities = FloatArray(edges.size)

    init {
        var previous = 0f
        for (i in 0 until edges.lastIndex) {
            val speed = (edges[i + 1] - edges[i]) / words.durationAt(first + i)
            velocities[i] =
                when {
                    i == 0 -> speed
                    // 两侧速度反向或有一侧静止时，交界速度归零，避免插值越过边界。
                    previous * speed <= 0f -> 0f
                    // 调和平均使两词共用同一速度，并限制快词对慢词的影响。
                    else -> 2f * previous * speed / (previous + speed)
                }
            previous = speed
        }
        velocities[edges.lastIndex] = previous
    }

    /**
     * 返回渐变中心在宿主图层内的横坐标（像素）。调用方须先确认当前词在本段内。
     * 三次 Hermite 插值让中心按时经过词边界，并保持交界处的速度连续。
     */
    fun centerAt(position: SweepPosition): Float {
        val index = position.wordIndex - first
        val t = position.progress
        val duration = words.durationAt(position.wordIndex)
        val tangent = (1f - t) * velocities[index] - t * velocities[index + 1]
        return edges[index] + (edges[index + 1] - edges[index]) * smoothStep(t) + duration * t * (1f - t) * tangent
    }
}

/**
 * 按实际换行位置分行，再按演唱停顿分段。排版变化时重算，播放期间复用。
 *
 * @param boxes 与 [words] 一一对应的词边界，使用蒙版宿主的像素坐标。
 * @param width 宿主图层宽度（像素）。
 * @param feather 已唱与未唱区域之间的完整渐变宽度（像素）。
 * @param lift 文字向上移动的最大距离（像素，取正值），用于给蒙版留出空间。
 * @param overflow 在首行上方和末行下方为长音特效额外保留的距离（像素）。
 * @param rtl 单词独占一行、无法通过相邻词位置判断方向时，是否从右向左扫描。
 */
internal fun lyricSweepRuns(
    words: List<WordWithTiming>,
    boxes: List<Rect>,
    width: Float,
    feather: Float,
    lift: Float,
    overflow: Float,
    rtl: Boolean,
): List<LyricSweepRun> {
    val runs = mutableListOf<LyricSweepRun>()
    var rowStart = 0
    while (rowStart < boxes.size) {
        val first = boxes[rowStart]
        var rowEnd = rowStart
        var bottom = first.bottom
        // 用首词的垂直中点区分换行，允许同一行的注音或字形高度略有差异。
        while (rowEnd < boxes.lastIndex && boxes[rowEnd + 1].top < first.center.y) {
            rowEnd++
            bottom = maxOf(bottom, boxes[rowEnd].bottom)
        }
        val forward = if (rowEnd == rowStart) !rtl else boxes[rowEnd].left >= first.left

        fun entry(i: Int) = if (forward) boxes[i].left else boxes[i].right

        fun exit(i: Int) = if (forward) boxes[i].right else boxes[i].left

        // 平分词间留白，保证前一词的终点与后一词的起点重合。
        fun boundary(i: Int) = (exit(i - 1) + entry(i)) * 0.5f

        // 相邻行共享一条裁剪边，避免重叠区域重复应用透明度。
        val top = first.top - if (rowStart == 0) lift + overflow else lift / 2
        val endY = if (rowEnd == boxes.lastIndex) bottom + overflow else boxes[rowEnd + 1].top - lift / 2
        val halfFeather = if (forward) feather / 2 else -feather / 2
        var start = rowStart
        while (start <= rowEnd) {
            var end = start
            while (end < rowEnd && words.connectedAt(end + 1)) end++
            val from =
                if (start > rowStart) {
                    boundary(start)
                } else if (forward) {
                    0f
                } else {
                    width
                }
            val to =
                if (end < rowEnd) {
                    boundary(end + 1)
                } else if (forward) {
                    width
                } else {
                    0f
                }
            val bounds = Rect(minOf(from, to), top, maxOf(from, to), endY)
            val edges = FloatArray(end - start + 2)
            // 两端各向外延伸半个渐变宽度，确保首词从全暗开始、末词以全亮结束。
            edges[0] = entry(start) - halfFeather
            for (i in start + 1..end) edges[i - start] = boundary(i)
            edges[edges.lastIndex] = exit(end) + halfFeather
            runs += LyricSweepRun(start, end, bounds, forward, edges, words)
            start = end + 1
        }
        rowStart = rowEnd + 1
    }
    return runs
}
