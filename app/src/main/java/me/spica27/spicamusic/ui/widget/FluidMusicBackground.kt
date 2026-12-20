package me.spica27.spicamusic.ui.widget

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydoves.landscapist.components.rememberImageComponent
import com.skydoves.landscapist.crossfade.CrossfadePlugin
import com.skydoves.landscapist.image.LandscapistImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import me.spica27.spicamusic.common.entity.DynamicSpectrumBackground
import me.spica27.spicamusic.player.api.IFFTProcessor
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.settings.SettingsViewModel
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.utils.blurhash.BlurHashTransformationPlugin
import org.koin.compose.viewmodel.koinViewModel
import timber.log.Timber
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 流动融合动态背景组件
 * 响应音乐FFT数据和封面颜色
 *
 * @param modifier 修饰符
 * @param coverColor 封面主色，用于色彩调整
 * @param enabled 是否启用动画
 * @param showDynamicBackground 展开完成后才挂载 TextureView，收起时冻结最后一帧并淡出
 * @param isDarkMode 暗色模式（true）或亮色模式（false），null时自动判断
 */
@Composable
fun FluidMusicBackground(
    modifier: Modifier = Modifier,
    coverColor: Color = Color(0xFF2196F3),
    isDarkMode: Boolean? = null,
    coverUri: () -> Uri? = { null },
    enabled: Boolean = true,
    showDynamicBackground: Boolean = true,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val modeValue by settingsViewModel.dynamicSpectrumBackground.collectAsStateWithLifecycle()
    val backgroundMode = remember(modeValue) { DynamicSpectrumBackground.fromString(modeValue) }
    // 静态模式不参与显隐动画，避免切换到动态模式时在退出动画中提前创建 TextureView。
    if (backgroundMode == DynamicSpectrumBackground.OFF || backgroundMode == DynamicSpectrumBackground.BlurCover) {
        MusicBackgroundContent(modifier, backgroundMode, coverColor, isDarkMode, coverUri, enabled = false)
        return
    }

    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        modifier = modifier,
        visible = showDynamicBackground,
        enter = fadeIn(if (reducedMotion) snap() else tween(240)),
        exit = fadeOut(if (reducedMotion) snap() else tween(160)),
        label = "playerBackground",
    ) {
        MusicBackgroundContent(
            modifier = Modifier.fillMaxSize(),
            backgroundMode = backgroundMode,
            coverColor = coverColor,
            isDarkMode = isDarkMode,
            coverUri = coverUri,
            enabled = showDynamicBackground && enabled,
        )
    }
}

@Composable
private fun MusicBackgroundContent(
    modifier: Modifier,
    backgroundMode: DynamicSpectrumBackground,
    coverColor: Color,
    isDarkMode: Boolean?,
    coverUri: () -> Uri?,
    enabled: Boolean,
) {
    // 淡出时立即停止 FFT 订阅和绘制循环，保留 TextureView 的最后一帧。
    val fftSnapshot =
        if (enabled) {
            val fftDrawData by LocalPlayerViewModel.current.fftDrawData.collectAsStateWithLifecycle()
            fftDrawData
        } else {
            remember { FloatArray(IFFTProcessor.BAND_COUNT) }
        }
    when (backgroundMode) {
        DynamicSpectrumBackground.TopGlow ->
            TopGlowBackground(
                modifier = modifier.blur(72.dp),
                fftDrawData = fftSnapshot,
                coverColor = coverColor,
                enabled = enabled,
            )

        DynamicSpectrumBackground.LiquidAurora ->
            LiquidAuroraBackground(
                modifier = modifier.blur(40.dp),
                fftDrawData = fftSnapshot,
                coverColor = coverColor,
                isDarkMode = isDarkMode,
                enabled = enabled,
            )

        DynamicSpectrumBackground.EffectShader -> {
            EffectShaderBackground(
                modifier = modifier,
                coverColor = coverColor,
                fftDrawData = fftSnapshot,
                isDarkMode = isDarkMode,
                enabled = enabled,
            )
        }

        DynamicSpectrumBackground.FluidWarp -> {
            FluidWarpBackground(
                modifier = modifier,
                coverColor = coverColor,
                fftDrawData = fftSnapshot,
                isDarkMode = isDarkMode,
                coverUri = coverUri,
                enabled = enabled,
            )
        }

        DynamicSpectrumBackground.OFF ->
            Box(modifier = modifier)

        DynamicSpectrumBackground.BlurCover -> {
            // 仅模糊封面，无动态效果
            Box(
                modifier = modifier,
            ) {
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface),
                )
                LandscapistImage(
                    modifier =
                        Modifier
                            .matchParentSize(),
                    imageModel = { coverUri.invoke() },
                    component =
                        rememberImageComponent {
                            +CrossfadePlugin(duration = 550)
                            +BlurHashTransformationPlugin()
                        },
                )
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
                )
            }
        }
    }
}

