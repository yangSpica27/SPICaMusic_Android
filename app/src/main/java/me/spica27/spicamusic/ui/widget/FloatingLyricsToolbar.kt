@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.widget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.glass.LiquidGlassVariant
import me.spica27.spicamusic.ui.glass.liquidGlass
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import java.util.Locale

/** 工具收在歌曲信息右侧。切换来源始终可用，时间校准仅在同步歌词中显示。 */
@Composable
internal fun LyricsToolsMenu(
    hazeState: HazeState,
    offsetEnabled: Boolean,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onChooseLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(modifier) {
        IconButton(onClick = { expanded = true }) {
            Box(
                modifier =
                    Modifier.size(40.dp).liquidGlass(
                        hazeState = hazeState,
                        variant = LiquidGlassVariant.TopBar,
                        shape = CircleShape,
                        fallbackColor = colors.onSurface.copy(alpha = 0.08f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.lyrics_tool),
                    tint = if (offsetEnabled && offsetMs != 0L) colors.primary else colors.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = Shapes.ExtraLarge1CornerBasedShape,
            containerColor = colors.surfaceContainer,
            modifier = Modifier.width(256.dp),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.choose_lyrics)) },
                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = colors.primary) },
                onClick = {
                    expanded = false
                    onChooseLyrics()
                },
            )
            if (offsetEnabled) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.Large), color = colors.outlineVariant)
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.Large, vertical = Spacing.Medium),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Small),
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_offset),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    OffsetAdjustBar(offsetMs, onOffsetChange)
                }
            }
        }
    }
}

/** 偏移量加到播放时间上，因此正值会让歌词提前。点按中间的数值归零。 */
@Composable
private fun OffsetAdjustBar(
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LyricsPill(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        containerColor = colors.surfaceContainerHighest,
        horizontalPadding = 0.dp,
        verticalPadding = 0.dp,
    ) {
        IconButton(onClick = { onOffsetChange(offsetMs - 500L) }) {
            Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.delay_half_second))
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.lyrics_offset_reset)) { onOffsetChange(0L) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (offsetMs == 0L) "0.0s" else String.format(Locale.ROOT, "%+.1fs", offsetMs / 1000f),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = if (offsetMs == 0L) colors.onSurface else colors.primary,
            )
        }
        IconButton(onClick = { onOffsetChange(offsetMs + 500L) }) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.advance_half_second))
        }
    }
}
