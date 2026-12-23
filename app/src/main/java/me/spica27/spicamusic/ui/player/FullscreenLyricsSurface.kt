@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.LyricsToolsMenu
import me.spica27.spicamusic.ui.widget.audio_seekbar.Material2SeekBar

/** 封面和歌曲信息由共享布局移入两个按钮之间。 */
@Composable
internal fun LyricsHeader(
    state: LyricsViewModel.UiState,
    hazeState: HazeState,
    onBack: () -> Unit,
    onOffsetChange: (Long) -> Unit,
    onChooseLyrics: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back_to_player),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp),
            )
        }
        LyricsToolsMenu(
            hazeState = hazeState,
            offsetEnabled = state.displayed?.isSynced == true && !state.lyricsSuppressed,
            offsetMs = state.lyricsOffsetMs,
            onOffsetChange = onOffsetChange,
            onChooseLyrics = onChooseLyrics,
        )
    }
}

/** 歌词模式的紧凑样式，与播放模式共用拖动预览和提交逻辑。 */
@Composable
internal fun LyricsProgressBar(
    position: Float,
    duration: Long,
    isSeeking: Boolean,
    animateWave: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (duration <= 0L) return
    val fraction = (position / duration).coerceIn(0f, 1f)
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        Text(
            text = formatTime((fraction * duration).toLong()),
            style = timeStyle,
            color = if (isSeeking) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
        )
        Material2SeekBar(
            progress = fraction,
            onProgressChange = onValueChange,
            onProgressChangeFinished = onValueChangeFinished,
            animateWave = animateWave && !LocalReducedMotion.current,
            modifier = Modifier.weight(1f).height(48.dp),
        )
        Text(
            text = formatTime(duration),
            style = timeStyle,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
