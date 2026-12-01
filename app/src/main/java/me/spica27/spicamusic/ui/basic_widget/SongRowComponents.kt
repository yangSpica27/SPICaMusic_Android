package me.spica27.spicamusic.ui.basic_widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.AudioCover

/** 专辑曲目序号；调用方传入已经格式化的序号。 */
@Composable
fun SongRowTrackNumber(
    number: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Box(modifier = modifier.width(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = number,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 榜单前置组合：24dp 名次列和 40dp 封面。 */
@Composable
fun SongRowRankArtwork(
    rank: Int,
    artwork: MusicArtwork?,
    modifier: Modifier = Modifier,
    rankColor: Color = LocalContentColor.current,
) {
    val environment = LocalSongRowEnvironment.current
    val style = environment?.style ?: SongRowDefaults.style()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SongRowTrackNumber(number = rank.toString(), color = rankColor)
        AudioCover(
            artwork = artwork,
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(style.artworkShape)
                    .graphicsLayer { alpha = if (environment?.enabled == false) 0.5f else 1f },
        )
    }
}

@Composable
fun SongRowMoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SongRowActionButton(
        icon = Icons.Default.MoreVert,
        contentDescription = stringResource(R.string.more),
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
fun SongRowRestoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SongRowActionButton(
        icon = Icons.Default.Restore,
        contentDescription = stringResource(R.string.title_remove_from_ignore_list),
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

/** 仅呈现把手；拖动手势及其启用条件由调用方通过 modifier 接入。 */
@Composable
fun SongRowDragHandle(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = stringResource(R.string.drag_to_reorder),
            tint = songRowActionColor(enabled),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun SongRowActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val environment = LocalSongRowEnvironment.current
    val tint = songRowActionColor(enabled)
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        enabled = enabled && environment?.enabled != false,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun songRowActionColor(enabled: Boolean): Color {
    val environment = LocalSongRowEnvironment.current
    return if (enabled && environment?.enabled != false) {
        LocalContentColor.current
    } else {
        environment?.colors?.disabledContentColor
            ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
}
