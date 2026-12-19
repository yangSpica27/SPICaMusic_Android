package me.spica27.spicamusic.ui.listeningstats

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.basic_widget.LargeTitleScaffold
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.EaseOutStrong
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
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
    Ranking(R.string.listening_stats_ranking),
    Quality(R.string.listening_stats_quality),
}

@Composable
internal fun ListeningStatsScreen() {
    val backStack = LocalBackStack.current
    val player = LocalPlayerViewModel.current
    val context = LocalContext.current
    val viewModel: ListeningStatsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, context) {
        viewModel.saveMessages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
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

    ListeningStatsPage(
        state = state,
        onBack = { backStack.removeLastOrNull() },
        selectPeriod = viewModel::selectPeriod,
        movePeriod = viewModel::movePeriod,
        sortByCount = viewModel::sortByCount,
        saveRanking = viewModel::saveRanking,
        playSong = player::playSong,
        retry = viewModel::retry,
    )
}

@Composable
internal fun ListeningStatsPage(
    state: ListeningStatsUiState,
    onBack: () -> Unit,
    selectPeriod: (ListeningPeriod) -> Unit,
    movePeriod: (Long) -> Unit,
    sortByCount: (Boolean) -> Unit,
    saveRanking: (String, List<Long>) -> Unit,
    playSong: (Song) -> Unit,
    retry: () -> Unit,
) {
    val pager = rememberPagerState { ListeningTab.entries.size }
    var ranking by rememberSaveable { mutableStateOf(RankingKind.Songs) }
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val compact =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp() < 480.dp
        }
    val onTab: (ListeningTab) -> Unit = { tab ->
        scope.launch {
            if (reduced) {
                pager.scrollToPage(tab.ordinal)
            } else {
                pager.animateScrollToPage(tab.ordinal, animationSpec = tween(250, easing = EaseOutStrong))
            }
        }
    }
    val navigation: @Composable () -> Unit = {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
    }
    val pages: @Composable ColumnScope.() -> Unit = {
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) { page ->
            val tab = ListeningTab.entries[page]
            AnimatedContent(
                targetState = state,
                // 同一内容态复用图表和列表，只在加载、空态、出错和有数据之间淡入淡出。
                contentKey = { snapshot ->
                    when (val data = snapshot.content) {
                        is ListeningStatsContent.Ready -> data.stats.totals.playEventCount > 0L
                        else -> data
                    }
                },
                transitionSpec = {
                    if (reduced) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                    }
                },
                label = "listeningContent",
                modifier = Modifier.fillMaxSize(),
            ) { snapshot ->
                val content = snapshot.content
                val stats = (content as? ListeningStatsContent.Ready)?.stats
                val partial =
                    stats != null &&
                        stats.hasIncompleteHistory &&
                        stats.earliestAvailableDay?.let { snapshot.dates.range.fromDay > it } != true
                LazyColumn(Modifier.fillMaxSize().testTag("stats_${tab.name}")) {
                    if (compact) {
                        item("period", "period") {
                            PeriodControls(snapshot.dates, selectPeriod, movePeriod)
                        }
                    }
                    when (content) {
                        ListeningStatsContent.Loading ->
                            item("loading") {
                                Box(Modifier.statsSection().padding(Spacing.ExtraLarge), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        ListeningStatsContent.Error ->
                            item("error") {
                                StatsMessage(R.string.listening_stats_error, Modifier.statsSection()) {
                                    TextButton(onClick = retry) { Text(stringResource(R.string.retry)) }
                                }
                            }
                        is ListeningStatsContent.Ready -> {
                            val data = content.stats
                            when {
                                data.totals.playEventCount == 0L ->
                                    item("empty") {
                                        StatsMessage(
                                            if (partial) R.string.listening_stats_unavailable else R.string.listening_stats_empty,
                                            Modifier.statsSection(),
                                        )
                                    }
                                tab == ListeningTab.Overview -> {
                                    item("totals", "totals") { ListeningOverview(data, Modifier.statsSection()) }
                                    item("trend", "trend") { ListeningTrendCard(snapshot.dates, data, Modifier.statsSection()) }
                                    item("habits", "habits") { ListeningHabits(data, Modifier.statsSection()) }
                                }
                                tab == ListeningTab.Ranking ->
                                    listeningRankings(
                                        snapshot.dates,
                                        content,
                                        ranking,
                                        { ranking = it },
                                        sortByCount,
                                        saveRanking,
                                        playSong,
                                        reduced,
                                    )
                                else ->
                                    item("quality", "quality") {
                                        ListeningQuality(snapshot.dates, data, Modifier.statsSection())
                                    }
                            }
                        }
                    }
                    if (partial) {
                        item("coverage", "coverage") {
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
    if (compact) {
        // 矮窗口仅固定返回键和分页栏，日期与周期选择随内容一同滚动。
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall), verticalAlignment = Alignment.CenterVertically) {
                    navigation()
                    ListeningTabs(pager, onTab, Modifier.weight(1f).padding(end = Spacing.Medium))
                }
                pages()
            }
        }
    } else {
        LargeTitleScaffold(title = stringResource(R.string.listening_stats), navigationIcon = navigation) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                ListeningTabs(pager, onTab, Modifier.statsSection(bottom = Spacing.ExtraSmall))
                PeriodControls(state.dates, selectPeriod, movePeriod)
                pages()
            }
        }
    }
}

