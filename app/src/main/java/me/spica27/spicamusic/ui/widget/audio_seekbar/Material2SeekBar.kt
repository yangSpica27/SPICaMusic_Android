package me.spica27.spicamusic.ui.widget.audio_seekbar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

private val ThumbDiameter = 20.dp
private val WaveLength = 20.dp
private val WaveHeight = 12.dp
private val TrackThickness = 4.dp
private const val WaveCycleNanos = 2_000_000_000L
private const val Tau = 2.0 * PI

/** Material 2 圆形滑块； */
@Composable
internal fun Material2SeekBar(
    progress: Float,
    onProgressChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onProgressChangeFinished: (() -> Unit)? = null,
    animateWave: Boolean = true,
) {
    val value = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val moving = animateWave && value > 0f
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        // 暂停时保留相位；继续播放时从同一帧接着移动。
        val startPhase = phase.floatValue
        val startTime = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { frame ->
                val elapsed = (frame - startTime) % WaveCycleNanos
                phase.floatValue = (startPhase + elapsed.toFloat() / WaveCycleNanos) % 1f
            }
        }
    }
    val activeColor = MaterialTheme.colorScheme.onSurface
    val inactiveColor = activeColor.copy(alpha = 0.24f)
    val path = remember { Path() }

    val sliderState = remember { SliderState(value = value) }
    sliderState.value = value
    Slider(
        state = sliderState,
        onValueChange = onProgressChange,
        onValueChangeFinished = onProgressChangeFinished,
        modifier = modifier,
        thumb = { Box(Modifier.size(ThumbDiameter).background(activeColor, CircleShape)) },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(WaveHeight + TrackThickness)) {
                val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                val start = if (direction < 0f) size.width else 0f
                val played = size.width * state.value
                val stroke = TrackThickness.toPx()
                if (played < size.width) {
                    drawLine(
                        color = inactiveColor,
                        start = Offset(start + direction * played, center.y),
                        end = Offset(start + direction * size.width, center.y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                if (played <= 0f) return@Canvas

                val wavelength = WaveLength.toPx()
                val amplitude = WaveHeight.toPx() / 2f
                val phaseOffset = phase.floatValue
                // 每个波长用 20 段采样，末点和滑块对齐。振幅沿已播放段线性增大。
                val steps = ceil(played / wavelength * 20f).toInt().coerceAtLeast(1)
                path.rewind()
                path.moveTo(start, center.y)
                for (step in 1..steps) {
                    val fraction = step.toFloat() / steps
                    val distance = played * fraction
                    val y = center.y + amplitude * fraction * sin(Tau * (distance / wavelength + phaseOffset)).toFloat()
                    path.lineTo(start + direction * distance, y)
                }
                drawPath(path, activeColor, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        },
    )
}

@Preview(name = "Material 2", widthDp = 360)
@Composable
private fun Material2SeekBarPreview() {
    MaterialTheme {
        Surface {
            Material2SeekBar(
                progress = 0.72f,
                onProgressChange = {},
                modifier = Modifier.fillMaxWidth(),
                animateWave = false,
            )
        }
    }
}
