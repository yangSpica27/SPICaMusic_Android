package me.spica27.spicamusic.ui.widget

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.artwork.songArtwork
import me.spica27.spicamusic.ui.theme.EaseOutStrong
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import kotlin.math.cos
import kotlin.math.sin

private const val COMBINATION_COVER_COUNT = 5
private const val COMBINATION_ROTATION_DEGREES = -30f
private const val COMBINATION_SCALE = 2.15f
private const val COMBINATION_FOCUS_OFFSET_X = -0.485f
private const val COMBINATION_FOCUS_OFFSET_Y = -0.21f

enum class PlaylistCoverEntrance { None, Fade, Staggered }

private const val FADE_MILLIS = 120
private const val PRIMARY_WAIT_MILLIS = 100L
private const val TILE_FADE_MILLIS = 150
private const val TILE_ZOOM_MILLIS = 240
private const val TILE_STAGGER_MILLIS = 60L

/** 列表整张封面共用一次淡入，详情每格分别等自己的图片或回退图就绪。 */
private class CoverTrack(
    firstReady: CompletableDeferred<Unit>,
) {
    val ready = CompletableDeferred<Unit>()
    val onReady: () -> Unit = {
        ready.complete(Unit)
        firstReady.complete(Unit)
    }
    val elapsed = Animatable(0f)

    suspend fun animate(duration: Int) {
        ready.await()
        elapsed.animateTo(duration.toFloat(), tween(duration, easing = LinearEasing))
    }
}

private class CoverAnimation(
    val staggered: Boolean,
) {
    private val firstReady = CompletableDeferred<Unit>()
    private val tracks = List(if (staggered) COMBINATION_COVER_COUNT else 1) { CoverTrack(firstReady) }

    fun track(index: Int = 0): CoverTrack = tracks[if (staggered) index else 0]

    suspend fun play() {
        if (!staggered) return track().animate(FADE_MILLIS)
        firstReady.await()
        withTimeoutOrNull(PRIMARY_WAIT_MILLIS) { tracks.first().ready.await() }
        // 每格有自己的最早入场时间。慢图不阻塞后续格子，也不会因共享计时已结束而突然出现。
        coroutineScope {
            tracks.forEachIndexed { index, tile ->
                launch {
                    delay(index * TILE_STAGGER_MILLIS)
                    tile.animate(TILE_ZOOM_MILLIS)
                }
            }
        }
    }
}

@Composable
private fun rememberCoverAnimation(
    entrance: PlaylistCoverEntrance,
    isCollage: Boolean,
): CoverAnimation? {
    val enabled = entrance != PlaylistCoverEntrance.None && !LocalReducedMotion.current
    // 滚动打断后直接落位，停止滚动时不重播。单图切换成拼图时单独入场。
    var active by remember(isCollage) {
        mutableStateOf(
            if (enabled) CoverAnimation(isCollage && entrance == PlaylistCoverEntrance.Staggered) else null,
        )
    }
    val animation = active ?: return null
    val owner = if (animation.staggered) LocalLifecycleOwner.current else null
    LaunchedEffect(animation, enabled, owner) {
        if (enabled) {
            // NavDisplay 在页面滑入期间将场景限制在 STARTED。图片可先加载，转场结束再播放一次。
            owner?.withResumed { }
            animation.play()
        }
        active = null
    }
    return animation.takeIf { enabled }
}

/**
 * 歌单组合封面。
 *
 * 五张或更多封面使用 2+3+空位的倾斜布局；少于五张时回退到第一张封面。
 * 图片由 LandscapistImage 独立加载，不预先合成 Bitmap。
 *
 * 使用方式（歌单列表 item 示例）：
 * ```kotlin
 * val coverIds by viewModel.getPlaylistCoverMediaStoreIds(playlist.playlistId!!).collectAsStateWithLifecycle()
 * PlaylistCoverView(coverMediaStoreIds = coverIds, modifier = Modifier.size(56.dp))
 * ```
 * @param coverMediaStoreIds 最多 5 首代表曲（各来自不同专辑），长度决定渲染策略（0/1-4/5）
 */