@Composable
private fun ListeningTabs(
    pager: PagerState,
    onTabSelected: (ListeningTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    Box(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .padding(Spacing.ExtraSmall),
    ) {
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(1f / ListeningTab.entries.size)
                    .graphicsLayer {
                        translationX = size.width * direction * (pager.currentPage + pager.currentPageOffsetFraction)
                    }.background(colors.primaryContainer, CircleShape),
            )
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            ListeningTab.entries.forEach { tab ->
                StatsFilter(
                    label = stringResource(tab.titleRes),
                    selected = pager.currentPage == tab.ordinal,
                    role = Role.Tab,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PeriodControls(
    dates: ListeningPeriodDates,
    onPeriodSelected: (ListeningPeriod) -> Unit,
    onPeriodMoved: (Long) -> Unit,
) {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val reduced = LocalReducedMotion.current
    Column(modifier = Modifier.statsSection(), verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            ListeningPeriod.entries.forEach { period ->
                StatsFilter(
                    label = stringResource(period.titleRes),
                    selected = dates.period == period,
                    role = Role.RadioButton,
                    onClick = { onPeriodSelected(period) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        AnimatedVisibility(
            visible = dates.period != ListeningPeriod.All,
            enter = if (reduced) EnterTransition.None else expandVertically(tween(180)) + fadeIn(tween(160)),
            exit = if (reduced) ExitTransition.None else shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(onClick = { onPeriodMoved(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous))
                }
                AnimatedContent(
                    targetState = dates,
                    modifier = Modifier.weight(1f, fill = false).padding(horizontal = Spacing.Small),
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        val sign = if (targetState.start > initialState.start) direction else -direction
                        when {
                            reduced -> EnterTransition.None togetherWith ExitTransition.None
                            targetState.period != initialState.period -> fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                            else ->
                                (
                                    slideInHorizontally(
                                        tween(220, easing = EaseOutStrong),
                                    ) { sign * it / 4 } + fadeIn(tween(180))
                                ) togetherWith
                                    (slideOutHorizontally(tween(180)) { -sign * it / 4 } + fadeOut(tween(120)))
                        }
                    },
                    label = "listeningDates",
                ) { range ->
                    Text(
                        text = periodLabel(range),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
                IconButton(onClick = { onPeriodMoved(1) }, enabled = !dates.isCurrent) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next))
                }
            }
        }
    }
}

@Composable
internal fun StatsFilter(
    label: String,
    selected: Boolean,
    role: Role,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spec = if (LocalReducedMotion.current) snap<androidx.compose.ui.graphics.Color>() else tween(180)
    val container by animateColorAsState(
        when {
            role == Role.Tab -> androidx.compose.ui.graphics.Color.Transparent
            selected -> colors.primaryContainer
            else -> colors.surfaceContainerLow
        },
        spec,
        label = "filterSurface",
    )
    val tint by animateColorAsState(if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant, spec, label = "filterText")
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
            color = tint,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun periodLabel(dates: ListeningPeriodDates): String {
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
    StatsCard(modifier, highlighted = true) {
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
internal fun StatsMessage(
    @StringRes message: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    StatsCard(modifier) {
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

internal fun Modifier.statsSection(bottom: Dp = Spacing.Medium): Modifier =
    fillMaxWidth()
        .wrapContentWidth()
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding)
        .padding(bottom = bottom)

@Composable
internal fun StatsCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = Shapes.ExtraLargeCornerBasedShape,
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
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
    supporting: String? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
        if (prominent) Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val style = if (prominent) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge
        val reduced = LocalReducedMotion.current
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (slideInVertically(tween(300, easing = EaseOutStrong)) { it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(110)))
                }
            },
            label = "statValue",
        ) { target ->
            Text(target, style = style.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
        }
        if (!prominent) Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (supporting != null) Text(supporting, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