private const val RENDER_FRAME_DELAY_MS = 8L

private class TextureViewRenderLoop(
    threadName: String,
) {
    private val surfaceActive = AtomicBoolean(false)

    // 前台门控：切后台（ON_STOP）时置 true。TextureView 在 Activity 进后台时视图仍附着、
    // SurfaceTexture 不销毁，若不显式门控，渲染线程会拿着冻结的数据在后台继续 ~125fps 空转。
    private val paused = AtomicBoolean(false)

    // 场景可见性门控：与 Activity 生命周期独立。底层场景仍在栈中时冻结最后一帧，
    // 避免歌词页覆盖期间动态背景线程继续以约 125fps 空转。
    private val renderEnabled = AtomicBoolean(true)
    private val generation = AtomicInteger(0)
    private val stateLock = Any()
    private val renderDispatcher: ExecutorCoroutineDispatcher =
        Executors
            .newSingleThreadExecutor { runnable ->
                Thread(runnable, threadName).apply {
                    priority = Thread.MIN_PRIORITY
                }
            }.asCoroutineDispatcher()
    private val renderScope = CoroutineScope(renderDispatcher + SupervisorJob())
    private var drawJob: Job? = null

    // 保存 surface 与绘制逻辑，以便 resume() 时无需重新走 onSurfaceTextureAvailable 即可重启
    private var textureView: TextureView? = null
    private var drawFrame: ((android.graphics.Canvas) -> Unit)? = null

    fun start(
        textureView: TextureView,
        drawFrame: (android.graphics.Canvas) -> Unit,
    ) {
        synchronized(stateLock) {
            this.textureView = textureView
            this.drawFrame = drawFrame
        }
        launchLoop()
    }

    private fun launchLoop() {
        // 非阻塞地停掉旧循环：单线程 dispatcher 会串行化新旧循环，
        // 加上 generation token 校验，旧循环不可能在新循环启动后再向同一 surface 绘制。
        stop()
        if (paused.get() || !renderEnabled.get()) return
        val tv: TextureView
        val draw: (android.graphics.Canvas) -> Unit
        synchronized(stateLock) {
            tv = textureView ?: return
            draw = drawFrame ?: return
        }
        surfaceActive.set(true)
        val token = generation.incrementAndGet()

        synchronized(stateLock) {
            drawJob =
                renderScope.launch {
                    while (
                        isActive &&
                        surfaceActive.get() &&
                        generation.get() == token &&
                        renderEnabled.get()
                    ) {
                        val canvas =
                            try {
                                tv.lockCanvas(null)
                            } catch (e: IllegalStateException) {
                                Timber
                                    .tag("FluidMusicBackground")
                                    .w(e, "TextureView lockCanvas failed, stopping render loop")
                                break
                            }

                        if (canvas == null) {
                            delay(RENDER_FRAME_DELAY_MS)
                            continue
                        }

                        var shouldContinue = true
                        try {
                            if (!surfaceActive.get() || generation.get() != token) {
                                shouldContinue = false
                            } else {
                                draw(canvas)
                            }
                        } finally {
                            try {
                                tv.unlockCanvasAndPost(canvas)
                            } catch (e: IllegalStateException) {
                                Timber
                                    .tag("FluidMusicBackground")
                                    .w(
                                        e,
                                        "TextureView unlockCanvasAndPost failed, stopping render loop",
                                    )
                                shouldContinue = false
                            }
                        }

                        if (!shouldContinue) {
                            break
                        }

                        delay(RENDER_FRAME_DELAY_MS)
                    }
                }
        }
    }

    /** 切后台：暂停渲染，保留 surface 引用，回前台可无缝 resume。 */
    fun pause() {
        paused.set(true)
        stop()
    }

    /** 回前台：若之前处于暂停态则重启循环。 */
    fun resume() {
        if (!paused.getAndSet(false)) return
        launchLoop()
    }

    /** 场景不可见时冻结最后一帧；重新可见时恢复渲染。 */
    fun setEnabled(enabled: Boolean) {
        if (renderEnabled.getAndSet(enabled) == enabled) return
        if (enabled) {
            if (!paused.get()) launchLoop()
        } else {
            stop()
        }
    }

    /**
     * 非阻塞停止：翻转标志并 cancel job，但不 join。
     * 主线程路径（start / release / pause）用它，避免被渲染线程正卡在 lockCanvas 上拖住。
     */
    private fun stop() {
        surfaceActive.set(false)
        generation.incrementAndGet()
        synchronized(stateLock) {
            drawJob?.cancel()
            drawJob = null
        }
    }

    /**
     * surface 销毁路径专用：必须等渲染线程真正停手再返回 true，否则系统释放 SurfaceTexture 后
     * 渲染线程可能触到已释放的 surface。此处发生在 surface 已在销毁中，lockCanvas 会快速失败，
     * join 几乎不阻塞。
     */
    fun onSurfaceDestroyed() {
        val job =
            synchronized(stateLock) {
                surfaceActive.set(false)
                generation.incrementAndGet()
                val j = drawJob
                drawJob = null
                textureView = null
                drawFrame = null
                j
            }
        job?.cancel()
        if (job != null) {
            runBlocking { job.join() }
        }
    }

    fun release() {
        stop()
        synchronized(stateLock) {
            textureView = null
            drawFrame = null
        }
        renderScope.coroutineContext.cancel()
        renderDispatcher.close()
    }
}

