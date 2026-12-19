package me.spica27.spicamusic.ui.listeningstats

import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.feature.library.domain.PlaylistUseCases
import me.spica27.spicamusic.feature.library.domain.SongUseCases
import me.spica27.spicamusic.storage.api.ListeningDateRange
import me.spica27.spicamusic.storage.api.ListeningStats
import timber.log.Timber
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.coroutines.cancellation.CancellationException

data class TopSongDisplayItem(
    val songId: Long,
    val song: Song?,
    val totalDuration: Long,
    val playCount: Long,
)

internal enum class ListeningPeriod(
    @param:StringRes val titleRes: Int,
) {
    Week(R.string.listening_stats_week),
    Month(R.string.listening_stats_month),
    Year(R.string.listening_stats_year),
    All(R.string.listening_stats_all),
    ;

    fun startOf(date: LocalDate): LocalDate =
        when (this) {
            Week -> date.minusDays((date.dayOfWeek.value - 1).toLong())
            Month -> date.withDayOfMonth(1)
            Year -> date.withDayOfYear(1)
            All -> LocalDate.MIN
        }

    fun move(
        start: LocalDate,
        step: Long,
    ): LocalDate =
        when (this) {
            Week -> start.plusWeeks(step)
            Month -> start.plusMonths(step)
            Year -> start.plusYears(step)
            All -> start
        }
}

@Parcelize
internal data class ListeningSelection(
    val period: ListeningPeriod,
    // null 跟随当前日期，跨日重新进入页面时仍保持在当前周期。
    val anchorDay: Long? = null,
    val byCount: Boolean = false,
) : Parcelable

internal data class ListeningPeriodDates(
    val period: ListeningPeriod,
    val anchor: LocalDate,
    val today: LocalDate,
) {
    val start: LocalDate = period.startOf(anchor)
    val until: LocalDate = if (period == ListeningPeriod.All) today.plusDays(1) else period.move(start, 1)
    val isCurrent: Boolean = start == period.startOf(today)
    val range =
        ListeningDateRange(
            fromDay = start.toEpochDay(),
            untilDay = if (period == ListeningPeriod.All) Long.MAX_VALUE else minOf(until, today.plusDays(1)).toEpochDay(),
        )

    fun comparisonRanges(): Pair<ListeningDateRange, ListeningDateRange>? {
        if (period == ListeningPeriod.All) return null
        val previousStart = period.move(start, -1)
        // 当前周期只比较已经结束的自然日，短月也使用相同的天数。
        val days = minOf(ChronoUnit.DAYS.between(start, minOf(until, today)), ChronoUnit.DAYS.between(previousStart, start))
        if (days <= 0) return null
        return ListeningDateRange(start.toEpochDay(), start.toEpochDay() + days) to
            ListeningDateRange(previousStart.toEpochDay(), previousStart.toEpochDay() + days)
    }
}

internal sealed interface ListeningStatsContent {
    data object Loading : ListeningStatsContent

    data object Error : ListeningStatsContent

    data class Ready(
        val stats: ListeningStats,
        val topSongs: List<TopSongDisplayItem>,
    ) : ListeningStatsContent
}

internal data class ListeningStatsUiState(
    val dates: ListeningPeriodDates,
    val content: ListeningStatsContent = ListeningStatsContent.Loading,
)

@OptIn(ExperimentalCoroutinesApi::class)
internal class ListeningStatsViewModel(
    private val historyRepository: PlayHistoryUseCases,
    private val songRepository: SongUseCases,
    private val playlists: PlaylistUseCases,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val selection = savedStateHandle.getStateFlow(SELECTION_KEY, ListeningSelection(ListeningPeriod.Week))
    private val today = MutableStateFlow(LocalDate.now())
    private val reload = MutableStateFlow(0)
    private val rankingOrder = selection.map { it.byCount }.distinctUntilChanged()

    val uiState =
        // 仅首次进入显示加载状态。新周期就绪后同时发布日期、统计和榜单，避免旧数据配上新日期。
        combine(selection, today) { selected, date -> selected.toDates(date) }
            .distinctUntilChanged()
            .combine(reload) { dates, _ -> dates }
            .flatMapLatest { dates ->
                val comparisons = dates.comparisonRanges()
                historyRepository
                    .observeListeningStats(
                        dates.range,
                        dates.period == ListeningPeriod.All,
                        comparisons?.first,
                        comparisons?.second,
                        sortByCount = rankingOrder,
                    ).map { stats ->
                        val songsById =
                            songRepository
                                .getSongsByMediaStoreIds(
                                    stats.topSongs.map { it.songId },
                                ).associateBy { it.mediaStoreId }
                        val topSongs =
                            stats.topSongs.map { top ->
                                TopSongDisplayItem(top.songId, songsById[top.songId], top.totalDuration, top.playCount)
                            }
                        ListeningStatsUiState(dates, ListeningStatsContent.Ready(stats, topSongs))
                    }.catch { error ->
                        if (error is CancellationException) throw error
                        Timber.e(error, "读取听歌统计失败")
                        emit(ListeningStatsUiState(dates, ListeningStatsContent.Error))
                    }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListeningStatsUiState(selection.value.toDates(today.value)))

    fun selectPeriod(period: ListeningPeriod) {
        savedStateHandle[SELECTION_KEY] = selection.value.copy(period = period)
    }

    fun sortByCount(byCount: Boolean) {
        savedStateHandle[SELECTION_KEY] = selection.value.copy(byCount = byCount)
    }

    private val messages = Channel<Int>(Channel.BUFFERED)
    val saveMessages = messages.receiveAsFlow()

    fun saveRanking(
        name: String,
        mediaIds: List<Long>,
    ) {
        if (name.isBlank() || mediaIds.isEmpty()) return
        viewModelScope.launch {
            try {
                val id = playlists.createPlaylistWithSongs(name, mediaIds)
                messages.send(if (id == null) R.string.stats_save_unavailable else R.string.save_as_playlist_succcess)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Timber.e(error, "保存听歌排行失败")
                messages.send(R.string.save_failed)
            }
        }
    }

    fun movePeriod(step: Long) {
        val dates = selection.value.toDates(today.value)
        if (dates.period == ListeningPeriod.All || (step > 0 && dates.isCurrent)) return
        val start = dates.period.move(dates.start, step)
        val anchorDay = start.takeUnless { it == dates.period.startOf(dates.today) }?.toEpochDay()
        savedStateHandle[SELECTION_KEY] = selection.value.copy(anchorDay = anchorDay)
    }

    fun refreshDate() {
        today.value = LocalDate.now()
    }

    fun retry() {
        reload.update { it + 1 }
    }

    private fun ListeningSelection.toDates(today: LocalDate): ListeningPeriodDates =
        ListeningPeriodDates(period, minOf(anchorDay?.let(LocalDate::ofEpochDay) ?: today, today), today)

    private companion object {
        const val SELECTION_KEY = "listening_stats_selection"
    }
}
