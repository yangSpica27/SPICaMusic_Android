package me.spica27.spicamusic.ui.listeningstats

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** 与周统计一致，从周一开始。无记录的历史与未来日期不可选，静默日可选且显示零分钟。 */
@Composable
internal fun ListeningCalendar(
    days: List<ListeningBucket>,
    modifier: Modifier = Modifier,
) {
    val first = days.first().start
    val offset = first.dayOfWeek.value - 1
    val peak = days.indices.maxBy { days[it].duration ?: -1L }
    val max = (days[peak].duration ?: 0L).coerceAtLeast(1L)
    var selected by rememberSaveable(first.toEpochDay()) { mutableIntStateOf(peak) }
    val active = selected.takeIf { days.getOrNull(it)?.duration != null } ?: peak
    val locale = listeningLocale()
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val colors = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
        val day = days[active]
        Text(
            text =
                stringResource(
                    R.string.listening_stats_bucket_value,
                    day.start.format(formatter),
                    formatListeningDuration(
                        day.duration ?: 0L,
                    ),
                ),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
            DayOfWeek.entries.forEach { weekday ->
                Text(
                    weekday.getDisplayName(TextStyle.NARROW, locale),
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        repeat((offset + days.size + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
                repeat(7) { column ->
                    val index = week * 7 + column - offset
                    val item = days.getOrNull(index)
                    if (item == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val duration = item.duration
                        val target =
                            when {
                                index == active -> colors.primary
                                duration == null -> Color.Transparent
                                duration == 0L -> colors.surfaceContainerHigh
                                else -> lerp(colors.surfaceContainerLowest, colors.primary, 0.12f + 0.32f * duration / max)
                            }
                        val tint by animateColorAsState(target, if (reduced) snap() else tween(200), label = "calendarDay")
                        val description =
                            stringResource(
                                R.string.listening_stats_bucket_value,
                                item.start.format(formatter),
                                duration?.let { formatListeningDuration(it) } ?: stringResource(R.string.listening_stats_unavailable),
                            )
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(Spacing.Small))
                                    .background(tint)
                                    .selectable(index == active, enabled = duration != null, role = Role.Button) { selected = index }
                                    .semantics { contentDescription = description },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.start.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color =
                                    when {
                                        index == active -> colors.onPrimary
                                        duration == null -> colors.outline
                                        else -> colors.onSurface
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}
