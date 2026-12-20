@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import java.time.ZonedDateTime
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MAX_HOURS = 4
private const val STEP_MINUTES = 5

internal fun initialSleepTimerMinutes(activeMinutes: Int?): Int {
    val minutes = (activeMinutes ?: 20).coerceIn(STEP_MINUTES, MAX_HOURS * 60)
    return (minutes + STEP_MINUTES / 2) / STEP_MINUTES * STEP_MINUTES
}

@Composable
internal fun SleepTimerDurationPicker(
    initialMinutes: Int,
    compact: Boolean,
    timerActive: Boolean,
    enabled: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onStart: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hours = rememberPagerState(initialPage = initialMinutes / 60) { MAX_HOURS + 1 }
    val minutes = rememberPagerState(initialPage = initialMinutes % 60 / STEP_MINUTES) { 60 / STEP_MINUTES }
    // 到达上限时只显示 00，退回较小的小时数时保留之前选中的分钟。
    val visibleMinutes = if (hours.currentPage == MAX_HOURS) rememberPagerState { 1 } else minutes
    val duration = hours.currentPage * 60 + visibleMinutes.currentPage * STEP_MINUTES
    val gap = if (compact) Spacing.Small else Spacing.Large

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Large, vertical = gap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = enabled) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.back), Modifier.size(28.dp))
            }
            Text(
                text = stringResource(R.string.settings_sleep_timer_custom),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = onClose, enabled = enabled) {
                Icon(Icons.Rounded.Close, stringResource(R.string.cancel), Modifier.size(22.dp))
            }
        }

        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            DurationWheels(hours, visibleMinutes, compact)
            StopTimePreview(duration)
        }

        Button(
            enabled = enabled && duration > 0,
            onClick = {
                // 惯性滚动时按下确认，以高亮行的读数为准。
                hours.requestScrollToPage(hours.currentPage)
                visibleMinutes.requestScrollToPage(visibleMinutes.currentPage)
                onStart(duration)
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.Small))
            Text(
                text = stringResource(if (timerActive) R.string.settings_sleep_timer_restart else R.string.settings_sleep_timer_start),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun DurationWheels(
    hours: PagerState,
    minutes: PagerState,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val lineHeight = MaterialTheme.typography.headlineMedium.lineHeight
    val rowHeight = with(LocalDensity.current) { (lineHeight.toDp() + Spacing.Small).coerceAtLeast(48.dp) }
    val sideRows = if (compact) 1 else 2
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(Shapes.ExtraLarge1CornerBasedShape)
                .background(colors.surfaceContainerLowest)
                .height(rowHeight * (sideRows * 2 + 1)),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Small)
                .height(rowHeight)
                .background(colors.primaryContainer, Shapes.LargeCornerBasedShape),
        )
        Row(Modifier.fillMaxSize()) {
            DurationWheel(
                state = hours,
                unit = stringResource(R.string.settings_sleep_timer_unit_hours),
                step = 1,
                inset = rowHeight * sideRows,
                modifier = Modifier.weight(1f),
            )
            DurationWheel(
                state = minutes,
                unit = stringResource(R.string.settings_sleep_timer_unit_minutes),
                step = STEP_MINUTES,
                inset = rowHeight * sideRows,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DurationWheel(
    state: PagerState,
    unit: String,
    step: Int,
    inset: Dp,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val locale = LocalLocale.current.platformLocale
    val numberStyle = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum")
    val numberInset = with(LocalDensity.current) { (numberStyle.fontSize.toDp() + Spacing.Large).coerceAtLeast(44.dp) }
    val labels =
        remember(locale, step, state.pageCount) {
            List(state.pageCount) { index -> String.format(locale, if (step == 1) "%d" else "%02d", index * step) }
        }
    LaunchedEffect(state, haptics) {
        snapshotFlow { state.currentPage }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    fun select(page: Int): Boolean {
        if (page !in labels.indices || page == state.currentPage) return false
        scope.launch {
            if (reducedMotion) state.scrollToPage(page) else state.animateScrollToPage(page)
        }
        return true
    }

    // 每列是一个可调节的无障碍控件，避免逐个朗读屏幕上的相邻数字。
    Box(
        modifier =
            modifier
                .clearAndSetSemantics {
                    contentDescription = unit
                    stateDescription = labels[state.currentPage]
                    if (labels.size > 1) {
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(
                                current = state.currentPage * step.toFloat(),
                                range = 0f..(labels.lastIndex * step.toFloat()),
                                steps = labels.size - 2,
                            )
                        setProgress { select((it / step).roundToInt()) }
                    }
                }.onKeyEvent {
                    if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (it.key) {
                        Key.DirectionUp -> select(state.currentPage - 1)
                        Key.DirectionDown -> select(state.currentPage + 1)
                        else -> false
                    }
                }.focusable(enabled = labels.size > 1),
        contentAlignment = Alignment.Center,
    ) {
        VerticalPager(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = inset),
            flingBehavior = PagerDefaults.flingBehavior(state, pagerSnapDistance = PagerSnapDistance.atMost(4)),
            overscrollEffect = null,
        ) { page ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = null, indication = null) { select(page) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labels[page],
                    style = numberStyle,
                    fontWeight = FontWeight.Medium,
                    color =
                        if (page == state.currentPage) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    maxLines = 1,
                    modifier =
                        Modifier.padding(end = numberInset).graphicsLayer {
                            val distance = abs(state.getOffsetDistanceInPages(page)).coerceAtMost(2.5f)
                            alpha = (1f - distance * 0.37f).coerceIn(0f, 1f)
                            if (!reducedMotion) {
                                scaleX = 1f - distance * 0.10f
                                scaleY = 1f - distance * 0.16f
                            }
                        },
                )
            }
        }
        Text(
            text = unit,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(start = 52.dp),
        )
    }
}

@Composable
private fun StopTimePreview(durationMinutes: Int) {
    val context = LocalContext.current
    val locale = LocalLocale.current
    val clockFormat = remember(context, locale) { DateFormat.getTimeFormat(context) }
    val now by produceState(initialValue = ZonedDateTime.now()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = ZonedDateTime.now()
        }
    }
    val deadline = now.plusMinutes(durationMinutes.toLong())
    val time = clockFormat.format(Date.from(deadline.toInstant()))
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        Icon(
            Icons.Rounded.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        if (durationMinutes == 0) {
            Text(
                text = stringResource(R.string.settings_sleep_timer_minimum, STEP_MINUTES),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_sleep_timer_stop_time),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = Spacing.Small),
                )
                Text(
                    text =
                        if (deadline.toLocalDate() == now.toLocalDate()) {
                            time
                        } else {
                            stringResource(R.string.settings_sleep_timer_tomorrow, time)
                        },
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
