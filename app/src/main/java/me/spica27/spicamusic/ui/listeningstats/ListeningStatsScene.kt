package me.spica27.spicamusic.ui.listeningstats

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.basic_widget.GroupedPageScaffold
import me.spica27.spicamusic.ui.basic_widget.SongRow
import me.spica27.spicamusic.ui.basic_widget.SongRowContent
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.androidx.compose.koinViewModel
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class ListeningTab(
    @param:StringRes val titleRes: Int,
) {
    Overview(R.string.listening_stats_overview),
    Quality(R.string.listening_stats_quality),
}

@Composable
internal fun ListeningStatsScreen() {
    val backStack = LocalBackStack.current
    val context = LocalContext.current
    val viewModel: ListeningStatsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(ListeningTab.Overview) }
    LifecycleStartEffect(context, viewModel) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) = viewModel.refreshDate()
            }
        val filter =
            IntentFilter(Intent.ACTION_DATE_CHANGED).apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        // 页面持续打开时也跟随午夜、手动调时和时区变化刷新日期。
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        viewModel.refreshDate()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }

    GroupedPageScaffold(
        title = stringResource(R.string.listening_stats),
        navigationIcon = {
            IconButton(onClick = { backStack.removeLastOrNull() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
    ) {
        item(key = "filters", contentType = "filters") {
            ListeningFilters(
                tab = tab,
                dates = state.dates,
                onTabSelected = { tab = it },
                onPeriodSelected = viewModel::selectPeriod,
                onPeriodMoved = viewModel::movePeriod,
                modifier = Modifier.statsSection(),
            )
        }
        when (val content = state.content) {
            ListeningStatsContent.Loading ->
                item(key = "loading", contentType = "loading") {
                    Box(Modifier.statsSection().padding(Spacing.ExtraLarge), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

            ListeningStatsContent.Error ->
                item(key = "error", contentType = "message") {
                    StatsMessage(R.string.listening_stats_error, Modifier.statsSection()) {
                        TextButton(onClick = viewModel::retry) { Text(stringResource(R.string.retry)) }
                    }
                }

            is ListeningStatsContent.Ready -> {
                val stats = content.stats
                val partial = stats.hasIncompleteHistory && stats.earliestAvailableDay?.let { state.dates.range.fromDay > it } != true
                when {
                    stats.totals.playEventCount == 0L && !partial ->
                        item(key = "empty", contentType = "message") {
                            StatsMessage(R.string.listening_stats_empty, Modifier.statsSection())
                        }

                    stats.totals.playEventCount == 0L ->
                        item(key = "unavailable", contentType = "message") {
                            StatsMessage(R.string.listening_stats_unavailable, Modifier.statsSection())
                        }

                    tab == ListeningTab.Overview -> {
                        item(key = "totals", contentType = "totals") { ListeningOverview(stats, Modifier.statsSection()) }
                        item(key = "trend", contentType = "trend") { ListeningTrendCard(state.dates, stats, Modifier.statsSection()) }
                        if (content.topSongs.isNotEmpty()) {
                            item(
                                key = "top_songs",
                                contentType = "top_songs",
                            ) { ListeningTopSongs(content.topSongs, Modifier.statsSection()) }
                        }
                    }

                    else ->
                        item(key = "quality", contentType = "quality") { ListeningQuality(stats, Modifier.statsSection()) }
                }
                if (partial) {
                    item(key = "coverage", contentType = "coverage") {
                        Text(
                            text = stringResource(R.string.listening_stats_incomplete_history),
                            modifier = Modifier.statsSection().padding(horizontal = Spacing.Large),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningFilters(
    tab: ListeningTab,
    dates: ListeningPeriodDates,
    onTabSelected: (ListeningTab) -> Unit,
    onPeriodSelected: (ListeningPeriod) -> Unit,
    onPeriodMoved: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .selectableGroup()
                    .padding(Spacing.ExtraSmall),
        ) {
            ListeningTab.entries.forEach {
                StatsFilter(
                    label = stringResource(it.titleRes),
                    selected = tab == it,
                    role = Role.Tab,
                    onClick = { onTabSelected(it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            ListeningPeriod.entries.forEach {
                StatsFilter(
                    label = stringResource(it.titleRes),
                    selected = dates.period == it,
                    role = Role.RadioButton,
                    onClick = { onPeriodSelected(it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (dates.period != ListeningPeriod.All) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(onClick = { onPeriodMoved(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous))
                }
                Text(
                    text = periodLabel(dates),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false).padding(horizontal = Spacing.Small),
                )
                IconButton(onClick = { onPeriodMoved(1) }, enabled = !dates.isCurrent) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next))
                }
            }
        }
    }
}

@Composable
private fun StatsFilter(
    label: String,
    selected: Boolean,
    role: Role,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container =
        when {
            selected -> colors.primaryContainer
            role == Role.Tab -> colors.surfaceContainerHigh
            else -> colors.surfaceContainerLow
        }
    Box(
        modifier =
            modifier
                .clip(CircleShape)
                .background(container)
                .selectable(selected = selected, role = role, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = Spacing.ExtraSmall, vertical = Spacing.Small),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun periodLabel(dates: ListeningPeriodDates): String {
    val locale = listeningLocale()
    return when (dates.period) {
        ListeningPeriod.Week -> {
            val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
            stringResource(R.string.listening_stats_date_range, dates.start.format(formatter), dates.until.minusDays(1).format(formatter))
        }

        ListeningPeriod.Month ->
            dates.start.format(
                DateTimeFormatter.ofPattern(stringResource(R.string.listening_stats_month_pattern), locale),
            )
        ListeningPeriod.Year ->
            dates.start.format(
                DateTimeFormatter.ofPattern(stringResource(R.string.listening_stats_year_pattern), locale),
            )
        ListeningPeriod.All -> stringResource(R.string.listening_stats_all)
    }
}

@Composable
private fun ListeningOverview(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val numbers = NumberFormat.getIntegerInstance(listeningLocale())
    StatsCard(modifier) {
        StatsMetric(
            value = formatListeningDuration(stats.totals.totalPlayedDuration),
            label = stringResource(R.string.listening_stats_duration),
            prominent = true,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
            StatsMetric(
                numbers.format(stats.totals.playEventCount),
                stringResource(R.string.listening_stats_play_records),
                Modifier.weight(1f),
            )
            StatsMetric(
                numbers.format(stats.totals.uniqueSongCount),
                stringResource(R.string.listening_stats_tracks_heard),
                Modifier.weight(1f),
            )
            StatsMetric(
                numbers.format(
                    stats.days.count {
                        it.playedDuration > 0
                    },
                ),
                stringResource(R.string.listening_stats_active_days),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ListeningTopSongs(
    items: List<TopSongDisplayItem>,
    modifier: Modifier = Modifier,
) {
    val player = LocalPlayerViewModel.current
    val backStack = LocalBackStack.current
    StatsCard(modifier) {
        StatsCardTitle(R.string.listening_stats_top_songs)
        items.forEach { item ->
            val song = item.song
            val title = song?.displayName ?: stringResource(R.string.unknown_song)
            val artist =
                song?.artist?.takeIf { it.isNotBlank() } ?: stringResource(
                    if (song == null) R.string.listening_stats_unavailable_song else R.string.unknown_artist,
                )
            SongRow(
                content =
                    SongRowContent(
                        title = AnnotatedString(title),
                        subtitle = AnnotatedString(artist),
                        artwork = song?.artwork(),
                        durationText = formatListeningDuration(item.totalDuration),
                    ),
                enabled = song != null,
                onClick = song?.let { { player.playSong(it) } },
                onLongClick = song?.let { { backStack.add(SongMenuRoute(it)) } },
            )
        }
    }
}

@Composable
private fun StatsMessage(
    @StringRes message: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    StatsCard(modifier) {
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

private fun Modifier.statsSection(): Modifier =
    fillMaxWidth()
        .wrapContentWidth()
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding)
        .padding(bottom = Spacing.Medium)

@Composable
internal fun StatsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = Shapes.ExtraLargeCornerBasedShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.Large),
            verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
            content = content,
        )
    }
}

@Composable
internal fun StatsCardTitle(
    @StringRes label: Int,
    modifier: Modifier = Modifier,
) {
    Text(stringResource(label), modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun StatsMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
        if (prominent) Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val style = if (prominent) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge
        Text(value, style = style.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
        if (!prominent) Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun listeningLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun formatListeningDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    return when {
        totalMinutes >= 60 -> stringResource(R.string.hours_minutes, totalMinutes / 60, totalMinutes % 60)
        durationMs in 1..59_999 -> stringResource(R.string.less_than_1_minute)
        else -> stringResource(R.string.minutes, totalMinutes)
    }
}
