package me.spica27.spicamusic.ui.listeningstats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.theme.Spacing
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

internal data class ListeningBucket(
    val start: LocalDate,
    val duration: Long?,
)

/** 周、月按天，年按月，全部按年。缺失的历史和未来日期没有可选的时长。 */
internal fun ListeningStats.toBuckets(dates: ListeningPeriodDates): List<ListeningBucket> {
    fun bucketStart(date: LocalDate): LocalDate =
        when (dates.period) {
            ListeningPeriod.Week, ListeningPeriod.Month -> date
            ListeningPeriod.Year -> date.withDayOfMonth(1)
            ListeningPeriod.All -> date.withDayOfYear(1)
        }

    fun nextBucket(date: LocalDate): LocalDate =
        when (dates.period) {
            ListeningPeriod.Week, ListeningPeriod.Month -> date.plusDays(1)
            ListeningPeriod.Year -> date.plusMonths(1)
            ListeningPeriod.All -> date.plusYears(1)
        }

    val start =
        if (dates.period == ListeningPeriod.All) {
            bucketStart(days.firstOrNull()?.let { LocalDate.ofEpochDay(it.day) } ?: dates.today)
        } else {
            dates.start
        }
    // 调回系统日期后，「全部」仍应包含已入库的日期，与累计时长保持一致。
    val lastAvailableDate =
        if (dates.period == ListeningPeriod.All) {
            days.lastOrNull()?.let { maxOf(LocalDate.ofEpochDay(it.day), dates.today) } ?: dates.today
        } else {
            dates.today
        }
    val until = if (dates.period == ListeningPeriod.All) lastAvailableDate.plusDays(1) else dates.until
    val durations = days.groupingBy { bucketStart(LocalDate.ofEpochDay(it.day)) }.fold(0L) { sum, day -> sum + day.playedDuration }
    return generateSequence(start, ::nextBucket)
        .takeWhile { it < until }
        .map { day ->
            val duration = durations[day]
            val beforeCoverage = hasIncompleteHistory && earliestAvailableDay?.let { nextBucket(day).toEpochDay() > it } != true
            val available = day <= lastAvailableDate && !beforeCoverage
            ListeningBucket(day, duration ?: 0L.takeIf { available })
        }.toList()
}

