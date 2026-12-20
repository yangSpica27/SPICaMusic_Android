package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import me.spica27.spicamusic.ui.theme.Shapes

internal class CoverAnchor(
    val layer: GraphicsLayer,
) {
    var slot: LayoutCoordinates? = null
    var bounds by mutableStateOf<Rect?>(null)

    fun position(coordinates: LayoutCoordinates) {
        val parent = slot?.takeIf { it.isAttached } ?: return
        // 两个槽随 sheet 同步移动，局部坐标不包含 sheet 位移，也不受裁剪影响。
        bounds = Rect(parent.localPositionOf(coordinates, Offset.Zero), coordinates.size.toSize())
    }
}

internal class PlayerCoverTransition(
    val sheet: PlayerSheetState,
    miniLayer: GraphicsLayer,
    playerLayer: GraphicsLayer,
) {
    val mini = CoverAnchor(miniLayer)
    val player = CoverAnchor(playerLayer)
    var available by mutableStateOf(false)

    val frame by derivedStateOf { coverFrame(available, sheet.progress, mini.bounds, player.bounds) }
    val active by derivedStateOf { frame != null }

    fun cover(anchor: CoverAnchor): Modifier =
        Modifier.onGloballyPositioned(anchor::position).drawWithContent {
            // 迷你条淡出后可能不再绘制，保留其最近一次图层供反向拖动使用。
            anchor.layer.record { this@drawWithContent.drawContent() }
            if (!active) drawLayer(anchor.layer)
        }
}

// 端点由原组件绘制，队列、歌词和测量未完成时也保留原组件。
internal fun coverFrame(
    available: Boolean,
    fraction: Float,
    start: Rect?,
    end: Rect?,
): Rect? {
    if (!available || fraction <= 0f || fraction >= 1f || start == null || end == null || start.isEmpty || end.isEmpty) return null
    return lerp(start, end, fraction)
}

@Composable
internal fun PlayerCoverTransitionOverlay(
    transition: PlayerCoverTransition,
    miniShape: RoundedCornerShape,
) {
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val rect = transition.frame ?: return@Canvas
        val start = transition.mini.bounds ?: return@Canvas
        val end = transition.player.bounds ?: return@Canvas
        val fraction = transition.sheet.progress
        val radius =
            lerp(
                miniShape.topStart.toPx(start.size, this),
                Shapes.LargeCornerBasedShape.topStart.toPx(end.size, this),
                fraction,
            )
        path.rewind()
        path.addRoundRect(RoundRect(rect, CornerRadius(radius)))
        clipPath(path) {
            translate(rect.left, rect.top) {
                scale(rect.width / start.width, rect.height / start.height, Offset.Zero) {
                    drawLayer(transition.mini.layer)
                }
                scale(rect.width / end.width, rect.height / end.height, Offset.Zero) {
                    drawLayer(transition.player.layer)
                }
            }
        }
    }
}