/** 线程安全数据持有者，供 TopGlowBackground 绘制线程读取 */
private class TopGlowHolder {
    @Volatile
    var fftData: FloatArray = FloatArray(0)

    @Volatile
    var colorA: Int = android.graphics.Color.BLUE

    @Volatile
    var colorB: Int = android.graphics.Color.TRANSPARENT

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rectF = RectF()
}

@Composable
private fun TopGlowBackground(
    modifier: Modifier,
    fftDrawData: FloatArray,
    coverColor: Color,
    enabled: Boolean,
) {
    val holder = remember { TopGlowHolder() }
    val renderLoop = remember { TextureViewRenderLoop("TopGlow-Renderer") }

    SideEffect {
        renderLoop.setEnabled(enabled)
        holder.fftData = fftDrawData
        val luminance = calculateLuminance(coverColor)
        val hueShift = if (luminance < 0.5f) 24f else -24f
        holder.colorA = shiftHue(coverColor, hueShift).copy(alpha = 0.85f).toArgb()
        holder.colorB = shiftHue(coverColor, hueShift * 1.6f).copy(alpha = 0.2f).toArgb()
    }

    // 切后台暂停渲染、回前台恢复；组合销毁时释放
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, renderLoop) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> renderLoop.pause()
                    Lifecycle.Event.ON_START -> renderLoop.resume()
                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            renderLoop.release()
        }
    }

    AndroidView(
        modifier = modifier.blur(45.dp),
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                tv.isOpaque = false
                tv.surfaceTextureListener =
                    object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            renderLoop.start(tv) { canvas ->
                                canvas.drawColor(
                                    android.graphics.Color.TRANSPARENT,
                                    PorterDuff.Mode.CLEAR,
                                )
                                val data = holder.fftData
                                if (data.isEmpty()) return@start

                                val w = canvas.width.toFloat()
                                val h = canvas.height.toFloat()
                                val bandWidth = w / data.size
                                val blurRadius = (bandWidth * 1.5f).coerceAtLeast(4f)
                                holder.paint.shader =
                                    LinearGradient(
                                        0f,
                                        0f,
                                        w,
                                        h,
                                        holder.colorA,
                                        holder.colorB,
                                        Shader.TileMode.CLAMP,
                                    )

                                data.forEachIndexed { index, magnitude ->
                                    val energy = magnitude.coerceIn(0f, 1f)
                                    val barHeight = h * 0.8f * energy + h * 0.08f
                                    val left = index * bandWidth
                                    holder.rectF.set(
                                        left,
                                        0f,
                                        left + max(1f, bandWidth * 0.9f),
                                        barHeight,
                                    )
                                    canvas.drawRect(holder.rectF, holder.paint)
                                }
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            renderLoop.onSurfaceDestroyed()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                    }
            }
        },
    )
}

/** 线程安全数据持有者，供 LiquidAuroraBackground 绘制线程读取 */
private class LiquidAuroraHolder {
    @Volatile
    var fftData: FloatArray = FloatArray(0)

    @Volatile
    var phase: Float = 0f

    val layerColorA = IntArray(3)
    val layerColorB = IntArray(3)
    val paths = Array(3) { android.graphics.Path() }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
}

