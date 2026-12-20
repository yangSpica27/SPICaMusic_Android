package me.spica27.spicamusic.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.material3.material3
import dev.chrisbanes.haze.hazeSource

@Immutable
data class LiquidGlassConfig(
    val enabled: Boolean = false,
)

val LocalLiquidGlassConfig = staticCompositionLocalOf { LiquidGlassConfig() }

// 对话框与页面共享模糊状态；未提供时使用不透明背景。
val LocalDialogHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun Modifier.liquidGlassSource(hazeState: HazeState): Modifier =
    if (LocalLiquidGlassConfig.current.enabled) {
        hazeSource(hazeState)
    } else {
        this
    }

enum class LiquidGlassVariant {
    TopBar,
    PlayButton,
    Dialog,
    PopupMenu,
}

@Composable
internal fun glassRimHighlightIntensity(): Float = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.12f else 0.24f

// Surface 在直角的两条边之间平滑过渡折射方向，避免背景在角平分线上出现接缝。
internal val DockedBarGlassOptics =
    GlassOptics.clear.copy(
        refractionProfile = RefractionProfile.Surface,
        refractionHeightFraction = 0.16f,
        refractionDisplacement = 10.dp,
        refractionDetailIntensity = 0f,
        blurRadius = OpticalSizeValue.Fixed(18.dp),
    )

@Composable
@OptIn(ExperimentalHazeApi::class)
fun Modifier.liquidGlass(
    hazeState: HazeState,
    variant: LiquidGlassVariant,
    shape: Shape,
    fallbackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): Modifier {
    val config = LocalLiquidGlassConfig.current
    if (!config.enabled) {
        return clip(shape).backgroundFallback(fallbackColor)
    }

    val playButton = variant == LiquidGlassVariant.PlayButton
    if ((playButton || variant == LiquidGlassVariant.Dialog) && shape is RoundedCornerShape) {
        val rimIntensity = glassRimHighlightIntensity()
        val baseStyle =
            GlassStyle.clear.material3(
                containerColor = if (playButton) fallbackColor.copy(alpha = 0.74f) else fallbackColor,
                tint =
                    if (playButton) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    } else {
                        fallbackColor.copy(alpha = if (fallbackColor.luminance() < 0.5f) 0.36f else 0.28f)
                    },
            )
        val glassStyle =
            remember(baseStyle, shape, rimIntensity, playButton) {
                baseStyle.then {
                    shape(shape)
                    lightPosition(Alignment.TopStart)
                    if (playButton) {
                        chromaMultiplier(1.25f)
                        chromaticAberrationStrength(0.20f)
                        specularIntensity(0.75f)
                        ambientResponse(0.24f)
                        rimHighlight(intensity = rimIntensity + 0.36f, width = 1.dp, sides = 0.4f)
                        // 折射收在外沿，关闭锐化细节层，避免在药丸内形成第二道轮廓。
                        optics {
                            copy(
                                refractionProfile = RefractionProfile.Edge(4.dp),
                                refractionDisplacement = 4.dp,
                                refractionDetailIntensity = 0f,
                                blurRadius = OpticalSizeValue.Fixed(6.dp),
                            )
                        }
                    } else {
                        rimHighlight(intensity = rimIntensity, width = 1.dp, sides = 0f)
                        optics { copy(blurRadius = OpticalSizeValue.Fixed(24.dp)) }
                    }
                }
            }
        // 在裁剪前画一层主题色柔光，滤色混合让浅色背景上的光晕自然减弱。
        val surface =
            if (playButton) {
                dropShadow(shape, Shadow(8.dp, MaterialTheme.colorScheme.primary, alpha = 0.20f, blendMode = BlendMode.Screen))
            } else {
                this
            }
        return surface.clip(shape).hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = glassStyle,
            performanceMode = if (playButton) HazePerformanceMode.Balanced else HazePerformanceMode.Fixed(.45f),
            expandLayerBounds = true,
        )
    }

    val style = liquidBlurStyle(variant, fallbackColor)
    return clip(shape).hazeBlur(
        input = HazeInput.Sources(hazeState),
        style = style,
        performanceMode =
            when (variant) {
                LiquidGlassVariant.TopBar,
                LiquidGlassVariant.Dialog,
                LiquidGlassVariant.PopupMenu,
                -> HazePerformanceMode.Balanced
                LiquidGlassVariant.PlayButton,
                -> HazePerformanceMode.Performance
            },
        // 容器已裁剪，无需扩展模糊图层。
        expandLayerBounds = false,
    )
}

@Composable
private fun liquidBlurStyle(
    variant: LiquidGlassVariant,
    fallbackColor: Color,
): HazeBlurStyle {
    val panelColor =
        when (variant) {
            LiquidGlassVariant.TopBar -> MaterialTheme.colorScheme.surfaceContainer
            LiquidGlassVariant.PlayButton -> MaterialTheme.colorScheme.primary
            LiquidGlassVariant.Dialog -> MaterialTheme.colorScheme.surface
            LiquidGlassVariant.PopupMenu ->
                if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF262626) else Color(0xFFEEEEEE)
        }
    val blurRadius =
        when (variant) {
            LiquidGlassVariant.TopBar -> 18.dp
            LiquidGlassVariant.PlayButton -> 24.dp
            LiquidGlassVariant.Dialog -> 32.dp
            LiquidGlassVariant.PopupMenu -> 24.dp
        }
    val tintAlpha =
        when (variant) {
            LiquidGlassVariant.TopBar -> 0.32f
            LiquidGlassVariant.PlayButton -> 0.22f
            LiquidGlassVariant.Dialog -> 0.55f
            LiquidGlassVariant.PopupMenu -> 0.80f
        }
    val fallbackAlpha =
        when (variant) {
            LiquidGlassVariant.PlayButton -> 0.96f
            LiquidGlassVariant.Dialog,
            LiquidGlassVariant.PopupMenu,
            -> 1.0f
            else -> 0.78f
        }
    val saturation =
        when (variant) {
            LiquidGlassVariant.Dialog -> 1.15f
            LiquidGlassVariant.PopupMenu -> 1f
            else -> 1.08f
        }

    return remember(variant, panelColor, fallbackColor, saturation) {
        val inverseSaturation = 1f - saturation
        val luminanceRed = 0.213f * inverseSaturation
        val luminanceGreen = 0.715f * inverseSaturation
        val luminanceBlue = 0.072f * inverseSaturation
        val colorEnhancement =
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        luminanceRed + saturation,
                        luminanceGreen,
                        luminanceBlue,
                        0f,
                        0.015f,
                        luminanceRed,
                        luminanceGreen + saturation,
                        luminanceBlue,
                        0f,
                        0.015f,
                        luminanceRed,
                        luminanceGreen,
                        luminanceBlue + saturation,
                        0f,
                        0.015f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    ),
                ),
            )
        HazeBlurStyle {
            blurRadius(blurRadius)
            noiseFactor(0f)
            backgroundColor(panelColor.copy(alpha = 0.16f))
            colorEffects(
                listOf(
                    HazeColorEffect.colorFilter(colorEnhancement),
                    HazeColorEffect.tint(panelColor.copy(alpha = tintAlpha)),
                ),
            )
            fallbackColorEffect(HazeColorEffect.tint(fallbackColor.copy(alpha = fallbackAlpha)))
            alpha(1f)
        }
    }
}

private fun Modifier.backgroundFallback(color: Color): Modifier = background(color)
