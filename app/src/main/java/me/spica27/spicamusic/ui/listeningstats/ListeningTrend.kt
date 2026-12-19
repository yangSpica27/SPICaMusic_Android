package me.spica27.spicamusic.ui.listeningstats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.storage.api.ListeningDay
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.theme.EaseOutStrong
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Spacing
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class ListeningHabitsData(
    val activeAverage: Long,
    val longestStreak: Int,
    val peak: ListeningDay?,
)

/** 天数、均值只用留存的按日汇总，不能把裁剪前的累计时长除以留存天数。 */
internal fun listeningHabits(days: List<ListeningDay>): ListeningHabitsData {
    val active = days.filter { it.playedDuration > 0L }
    var previous: Long? = null
    var streak = 0
    var longest = 0
    for (day in active) {
        streak = if (previous == day.day - 1L) streak + 1 else 1
        previous = day.day
        longest = maxOf(longest, streak)
    }
    return ListeningHabitsData(
        active.sumOf { it.playedDuration } / active.size.coerceAtLeast(1),
        longest,
        active.maxByOrNull { it.playedDuration },
    )
}

@Composable
internal fun ListeningHabits(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val habits = remember(stats.days) { listeningHabits(stats.days) }
    val peak = habits.peak ?: return
    StatsCard(modifier) {
        StatsCardTitle(R.string.stats_habits)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
            StatsMetric(formatListeningDuration(habits.activeAverage), stringResource(R.string.stats_average), Modifier.weight(1f))
            StatsMetric(
                stringResource(R.string.stats_days, habits.longestStreak),
                stringResource(R.string.stats_streak),
                Modifier.weight(1f),
            )
        }
        val date =
            LocalDate
                .ofEpochDay(
                    peak.day,
                ).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(listeningLocale()))
        Text(
            stringResource(R.string.stats_peak, date, formatListeningDuration(peak.playedDuration)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

internal data class ListeningBucket(
    val start: LocalDate,
    val duration: Long?,
)

/** 周、月按天，年按月，全部按年。缺失的历史和未来日期没有可选的时长。 */
internal fun ListeningStats.toBuckets(
    dates: ListeningPeriodDates,
    losslessShare: Boolean = false,
): List<ListeningBucket> {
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
    val grouped = days.groupBy { bucketStart(LocalDate.ofEpochDay(it.day)) }
    return generateSequence(start, ::nextBucket)
        .takeWhile { it < until }
        .map { day ->
            val records = grouped[day].orEmpty()
            val duration = records.sumOf { it.playedDuration }
            val beforeCoverage = hasIncompleteHistory && earliestAvailableDay?.let { nextBucket(day).toEpochDay() > it } != true
            val available = day <= lastAvailableDate && !beforeCoverage
            val value =
                when {
                    !available && records.isEmpty() -> null
                    !losslessShare -> duration
                    duration <= 0L -> null
                    // 按时长加权，万分比保留低于 1% 的占比。
                    else -> (records.sumOf { it.losslessDuration }.toDouble() / duration * 10_000).roundToInt().toLong()
                }
            ListeningBucket(day, value)
        }.toList()
}

@Composable
internal fun ListeningTrendCard(
    dates: ListeningPeriodDates,
    stats: ListeningStats,
    modifier: Modifier = Modifier,
    losslessShare: Boolean = false,
) {
    val buckets = remember(dates, stats, losslessShare) { stats.toBuckets(dates, losslessShare) }
    val locale = listeningLocale()
    val reduced = LocalReducedMotion.current
    val canShowCalendar = dates.period == ListeningPeriod.Month && !losslessShare
    var calendar by rememberSaveable { mutableStateOf(false) }
    StatsCard(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatsCardTitle(
                if (losslessShare) R.string.stats_lossless_trend else R.string.listening_stats_trend,
                Modifier.weight(1f),
            )
            if (canShowCalendar) {
                TextButton(onClick = { calendar = !calendar }) {
                    Text(stringResource(if (calendar) R.string.stats_bars else R.string.stats_calendar))
                }
            }
        }
        stats.comparison?.takeIf { !losslessShare }?.let {
            val difference = it.currentDuration - it.previousDuration
            val change =
                if (difference == 0L) {
                    stringResource(R.string.stats_unchanged)
                } else if (it.previousDuration == 0L) {
                    stringResource(R.string.listening_stats_comparison, "+" + formatListeningDuration(difference))
                } else {
                    val delta = difference.toDouble() / it.previousDuration
                    val percentage = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }.format(delta)
                    val ratio = if (delta > 0.0) "+$percentage" else percentage
                    stringResource(R.string.listening_stats_comparison, ratio) + " · " +
                        (if (difference > 0) "+" else "−") + formatListeningDuration(abs(difference))
                }
            Text(
                text = change,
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
            AnimatedContent(
                targetState = Triple(canShowCalendar && calendar, dates, buckets),
                contentKey = { it.first },
                transitionSpec = {
                    if (reduced) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(190)) togetherWith fadeOut(tween(110))
                    }
                },
                label = "listeningChartType",
            ) { (showCalendar, range, values) ->
                if (showCalendar) {
                    ListeningCalendar(values)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                        ListeningTrendChart(range, values, losslessShare)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningTrendChart(
    dates: ListeningPeriodDates,
    buckets: List<ListeningBucket>,
    losslessShare: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val locale = listeningLocale()
    val selectedByDefault = remember(buckets) { buckets.indices.maxBy { buckets[it].duration ?: -1L } }
    var selectedIndex by rememberSaveable(dates.period, dates.start.toEpochDay()) { mutableIntStateOf(selectedByDefault) }
    val selected = selectedIndex.takeIf { buckets.getOrNull(it)?.duration != null } ?: selectedByDefault
    val bucket = buckets[selected]
    val bucketDuration = bucket.duration?.let { if (losslessShare) share(it, 10_000L) else formatListeningDuration(it) }.orEmpty()
    val dateLabel = selectedDateLabel(dates.period, bucket.start, locale)
    val gridStep = remember(buckets, losslessShare) { if (losslessShare) 2500L else trendGridStep(buckets.maxOf { it.duration ?: 0L }) }
    val gridLines = if (losslessShare) 4 else 3
    val maxDuration = gridStep * gridLines
    val reduced = LocalReducedMotion.current
    val heights =
        buckets.map { value ->
            animateFloatAsState(
                targetValue = ((value.duration ?: 0L).toDouble() / maxDuration).toFloat(),
                animationSpec = if (reduced) snap() else tween(350, easing = EaseOutStrong),
                label = "listeningBar",
            )
        }
    val haptics = LocalHapticFeedback.current

    fun selectAt(
        x: Float,
        width: Int,
    ) {
        if (width <= 0) return
        val offset = if (rtl) width - x else x
        val index = (offset / width * buckets.size).toInt().coerceIn(0, buckets.lastIndex)
        if (buckets[index].duration != null && index != selectedIndex) {
            selectedIndex = index
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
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
            for (line in gridLines downTo 0) {
                val value = if (losslessShare) share(line * gridStep, 10_000L) else formatListeningDuration(line * gridStep)
                Text(value, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("listening_trend")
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
                        }.pointerInput(buckets, rtl, dates.start) {
                            detectTapGestures { tap -> selectAt(tap.x, size.width) }
                        }.pointerInput(buckets, rtl, dates.start) {
                            detectHorizontalDragGestures { change, _ -> selectAt(change.position.x, size.width) }
                        },
            ) {
                for (line in 0..gridLines) {
                    val y = (size.height - 1.dp.toPx()) * line / gridLines + 0.5.dp.toPx()
                    drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val step = size.width / buckets.size
                val width = (step * 0.62f).coerceAtMost(20.dp.toPx())
                val radius = CornerRadius(minOf(width / 2, 3.dp.toPx()))
                heights.forEachIndexed { index, fraction ->
                    val level = fraction.value
                    if (level <= 0f) return@forEachIndexed
                    val height = (size.height * level).coerceAtLeast(1.dp.toPx())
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
