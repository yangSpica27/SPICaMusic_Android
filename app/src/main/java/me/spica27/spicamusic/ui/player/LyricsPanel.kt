@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.common.collect.ImmutableList
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.LyricsUI

/** 歌词阅读区。仅同步歌词需要逐帧取时，其他状态不启动播放时钟。 */
@Composable
internal fun LyricsPanel(
    state: LyricsViewModel.UiState,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    onChooseLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayed = state.displayed
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            state.isLoading -> CircularProgressIndicator(Modifier.size(32.dp))
            state.lyricsSuppressed || state.errorMessage != null || displayed == null || displayed.items.isEmpty() -> {
                val message =
                    when {
                        state.lyricsSuppressed -> stringResource(R.string.lyrics_no_match_selected)
                        state.errorMessage != null -> state.errorMessage
                        state.currentTitle == null -> stringResource(R.string.waiting_to_play)
                        else -> stringResource(R.string.no_lyrics)
                    }
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.ExtraLarge),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    FilledTonalButton(onClick = onChooseLyrics) {
                        Text(stringResource(R.string.choose_lyrics))
                    }
                }
            }
            else -> {
                val items = remember(displayed.items) { ImmutableList.copyOf(displayed.items) }
                val currentTime = remember(displayed) { mutableLongStateOf(positionProvider()) }
                val lifecycleOwner = LocalLifecycleOwner.current
                val position = rememberUpdatedState(positionProvider)
                val offset = rememberUpdatedState(state.lyricsOffsetMs)
                if (displayed.isSynced) {
                    LaunchedEffect(lifecycleOwner, currentTime) {
                        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            while (true) {
                                withFrameNanos { }
                                currentTime.longValue = position.value()
                            }
                        }
                    }
                }
                LyricsUI(
                    modifier = if (displayed.isSynced) Modifier.fillMaxSize().fadeLyricsEdges() else Modifier.fillMaxSize(),
                    lyric = items,
                    currentTimeProvider = { currentTime.longValue + offset.value },
                    isSynced = displayed.isSynced,
                    onSeekToTime = { onSeek((it - offset.value).coerceAtLeast(0L)) },
                )
            }
        }
    }
}

/** 只淡化阅读区边缘，歌词滚动到顶栏或进度条附近时自然隐去。 */
private fun Modifier.fadeLyricsEdges(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edge = (48.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(0.16f)
            val mask =
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    edge to Color.Black,
                    1f - edge to Color.Black,
                    1f to Color.Transparent,
                )
            onDrawWithContent {
                drawContent()
                drawRect(brush = mask, blendMode = BlendMode.DstIn)
            }
        }
