package me.spica27.spicamusic.ui.home.player_bar

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass
import me.spica27.spicamusic.ui.theme.Spacing

internal object FloatingBarDefaults {
    val HorizontalMargin = Spacing.Medium
    val BottomMargin = Spacing.Medium
    val Gap = Spacing.Small
    val CornerRadius = 36.dp
    val Shape = RoundedCornerShape(CornerRadius)
}

internal object NavigationBarLensSource

private val PlayerBarBackdrop = HazeSourceSelection.Behind.where { it.key != NavigationBarLensSource }

/** 底栏共享玻璃参数，形状及图层范围由布局决定，前景控件保持清晰。 */
@OptIn(ExperimentalHazeApi::class)
@Composable
internal fun Modifier.playerBarSurface(
    hazeState: HazeState?,
    containerColor: Color,
    glassEnabled: Boolean,
    shape: RoundedCornerShape,
    expandLayerBounds: Boolean,
): Modifier {
    val clipped = clip(shape)
    if (!glassEnabled || hazeState == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return clipped.background(containerColor)
    }

    val style =
        remember(containerColor, shape) {
            GlassStyle.clear.then {
                shape(shape)
                lightPosition(Alignment.TopStart)
                optics { copy(blurRadius = OpticalSizeValue.Fixed(18.dp)) }
                backgroundColor(containerColor.copy(alpha = 0.16f))
                tint(containerColor.copy(alpha = 0.28f))
            }
        }
    return clipped.hazeGlass(
        input = HazeInput.Sources(hazeState, selection = PlayerBarBackdrop),
        style = style,
        performanceMode = HazePerformanceMode.Balanced,
        expandLayerBounds = expandLayerBounds,
    )
}