@Composable
private fun LiquidAuroraBackground(
    modifier: Modifier,
    fftDrawData: FloatArray,
    coverColor: Color,
    isDarkMode: Boolean?,
    enabled: Boolean,
) {
    val holder = remember { LiquidAuroraHolder() }
    val renderLoop = remember { TextureViewRenderLoop("LiquidAurora-Renderer") }

    SideEffect {
        renderLoop.setEnabled(enabled)
        holder.fftData = fftDrawData
        val elapsed = System.currentTimeMillis() % 20_000L
        holder.phase = elapsed / 20_000f * 360f

        val alpha = if (isDarkMode == true) 0.9f else 0.75f
        for (layer in 0 until 3) {
            val colorA = shiftHue(coverColor, layer * 18f + 120f)
            val colorB = shiftHue(coverColor, layer * -14f - 116f)
            holder.layerColorA[layer] = colorA.copy(alpha = (alpha - layer * 0.2f)).toArgb()
            holder.layerColorB[layer] =
                colorB.copy(alpha = (alpha - layer * 0.3f).coerceAtLeast(0.1f)).toArgb()
        }
    }

    // 切后台暂停渲染、回前台恢复；组合销毁时释放
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, renderLoop) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> renderLoop.pause()
                    Lifecycle.Event.ON_START -> renderLoop.resume()
                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            renderLoop.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                tv.isOpaque = true
                tv.surfaceTextureListener =
                    object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            renderLoop.start(tv) { canvas ->
                                canvas.drawColor(
                                    android.graphics.Color.TRANSPARENT,
                                    PorterDuff.Mode.CLEAR,
                                )
                                val data = holder.fftData
                                if (data.isEmpty()) return@start

                                val w = canvas.width.toFloat()
                                val h = canvas.height.toFloat()
                                val layers = 3
                                val chunkSize = (data.size / layers).coerceAtLeast(1)

                                repeat(layers) { layer ->
                                    val startIndex = layer * chunkSize
                                    val endIndex = min(data.size, startIndex + chunkSize)
                                    if (startIndex >= endIndex) return@repeat

                                    val path = holder.paths[layer]
                                    path.reset()
                                    path.moveTo(0f, 0f)

                                    val steps = endIndex - startIndex
                                    val amplitude = h * (0.28f - layer * 0.05f)
                                    val phaseShift =
                                        (holder.phase + layer * 45f) * (PI / 180.0)

                                    for (index in 0 until steps) {
                                        val progress =
                                            if (steps == 1) {
                                                0f
                                            } else {
                                                index / (steps - 1f)
                                            }
                                        val energy = data[startIndex + index].coerceIn(0f, 1f)
                                        val wave =
                                            sin(progress * 6f + phaseShift).toFloat()
                                        val y =
                                            h * 0.35f -
                                                amplitude * energy -
                                                amplitude * 0.2f * wave
                                        path.lineTo(progress * w, y)
                                    }

                                    path.lineTo(w, 0f)
                                    path.close()

                                    holder.paint.shader =
                                        LinearGradient(
                                            0f,
                                            0f,
                                            0f,
                                            h * 0.5f,
                                            intArrayOf(
                                                holder.layerColorA[layer],
                                                holder.layerColorB[layer],
                                                holder.layerColorB[layer],
                                            ),
                                            null,
                                            Shader.TileMode.CLAMP,
                                        )
                                    canvas.drawPath(path, holder.paint)
                                }
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            renderLoop.onSurfaceDestroyed()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                    }
            }
        },
    )
}

/**
 * 计算颜色亮度（感知亮度）
 */
private fun calculateLuminance(color: Color): Float = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

/**
 * 色相偏移辅助函数
 * 简化版本：通过RGB分量旋转实现
 */
private fun shiftHue(
    color: Color,
    degrees: Float,
): Color {
    val amount = degrees / 360f

    // 简单的颜色偏移算法
    val r = color.red
    val g = color.green
    val b = color.blue

    return when {
        amount > 0 ->
            Color(
                red = (r + amount * (1 - r)).coerceIn(0f, 1f),
                green = (g - amount * g * 0.5f).coerceIn(0f, 1f),
                blue = (b + amount * (1 - b) * 0.5f).coerceIn(0f, 1f),
                alpha = color.alpha,
            )

        else ->
            Color(
                red = (r + amount * r * 0.5f).coerceIn(0f, 1f),
                green = (g - amount * (1 - g)).coerceIn(0f, 1f),
                blue = (b + amount * (1 - b)).coerceIn(0f, 1f),
                alpha = color.alpha,
            )
    }
}
