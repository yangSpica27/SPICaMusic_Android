package me.spica27.spicamusic.ui.listeningstats

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.artwork.songArtwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.basic_widget.SongRow
import me.spica27.spicamusic.ui.basic_widget.SongRowContent
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.navigation.TextInputDialogRoute
import me.spica27.spicamusic.ui.theme.EaseOutStrong
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.AudioCover

internal enum class RankingKind(
    @param:StringRes val label: Int,
) {
    Songs(R.string.music_tab_songs),
    Artists(R.string.music_tab_artists),
    Albums(R.string.music_tab_albums),
}

private data class RankedItem(
    val id: Long,
    val duration: Long,
    val records: Long,
    val song: Song? = null,
    val artist: Artist? = null,
    val album: Album? = null,
    val tracks: Int = 0,
)

internal fun LazyListScope.listeningRankings(
    dates: ListeningPeriodDates,
    content: ListeningStatsContent.Ready,
    kind: RankingKind,
    onKind: (RankingKind) -> Unit,
    onSort: (Boolean) -> Unit,
    onSave: (String, List<Long>) -> Unit,
    playSong: (Song) -> Unit,
    reduced: Boolean,
) {
    val stats = content.stats
    val entries =
        when (kind) {
            RankingKind.Songs -> content.topSongs.map { RankedItem(it.songId, it.totalDuration, it.playCount, song = it.song) }
            RankingKind.Artists ->
                stats.topArtists.map {
                    RankedItem(it.item.artistId, it.totalDuration, it.playCount, artist = it.item, tracks = it.tracksHeard)
                }
            RankingKind.Albums ->
                stats.topAlbums.map {
                    RankedItem(it.item.id, it.totalDuration, it.playCount, album = it.item, tracks = it.tracksHeard)
                }
        }
    item("rank_filter", "rank_filter") {
        val filterModifier = Modifier.statsSection()
        StatsCard(if (reduced) filterModifier else filterModifier.animateContentSize(tween(190))) {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                RankingKind.entries.forEach { option ->
                    StatsFilter(stringResource(option.label), option == kind, Role.RadioButton, { onKind(option) }, Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                StatsFilter(
                    stringResource(R.string.stats_by_duration),
                    !stats.rankedByCount,
                    Role.RadioButton,
                    { onSort(false) },
                    Modifier.weight(1f),
                )
                StatsFilter(
                    stringResource(R.string.stats_by_records),
                    stats.rankedByCount,
                    Role.RadioButton,
                    { onSort(true) },
                    Modifier.weight(1f),
                )
            }
            if (kind == RankingKind.Artists) {
                Text(
                    stringResource(R.string.stats_artist_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entries.isNotEmpty()) {
                val top = entries.take(5)
                val fraction =
                    if (stats.rankedByCount) {
                        share(top.sumOf { it.records }, stats.totals.playEventCount)
                    } else {
                        share(top.sumOf { it.duration }, stats.totals.totalPlayedDuration)
                    }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.stats_top_share, top.size, fraction),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (kind == RankingKind.Songs) {
                        SaveRanking(dates, entries.mapNotNull { it.song?.mediaStoreId }, onSave)
                    }
                }
            }
        }
    }
    if (entries.isEmpty()) {
        item("no_rank", "message") { StatsMessage(R.string.stats_no_rank, Modifier.statsSection()) }
    }
    itemsIndexed(entries, key = { _, row -> "${kind.name}_${row.id}" }, contentType = { _, _ -> "rank" }) { index, row ->
        val movement =
            if (reduced) {
                Modifier
            } else {
                Modifier.animateItem(
                    fadeInSpec = tween(180),
                    placementSpec = tween(260, easing = EaseOutStrong),
                    fadeOutSpec = tween(110),
                )
            }
        RankingRow(index + 1, row, playSong, movement.statsSection(bottom = Spacing.ExtraSmall))
    }
}

@Composable
private fun SaveRanking(
    dates: ListeningPeriodDates,
    ids: List<Long>,
    onSave: (String, List<Long>) -> Unit,
) {
    val navigator = LocalBackStack.current
    val title = stringResource(R.string.save_as_playlist)
    val initialName = periodLabel(dates) + " · " + stringResource(R.string.listening_stats_top_songs)
    val label = stringResource(R.string.playlist_name_label)
    val confirm = stringResource(R.string.confirm)
    val cancel = stringResource(R.string.cancel)
    val description = stringResource(R.string.stats_save_available, ids.size)
    TextButton(
        enabled = ids.isNotEmpty(),
        onClick = {
            navigator.add(
                TextInputDialogRoute(
                    title = title,
                    initialValue = initialName,
                    label = label,
                    confirmLabel = confirm,
                    dismissLabel = cancel,
                    supportingText = description,
                    onConfirm = { name, dismiss ->
                        onSave(name, ids)
                        dismiss()
                    },
                ),
            )
        },
    ) { Text(title) }
}

@Composable
private fun RankingRow(
    rank: Int,
    row: RankedItem,
    playSong: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalBackStack.current
    val title =
        row.artist?.name ?: row.album?.title?.ifBlank { stringResource(R.string.unknown_album) }
            ?: row.song?.displayName ?: stringResource(R.string.unknown_song)
    val subtitle =
        when {
            row.artist != null -> stringResource(R.string.songs_count_format, row.tracks)
            row.album != null -> row.album.artist.ifBlank { stringResource(R.string.unknown_artist) }
            row.song != null -> row.song.artist.ifBlank { stringResource(R.string.unknown_artist) }
            else -> stringResource(R.string.listening_stats_unavailable_song)
        }
    val open: (() -> Unit)? =
        when {
            row.song != null -> {
                { playSong(row.song) }
            }
            row.artist != null -> {
                { navigator.add(ArtistDetailRoute(row.artist)) }
            }
            row.album != null -> {
                { navigator.add(AlbumDetailRoute(row.album)) }
            }
            else -> null
        }
    SongRow(
        modifier = modifier,
        content = SongRowContent(title = AnnotatedString(title), subtitle = AnnotatedString(subtitle)),
        enabled = open != null,
        onClick = open,
        onLongClick = row.song?.let { song -> { navigator.add(SongMenuRoute(song)) } },
        leadingContent = {
            Text(
                rank.toString(),
                modifier = Modifier.width(22.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AudioCover(
                artwork = row.song?.artwork() ?: songArtwork(row.artist?.coverMediaStoreId ?: row.album?.coverMediaStoreId ?: 0L),
                modifier = Modifier.size(42.dp).clip(Shapes.MediumCornerBasedShape),
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(formatListeningDuration(row.duration), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.stats_records, row.records),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