@Composable
fun PlaylistCoverView(
    coverMediaStoreIds: List<Long>,
    modifier: Modifier = Modifier,
    entrance: PlaylistCoverEntrance = PlaylistCoverEntrance.Fade,
) {
    val isCollage = coverMediaStoreIds.size >= COMBINATION_COVER_COUNT
    val animation = rememberCoverAnimation(entrance, isCollage)
    val contentModifier =
        if (animation != null && !animation.staggered) {
            Modifier.fillMaxSize().graphicsLayer {
                alpha = LinearOutSlowInEasing.transform((animation.track().elapsed.value / FADE_MILLIS).coerceIn(0f, 1f))
            }
        } else {
            Modifier.fillMaxSize()
        }
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        if (isCollage) {
            FinalPerfectCollage(
                covers = remember(coverMediaStoreIds) { coverMediaStoreIds.take(COMBINATION_COVER_COUNT).map(::songArtwork) },
                animation = animation,
                modifier = contentModifier,
            )
        } else {
            AudioCover(
                artwork = coverMediaStoreIds.firstOrNull()?.let(::songArtwork),
                modifier = contentModifier,
                onReady = animation?.track()?.onReady,
            )
        }
    }
}

/**
 * 类 MeiloX 网格UI
 */
@Composable
private fun FinalPerfectCollage(
    covers: List<MusicArtwork?>,
    animation: CoverAnimation?,
    modifier: Modifier = Modifier,
) {
    if (covers.size < COMBINATION_COVER_COUNT) return

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val collageWidthPx = viewportWidthPx
        val topRowHeightPx = collageWidthPx / 2f
        val bottomRowHeightPx = collageWidthPx / 4f
        val collageHeightPx = topRowHeightPx + bottomRowHeightPx

        val collageCenterX = collageWidthPx / 2f
        val collageCenterY = collageHeightPx / 2f
        val firstImageCenterX = collageWidthPx / 4f
        val firstImageCenterY = topRowHeightPx / 2f

        val angleRad = Math.toRadians(COMBINATION_ROTATION_DEGREES.toDouble())
        val vectorX = (firstImageCenterX - collageCenterX) * COMBINATION_SCALE
        val vectorY = (firstImageCenterY - collageCenterY) * COMBINATION_SCALE
        val rotatedVectorX = vectorX * cos(angleRad).toFloat() - vectorY * sin(angleRad).toFloat()
        val rotatedVectorY = vectorX * sin(angleRad).toFloat() + vectorY * cos(angleRad).toFloat()
        val focalPointX = viewportWidthPx * (0.5f + COMBINATION_FOCUS_OFFSET_X)
        val focalPointY = viewportHeightPx * (0.5f + COMBINATION_FOCUS_OFFSET_Y)
        val computedTranslationX = focalPointX - (collageCenterX + rotatedVectorX)
        val computedTranslationY = focalPointY - (collageCenterY + rotatedVectorY)

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = computedTranslationX
                        translationY = computedTranslationY
                        rotationZ = COMBINATION_ROTATION_DEGREES
                        scaleX = COMBINATION_SCALE
                        scaleY = COMBINATION_SCALE
                    },
        ) {
            ImageCollageContent(covers, animation)
        }
    }
}

@Composable
private fun ImageCollageContent(
    covers: List<MusicArtwork?>,
    animation: CoverAnimation?,
) {
    Column(Modifier.fillMaxWidth()) {
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth()) {
                val indices = if (row == 0) 0..1 else 2..4
                for (index in indices) {
                    AudioCover(
                        artwork = covers[index],
                        modifier = Modifier.weight(1f).aspectRatio(1f).tileEntrance(animation, index),
                        onReady = animation?.track(index)?.onReady,
                    )
                }
                if (row == 1) Spacer(Modifier.weight(1f).aspectRatio(1f))
            }
        }
    }
}

private fun Modifier.tileEntrance(
    animation: CoverAnimation?,
    index: Int,
): Modifier {
    if (animation == null || !animation.staggered) return this
    // 先固定格子的裁剪边界，只缩放里面的图片。
    return clipToBounds().graphicsLayer {
        val localTime = animation.track(index).elapsed.value
        alpha = LinearOutSlowInEasing.transform((localTime / TILE_FADE_MILLIS).coerceIn(0f, 1f))
        val scale = lerp(1.09f, 1f, EaseOutStrong.transform((localTime / TILE_ZOOM_MILLIS).coerceIn(0f, 1f)))
        scaleX = scale
        scaleY = scale
    }
}
