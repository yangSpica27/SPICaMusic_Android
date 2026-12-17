package me.spica27.spicamusic.ui.widget

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.MutableCubic
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.Shapes

private const val MORPH_MILLIS = 1_600
private const val ROTATION_MILLIS = 6_200
private const val PLAY_TRANSITION_MILLIS = 180

// 沿用旧迷你播放条的三瓣、四瓣轮廓。曲线匹配只做一次，各行只保存自己的绘制缓冲。
private val coverMorph by lazy {
    val rounding = CornerRounding(radius = 0.2f, smoothing = 0.3f)
    Morph(
        RoundedPolygon.star(3, rounding = rounding),
        RoundedPolygon.star(4, rounding = rounding),
    )
}

/** 只转动裁剪轮廓，封面画面始终保持正向。 */
@Composable
internal fun Modifier.playingCover(
    isPlaying: Boolean,
    animate: Boolean,
): Modifier {
    val playing = remember { MutableTransitionState(false) }
    playing.targetState = isPlaying
    if (!isPlaying && (!animate || playing.isIdle)) return clip(Shapes.MediumCornerBasedShape)

    val transition = if (animate) rememberTransition(playing, label = "coverPlayback") else null
    val reveal =
        transition?.animateFloat(
            transitionSpec = { tween(PLAY_TRANSITION_MILLIS, easing = EaseOutEmphasized) },
            label = "coverReveal",
        ) { if (it) 1f else 0f }
    val loop = if (animate) rememberInfiniteTransition(label = "coverLoop") else null
    val morphProgress =
        loop?.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(MORPH_MILLIS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "coverPetals",
        )
    val rotation =
        loop?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(ROTATION_MILLIS, easing = LinearEasing)),
            label = "coverRotation",
        )

    // 隔离正在播放的封面，用抗锯齿的反向蒙版裁边，不影响所在行的高亮底色。
    return graphicsLayer {
        shape = Shapes.MediumCornerBasedShape
        clip = true
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithCache {
        val morph = coverMorph
        val bounds = morph.calculateMaxBounds()
        val playingScale = size.minDimension / (bounds[2] - bounds[0])
        // 星形内半径为 0.5，展开到可覆盖矩形对角线时即可完全显示原封面。
        val idleScale = size.maxDimension * 1.5f
        val frame = Rect(Offset.Zero, size)
        val path = Path().apply { fillType = PathFillType.EvenOdd }
        val cubic = MutableCubic()
        val matrix = Matrix()
        onDrawWithContent {
            // 仅在绘制阶段读取动画。暂停时从当前轮廓向外展开，避免先跳回三瓣。
            val scale = lerp(idleScale, playingScale, reveal?.value ?: 1f)
            path.rewind()
            var first = true
            morph.forEachCubic(morphProgress?.value ?: 1f, cubic) { curve ->
                if (first) {
                    path.moveTo(curve.anchor0X, curve.anchor0Y)
                    first = false
                }
                path.cubicTo(
                    curve.control0X,
                    curve.control0Y,
                    curve.control1X,
                    curve.control1Y,
                    curve.anchor1X,
                    curve.anchor1Y,
                )
            }
            path.close()
            matrix.reset()
            matrix.translate(center.x, center.y)
            matrix.rotateZ(rotation?.value ?: 0f)
            matrix.scale(scale, scale)
            path.transform(matrix)
            path.addRect(frame)
            drawContent()
            drawPath(path, Color.Black, blendMode = BlendMode.Clear)
        }
    }
}
