package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.common.entity.BottomBarLayout
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.AudioCover

private val ProgressHeight = 2.dp

@Composable
internal fun MiniPlayerBar(
    title: String,
    artist: String,
    artwork: MusicArtwork?,
    isPlaying: Boolean,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    coverTransition: PlayerCoverTransition? = null,
    progress: () -> Float = { 0f },
    hazeState: HazeState? = null,
    glassEnabled: Boolean = LocalLiquidGlassConfig.current.enabled,
    layout: BottomBarLayout = BottomBarLayout.Traditional,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = BottomBarAppearance.forLayout(layout)
    val container = appearance.miniPlayerContainerColor(colors)
    val foreground = appearance.miniPlayerContentColor(colors)
    val floating = appearance.isFloating
    val secondary = if (floating) colors.onSurfaceVariant else foreground.copy(alpha = 0.72f)
    val progressColor = if (floating) appearance.accentColor(colors) else foreground.copy(alpha = 0.7f)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .playerBarSurface(hazeState, container, glassEnabled, appearance.miniPlayerShape, floating)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_player), onClick = onExpand)
                .miniPlayerProgress(progress, floating, foreground.copy(alpha = 0.12f), progressColor)
                .then(
                    if (floating) {
                        Modifier
                    } else {
                        // 传统布局的进度线独占一行，悬浮布局则绘制在卡片的底部留白内。
                        Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = ProgressHeight)
                    },
                ).heightIn(min = appearance.miniPlayerMinHeight)
                .padding(appearance.miniPlayerPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (floating) 10.dp else 12.dp),
    ) {
        AudioCover(
            artwork = artwork,
            modifier =
                Modifier.size(44.dp).clip(appearance.coverShape).then(
                    coverTransition?.let { it.cover(it.mini) } ?: Modifier,
                ),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = foreground, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = secondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(if (floating) 0.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenQueue, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.PlaylistPlay, stringResource(R.string.queue), tint = if (floating) secondary else foreground)
            }
            IconButton(onClick = onPlayPause, modifier = Modifier.size(48.dp), shape = appearance.playButtonShape) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(if (isPlaying) R.string.pause else R.string.play),
                    modifier =
                        Modifier
                            .background(colors.primary, appearance.playButtonShape)
                            .padding(appearance.playIconPadding)
                            .size(24.dp),
                    tint = colors.onPrimary,
                )
            }
        }
    }
}

private fun Modifier.miniPlayerProgress(
    progress: () -> Float,
    floating: Boolean,
    trackColor: Color,
    progressColor: Color,
): Modifier =
    drawBehind {
        val inset = if (floating) FloatingBarDefaults.CornerRadius.toPx() else 0f
        val bottom = if (floating) Spacing.ExtraSmall.toPx() else 0f
        val height = ProgressHeight.toPx()
        val width = (size.width - 2f * inset).coerceAtLeast(0f)
        val top = size.height - bottom - height
        val radius = if (floating) CornerRadius(height / 2f) else CornerRadius.Zero
        drawRoundRect(trackColor, Offset(inset, top), Size(width, height), radius)
        val fraction = progress()
        if (!fraction.isFinite() || fraction <= 0f) return@drawBehind
        val played = width * fraction.coerceAtMost(1f)
        val left = if (layoutDirection == LayoutDirection.Ltr) inset else inset + width - played
        drawRoundRect(progressColor, Offset(left, top), Size(played, height), radius)
    }

@Preview(widthDp = 360)
@Composable
private fun MiniPlayerBarPreview() {
    MaterialTheme {
        MiniPlayerBar("Unsayable", "Brambles", null, true, {}, {}, {}, progress = { 0.35f })
    }
}
