@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.widget

import androidx.annotation.RawRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.SimpleColorFilter
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieAnimationState
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import me.spica27.spicamusic.ui.theme.LocalReducedMotion

/** 播放一次本地动效。更新 [replayKey] 可从片段起点重播。 */
@Composable
internal fun rememberLottieFeedback(
    @RawRes resource: Int,
    play: Boolean = true,
    clip: LottieClipSpec? = null,
    replayKey: Int = 0,
): LottieAnimationState? {
    if (!play || LocalReducedMotion.current) return null

    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(resource))
    val animation = rememberLottieAnimatable()
    LaunchedEffect(composition, clip, replayKey) {
        composition?.let { animation.animate(it, iterations = 1, clipSpec = clip) }
    }
    return animation
}

@Composable
internal fun LottieFeedbackIcon(
    animation: LottieAnimationState?,
    fallbackIcon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    LottieFeedbackIcon(
        composition = animation?.composition,
        progress = { animation?.progress ?: 0f },
        fallbackIcon = fallbackIcon,
        tint = tint,
        modifier = modifier,
    )
}

@Composable
internal fun LottieFeedbackIcon(
    composition: LottieComposition?,
    progress: () -> Float,
    fallbackIcon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    if (composition == null) {
        Icon(imageVector = fallbackIcon, contentDescription = null, modifier = modifier, tint = tint)
        return
    }

    val colorFilter = remember(tint) { SimpleColorFilter(tint.toArgb()) }
    val properties =
        rememberLottieDynamicProperties(
            rememberLottieDynamicProperty(LottieProperty.COLOR_FILTER, colorFilter, "**"),
        )
    LottieAnimation(
        composition = composition,
        progress = progress,
        modifier = modifier,
        dynamicProperties = properties,
    )
}