@Composable
internal fun ListeningTrendCard(
    dates: ListeningPeriodDates,
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val buckets = remember(dates, stats) { stats.toBuckets(dates) }
    val locale = listeningLocale()
    StatsCard(modifier) {
        StatsCardTitle(R.string.listening_stats_trend)
        stats.comparison?.takeIf { it.previousDuration > 0 }?.let {
            val delta = (it.currentDuration.toDouble() - it.previousDuration) / it.previousDuration
            val percentage = NumberFormat.getPercentInstance(locale).format(delta)
            Text(
                text = stringResource(R.string.listening_stats_comparison, if (delta > 0.0) "+$percentage" else percentage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (buckets.none { it.duration != null }) {
            Text(
                text = stringResource(R.string.listening_stats_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ListeningTrendChart(dates, buckets)
        }
    }
}

@Composable
private fun ListeningTrendChart(
    dates: ListeningPeriodDates,
    buckets: List<ListeningBucket>,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val locale = listeningLocale()
    val selectedByDefault = remember(buckets) { buckets.indices.maxBy { buckets[it].duration ?: -1L } }
    var selectedIndex by rememberSaveable(dates.period, dates.start.toEpochDay()) { mutableIntStateOf(selectedByDefault) }
    val selected = selectedIndex.takeIf { buckets.getOrNull(it)?.duration != null } ?: selectedByDefault
    val bucket = buckets[selected]
    val bucketDuration = bucket.duration?.let { formatListeningDuration(it) }.orEmpty()
    val dateLabel = selectedDateLabel(dates.period, bucket.start, locale)
    val gridStep = remember(buckets) { trendGridStep(buckets.maxOf { it.duration ?: 0L }) }
    val maxDuration = gridStep * 3
    val previous = (selected - 1 downTo 0).firstOrNull { buckets[it].duration != null }
    val next = (selected + 1..buckets.lastIndex).firstOrNull { buckets[it].duration != null }
    val previousLabel = stringResource(R.string.previous)
    val nextLabel = stringResource(R.string.next)
    val selectedLabel = stringResource(R.string.listening_stats_bucket_value, dateLabel, bucketDuration)

    Text(
        text = selectedLabel,
        style = MaterialTheme.typography.labelMedium,
        color = colors.onPrimaryContainer,
        modifier =
            Modifier
                .background(
                    colors.primaryContainer,
                    CircleShape,
                ).padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Small), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.height(140.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            for (line in 3 downTo 0) {
                Text(formatListeningDuration(line * gridStep), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .semantics {
                            contentDescription = selectedLabel
                            customActions =
                                buildList {
                                    previous?.let { index ->
                                        add(
                                            CustomAccessibilityAction(previousLabel) {
                                                selectedIndex = index
                                                true
                                            },
                                        )
                                    }
                                    next?.let { index ->
                                        add(
                                            CustomAccessibilityAction(nextLabel) {
                                                selectedIndex = index
                                                true
                                            },
                                        )
                                    }
                                }
                        }.pointerInput(buckets, rtl) {
                            detectTapGestures { tap ->
                                val offset = if (rtl) size.width - tap.x else tap.x
                                val index = (offset / size.width * buckets.size).toInt().coerceIn(0, buckets.lastIndex)
                                if (buckets[index].duration != null) selectedIndex = index
                            }
                        },
            ) {
                for (line in 0..3) {
                    val y = (size.height - 1.dp.toPx()) * line / 3 + 0.5.dp.toPx()
                    drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val step = size.width / buckets.size
                val width = (step * 0.62f).coerceAtMost(20.dp.toPx())
                val radius = CornerRadius(minOf(width / 2, 3.dp.toPx()))
                buckets.forEachIndexed { index, item ->
                    val duration = item.duration ?: return@forEachIndexed
                    if (duration <= 0L) return@forEachIndexed
                    val height = (size.height * (duration.toDouble() / maxDuration)).toFloat().coerceAtLeast(1.dp.toPx())
                    val column = if (rtl) buckets.lastIndex - index else index
                    drawRoundRect(
                        color = if (index == selected) colors.primary else colors.primary.copy(alpha = 0.32f),
                        topLeft = Offset(step * (column + 0.5f) - width / 2, size.height - height),
                        size = Size(width, height),
                        cornerRadius = radius,
                    )
                }
            }
            TrendAxis(dates.period, buckets, locale)
        }
    }
}

@Composable
private fun selectedDateLabel(
    period: ListeningPeriod,
    date: LocalDate,
    locale: Locale,
): String =
    when (period) {
        ListeningPeriod.Week, ListeningPeriod.Month -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
        ListeningPeriod.Year -> date.format(DateTimeFormatter.ofPattern(stringResource(R.string.listening_stats_month_pattern), locale))
        ListeningPeriod.All -> date.format(DateTimeFormatter.ofPattern(stringResource(R.string.listening_stats_year_pattern), locale))
    }

@Composable
private fun TrendAxis(
    period: ListeningPeriod,
    buckets: List<ListeningBucket>,
    locale: Locale,
) {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val tickInterval =
        when (period) {
            ListeningPeriod.Week -> 1
            ListeningPeriod.Month -> 7
            ListeningPeriod.Year -> 3
            ListeningPeriod.All -> (buckets.size + 4) / 5
        }
    val ticks = buckets.indices.step(tickInterval).toList()
    val numbers = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    Layout(
        content = {
            ticks.forEach { index ->
                val day = buckets[index].start
                val label =
                    when (period) {
                        ListeningPeriod.Week -> day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                        ListeningPeriod.Month -> numbers.format(day.dayOfMonth)
                        ListeningPeriod.Year -> numbers.format(day.monthValue)
                        ListeningPeriod.All -> numbers.format(day.year)
                    }
                Text(label, style = style, color = color, maxLines = 1)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val tickConstraints = constraints.copy(minWidth = 0, maxWidth = width / ticks.size)
        val labels = measurables.map { it.measure(tickConstraints) }
        layout(width, labels.maxOf { it.height }) {
            labels.forEachIndexed { index, label ->
                val center = (width * (ticks[index] + 0.5f) / buckets.size).roundToInt()
                label.placeRelative((center - label.width / 2).coerceIn(0, width - label.width), 0)
            }
        }
    }
}

private fun trendGridStep(maxDuration: Long): Long {
    val minute = 60_000L
    val hour = 60 * minute
    return listOf(minute, 5 * minute, 15 * minute, 30 * minute, hour, 2 * hour).firstOrNull { it * 3 >= maxDuration }
        ?: ((maxDuration - 1) / (3 * hour) + 1) * hour
}
