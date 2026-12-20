@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import android.os.FileUtils
import android.text.TextUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.linc.amplituda.Amplituda
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.App
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.DynamicCoverType
import me.spica27.spicamusic.common.entity.ProgressBarStyle
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.feature.library.domain.ArtistUseCases
import me.spica27.spicamusic.feature.library.domain.SongUseCases
import me.spica27.spicamusic.player.api.PlayMode
import me.spica27.spicamusic.ui.adaptive.LocalWindowLayout
import me.spica27.spicamusic.ui.basic_widget.SongRowMoreButton
import me.spica27.spicamusic.ui.dialog.artistRouteFor
import me.spica27.spicamusic.ui.glass.LiquidGlassVariant
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.glass.liquidGlass
import me.spica27.spicamusic.ui.home.player_bar.PlayerCoverTransition
import me.spica27.spicamusic.ui.navigation.AudioEffectsRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.SleepTimerRoute
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.player.pages.CurrPlaylistPage
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.FluidMusicBackground
import me.spica27.spicamusic.ui.widget.LottieFeedbackIcon
import me.spica27.spicamusic.ui.widget.audio_seekbar.AudioDynamicWaveSlider
import me.spica27.spicamusic.ui.widget.audio_seekbar.AudioWaveSlider
import me.spica27.spicamusic.ui.widget.audio_seekbar.GlowParticleSeekBar
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.holographicCoverTilt
import me.spica27.spicamusic.ui.widget.materialSharedAxisY
import me.spica27.spicamusic.ui.widget.materialSharedAxisYIn
import me.spica27.spicamusic.ui.widget.materialSharedAxisYOut
import me.spica27.spicamusic.ui.widget.rememberLottieFeedback
import me.spica27.spicamusic.ui.widget.rememberSlideDistance
import me.spica27.spicamusic.ui.widget.rememberSpringOverscroll
import me.spica27.spicamusic.utils.Nav3Transitions
import me.spica27.spicamusic.utils.rememberDominantColorFromUri
import org.koin.compose.koinInject
import timber.log.Timber
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

// 常量定义

// 展开动画透明度阈值常量
private const val PAGE_COUNT = 2
const val DEFAULT_PAGE = 0
const val QUEUE_PAGE = 1
private const val PLAYER_SURFACE_ENTER_DURATION_MILLIS = 240
private const val PLAYER_SURFACE_EXIT_DURATION_MILLIS = 160
private val EmptyFftDrawData = FloatArray(0)

private enum class PlayerSurface {
    Player,
    Lyrics,
}

private fun playerSurfaceTransform(reducedMotion: Boolean): ContentTransform =
    if (reducedMotion) {
        fadeIn(
            tween(
                durationMillis = PLAYER_SURFACE_EXIT_DURATION_MILLIS,
                easing = EaseOutEmphasized,
            ),
        ) togetherWith
            fadeOut(
                tween(
                    durationMillis = PLAYER_SURFACE_EXIT_DURATION_MILLIS,
                    easing = EaseOutEmphasized,
                ),
            )
    } else {
        (
            fadeIn(
                tween(
                    durationMillis = PLAYER_SURFACE_ENTER_DURATION_MILLIS,
                    delayMillis = 40,
                    easing = EaseOutEmphasized,
                ),
            ) +
                scaleIn(
                    animationSpec =
                        tween(
                            durationMillis = PLAYER_SURFACE_ENTER_DURATION_MILLIS,
                            easing = EaseOutEmphasized,
                        ),
                    initialScale = 0.985f,
                )
        ) togetherWith
            (
                fadeOut(
                    tween(
                        durationMillis = PLAYER_SURFACE_EXIT_DURATION_MILLIS,
                        easing = EaseOutEmphasized,
                    ),
                ) +
                    scaleOut(
                        animationSpec =
                            tween(
                                durationMillis = PLAYER_SURFACE_ENTER_DURATION_MILLIS,
                                easing = EaseOutEmphasized,
                            ),
                        targetScale = 0.96f,
                    )
            )
    }

/** 保存动态波形的最后一帧，场景被覆盖时停掉订阅但不让底层 UI 闪为空。 */
private class FftDrawDataHolder {
    var data: FloatArray = EmptyFftDrawData
}

/** 保存播放器被覆盖前的位置，隐藏场景不再读取高频 Snapshot 状态。 */
private class PlaybackPositionHolder {
    @Volatile
    var realPosition: Float = 0f

    @Volatile
    var seekPosition: Float = 0f
}

// 主屏幕组件

/**
 * 全屏播放器页面
 */
@Composable
internal fun ExpandedPlayerScreen(
    coverTransition: PlayerCoverTransition,
    showDynamicBackground: Boolean,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = LocalPlayerViewModel.current,
    onCollapse: () -> Unit,
    progressProvider: () -> Float = { 1f }, // 展开进度提供器，避免整棵树每帧重组
    initialPage: Int = DEFAULT_PAGE, // 初始页面索引
    animationsEnabled: Boolean = true,
    dragHandle: @Composable () -> Unit = {},
) {
    val backStack = LocalBackStack.current
    var playerSurface by remember { mutableStateOf(PlayerSurface.Player) }
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
    val playMode by viewModel.playMode.collectAsStateWithLifecycle()
    val currentMediaItem by viewModel.currentMediaItem.collectAsStateWithLifecycle()
    val duration by viewModel.currentDuration.collectAsStateWithLifecycle()
    val audioQualityInfo =
        remember(currentMediaItem?.mediaId, currentMediaItem?.mediaMetadata?.extras) {
            currentMediaItem.toAudioQualityInfo()
        }

    // 直接监听生命周期，避免后台停止收集后无法更新前台状态。
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppInForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, _ ->
                isAppInForeground =
                    lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 切歌时重置拖动进度。
    val mediaId = currentMediaItem?.mediaId
    // 保留状态引用，在进度条中读取，避免整页随播放位置更新。
    val seekValueState = remember(mediaId) { mutableFloatStateOf(0f) }
    var isSeekingState by remember(mediaId) { mutableStateOf(false) }

    // 场景不可见时不订阅播放位置；SeekBar 通过 PlaybackPositionHolder 保留最后一帧。
    val positionState =
        if (animationsEnabled) {
            viewModel.currentPosition.collectAsStateWithLifecycle()
        } else {
            remember(mediaId) { mutableLongStateOf(0L) }
        }
    val positionHolder = remember(mediaId) { PlaybackPositionHolder() }

    val songFavorite by viewModel.currentSongFavorite.collectAsStateWithLifecycle()
    val isLike = songFavorite?.takeIf { it.mediaId == mediaId }?.isFavorite

    // 返回手势和封面特效沿用原来的进度阈值，动态背景单独等待展开动画结束。
    val isNearlyExpanded by remember(progressProvider) {
        derivedStateOf { progressProvider() > .99f }
    }
    // 在协程中同步播放位置，避免组合阶段读取高频状态。
    LaunchedEffect(mediaId, animationsEnabled) {
        if (!animationsEnabled) return@LaunchedEffect
        snapshotFlow { positionState.value }
            .collect { position ->
                positionHolder.realPosition = position.toFloat()
                if (!isSeekingState) {
                    seekValueState.floatValue = position.toFloat()
                    positionHolder.seekPosition = position.toFloat()
                }
            }
    }

    val coroutineScope = rememberCoroutineScope()

    // 使用指定的初始页面。
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { PAGE_COUNT })
    val amplitudeCache = remember { linkedMapOf<String, List<Int>>() }

    val coverVisible by remember(pagerState) {
        derivedStateOf {
            playerSurface == PlayerSurface.Player &&
                pagerState.currentPage == DEFAULT_PAGE &&
                !pagerState.isScrollInProgress &&
                pagerState.currentPageOffsetFraction == 0f
        }
    }
    DisposableEffect(coverTransition, coverVisible) {
        coverTransition.available = coverVisible
        onDispose { coverTransition.available = false }
    }

    BackHandler(isNearlyExpanded && animationsEnabled) {
        when {
            playerSurface == PlayerSurface.Lyrics -> playerSurface = PlayerSurface.Player
            pagerState.currentPage != DEFAULT_PAGE -> {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(
                        DEFAULT_PAGE,
                        animationSpec = tween(durationMillis = 300, easing = EaseOutCubic),
                    )
                }
            }

            else -> {
                playerSurface = PlayerSurface.Player
                onCollapse.invoke()
            }
        }
    }

    // 滚动结束后吸附到最近页面，避免手势取消时停在两页之间。
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling && abs(pagerState.currentPageOffsetFraction) > 0.01f) {
                    pagerState.animateScrollToPage(
                        pagerState.currentPage,
                        animationSpec = tween(durationMillis = 300, easing = EaseOutCubic),
                    )
                }
            }
    }

    // 从封面提取主色调
    val coverColor =
        rememberDominantColorFromUri(
            uri = currentMediaItem?.mediaMetadata?.artworkUri,
            fallbackColor = MaterialTheme.colorScheme.primary,
        )
    val hazeState = rememberHazeState()
    val lyricsScrimAlpha =
        animateFloatAsState(
            targetValue = if (playerSurface == PlayerSurface.Lyrics) 1f else 0f,
            animationSpec =
                tween(
                    durationMillis = PLAYER_SURFACE_ENTER_DURATION_MILLIS,
                    easing = EaseOutEmphasized,
                ),
            label = "lyricsScrimAlpha",
        )
    val lyricsScrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.14f)

    Box(
        modifier =
            modifier
                .graphicsLayer {
                    alpha = progressProvider()
                }.background(MaterialTheme.colorScheme.surface)
                .fillMaxSize(),
    ) {
        // 仅在页面可见且应用在前台时启用动态背景。
        FluidMusicBackground(
            modifier =
                Modifier
                    .fillMaxSize()
                    // 队列顶栏在关闭玻璃时仍需采样动态背景，用于渐变模糊。
                    .hazeSource(hazeState),
            coverColor = coverColor,
            isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
            coverUri = { currentMediaItem?.mediaMetadata?.artworkUri },
            showDynamicBackground = showDynamicBackground,
            enabled = animationsEnabled && isAppInForeground,
        )

        // 歌词模式只压暗同一份动态背景，不创建第二个背景实例。
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = lyricsScrimAlpha.value }
                    .background(lyricsScrimColor),
        )

        // 播放器与全屏歌词是同一播放器容器中的两种前景模式，而非两个导航目的地。
        AnimatedContent(
            targetState = playerSurface,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                Nav3Transitions.zoom()
            },
            contentKey = { it },
            label = "playerSurface",
        ) { surface ->
            when (surface) {
                PlayerSurface.Player -> {
                    VerticalPager(
                        modifier = Modifier.fillMaxSize(),
                        state = pagerState,
                        key = { page -> page },
                        overscrollEffect = rememberSpringOverscroll(Orientation.Vertical),
                        flingBehavior =
                            PagerDefaults.flingBehavior(
                                state = pagerState,
                                snapPositionalThreshold = .2f,
                            ),
                    ) { page ->
                        if (page == DEFAULT_PAGE) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                dragHandle()
                                PlayerPage(
                                    coverTransition = coverTransition,
                                    isNearlyExpanded = isNearlyExpanded,
                                    fftDrawData = viewModel.fftDrawData,
                                    hazeState = hazeState,
                                    isSeekingState = isSeekingState,
                                    currentMediaItem = currentMediaItem,
                                    audioQualityInfo = audioQualityInfo,
                                    realPositionProvider = {
                                        if (animationsEnabled) {
                                            positionState.value.toFloat()
                                        } else {
                                            positionHolder.realPosition
                                        }
                                    },
                                    seekPositionProvider = {
                                        if (animationsEnabled) {
                                            seekValueState.floatValue
                                        } else {
                                            positionHolder.seekPosition
                                        }
                                    },
                                    duration = duration,
                                    isPlaying = isPlaying,
                                    isLike = isLike,
                                    playMode = playMode,
                                    onValueChange = {
                                        isSeekingState = true
                                        seekValueState.floatValue = it * duration
                                        positionHolder.seekPosition = seekValueState.floatValue
                                    },
                                    onValueChangeFinished = {
                                        viewModel.seekTo(seekValueState.floatValue.toLong())
                                        isSeekingState = false
                                    },
                                    onPlayPauseClick = { viewModel.togglePlayPause() },
                                    onPreviousClick = { viewModel.skipToPrevious() },
                                    onNextClick = { viewModel.skipToNext() },
                                    onPlayModeChange = viewModel::setPlayMode,
                                    onFavoriteClick = { mediaId?.let(viewModel::toggleSongFavorite) },
                                    onNavigate = { route -> backStack.add(route) },
                                    onCollapse = onCollapse,
                                    onLyricsClick = { playerSurface = PlayerSurface.Lyrics },
                                    timerActive = sleepTimer != null,
                                    onPlaylistClick = {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(
                                                QUEUE_PAGE,
                                                animationSpec =
                                                    tween(
                                                        durationMillis = 320,
                                                        easing = EaseOutEmphasized,
                                                    ),
                                            )
                                        }
                                    },
                                    progressProvider = progressProvider,
                                    isAppInForeground = isAppInForeground,
                                    animationsEnabled = animationsEnabled,
                                    amplitudeCache = amplitudeCache,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            CurrPlaylistPage(
                                onNavigateBack = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(
                                            DEFAULT_PAGE,
                                            animationSpec =
                                                tween(
                                                    durationMillis = 300,
                                                    easing = EaseOutCubic,
                                                ),
                                        )
                                    }
                                },
                                navigationIcon = Icons.Rounded.KeyboardArrowDown,
                                navigationContentDescription = stringResource(R.string.back_to_player),
                                chromeColor = MaterialTheme.colorScheme.surface,
                                contentWindowInsets =
                                    WindowInsets.systemBars.only(
                                        WindowInsetsSides.Vertical,
                                    ),
                                modifier = Modifier.fillMaxSize(),
                                hazeState = hazeState,
                                allowStartOverscroll = !pagerState.canScrollBackward,
                            )
                        }
                    }
                }

                PlayerSurface.Lyrics -> {
                    FullscreenLyricsSurface(
                        title =
                            currentMediaItem
                                ?.mediaMetadata
                                ?.title
                                ?.toString()
                                ?: stringResource(R.string.unknown_song),
                        artist =
                            currentMediaItem
                                ?.mediaMetadata
                                ?.artist
                                ?.toString()
                                ?: stringResource(R.string.unknown_artist),
                        artwork = currentMediaItem?.mediaMetadata?.artwork(),
                        hazeState = hazeState,
                        isPlaying = isPlaying,
                        onBack = { playerSurface = PlayerSurface.Player },
                        onPlayPauseClick = { viewModel.togglePlayPause() },
                        onPreviousClick = { viewModel.skipToPrevious() },
                        onNextClick = { viewModel.skipToNext() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

// 音频信息组件

@Immutable
private data class AudioQualityInfo(
    val sampleRate: Int,
    val bitRate: Int,
    val isLossless: Boolean,
)

private fun MediaItem?.toAudioQualityInfo(): AudioQualityInfo {
    val extras = this?.mediaMetadata?.extras
    val sampleRate = extras?.getInt("sampleRate") ?: 0
    val bitRate = extras?.getInt("bitRate") ?: 0
    val mimeType = extras?.getString("mimeType").orEmpty()
    val isLossless =
        mimeType.contains("flac", ignoreCase = true) ||
            mimeType.contains("alac", ignoreCase = true) ||
            mimeType.contains("wav", ignoreCase = true)

    return AudioQualityInfo(
        sampleRate = sampleRate,
        bitRate = bitRate,
        isLossless = isLossless,
    )
}

@Composable
private fun AudioQualityInfo.label(): String =
    buildList {
        if (sampleRate > 0) {
            val khz =
                if (sampleRate % 1000 == 0) {
                    (sampleRate / 1000).toString()
                } else {
                    String.format(Locale.ROOT, "%.1f", sampleRate / 1000f)
                }
            add(stringResource(R.string.sample_rate_format, khz))
        }
        if (bitRate > 0) add(stringResource(R.string.kbps_format, bitRate / 1000))
        when {
            isLossless -> add(stringResource(R.string.lossless))
            bitRate >= 320000 -> add(stringResource(R.string.high_quality))
        }
    }.joinToString("  ·  ")

@Composable
private fun PlayerPage(
    coverTransition: PlayerCoverTransition,
    isNearlyExpanded: Boolean,
    fftDrawData: StateFlow<FloatArray>,
    hazeState: HazeState,
    currentMediaItem: MediaItem?,
    audioQualityInfo: AudioQualityInfo,
    seekPositionProvider: () -> Float,
    realPositionProvider: () -> Float,
    duration: Long,
    isPlaying: Boolean,
    isLike: Boolean?,
    playMode: PlayMode,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayModeChange: (PlayMode) -> Unit,
    onFavoriteClick: () -> Unit,
    onNavigate: (Route) -> Unit,
    onCollapse: () -> Unit,
    onLyricsClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    timerActive: Boolean,
    progressProvider: () -> Float,
    isAppInForeground: Boolean,
    animationsEnabled: Boolean,
    amplitudeCache: MutableMap<String, List<Int>>,
    modifier: Modifier = Modifier,
    isSeekingState: Boolean = false,
) {
    // 读取动态封面设置
    val preferencesManager: PreferencesManager = koinInject()
    val dynamicCoverTypeValue by preferencesManager
        .getString(PreferencesManager.Keys.DYNAMIC_COVER_TYPE, DynamicCoverType.ShiningStars.value)
        .collectAsStateWithLifecycle(initialValue = DynamicCoverType.ShiningStars.value)
    val dynamicCoverType =
        remember(dynamicCoverTypeValue) {
            DynamicCoverType.fromString(dynamicCoverTypeValue)
        }
    val progressBarStyleValue by preferencesManager
        .getString(
            PreferencesManager.Keys.PROGRESS_BAR_STYLE,
            ProgressBarStyle.DynamicWaveform.value,
        ).collectAsStateWithLifecycle(initialValue = ProgressBarStyle.DynamicWaveform.value)
    val progressBarStyle =
        remember(progressBarStyleValue) {
            ProgressBarStyle.fromString(progressBarStyleValue)
        }
    val songUseCases = koinInject<SongUseCases>()
    val artistUseCases = koinInject<ArtistUseCases>()
    val scope = rememberCoroutineScope()
    val mediaStoreId = currentMediaItem?.mediaId?.toLongOrNull()
    var openingDetails by remember { mutableStateOf(false) }

    fun openDetails(destination: suspend (Long) -> Route?) {
        if (mediaStoreId == null || openingDetails) return
        openingDetails = true
        scope.launch {
            try {
                destination(mediaStoreId)?.let(onNavigate)
            } finally {
                openingDetails = false
            }
        }
    }

    DisposableEffect(coverTransition) {
        onDispose { coverTransition.player.bounds = null }
    }
    val playAnimations = animationsEnabled && isAppInForeground
    val coverEffectsEnabled = isNearlyExpanded && playAnimations && !LocalReducedMotion.current
    val metadata = currentMediaItem?.mediaMetadata
    val artist = metadata?.artist?.toString()?.takeIf { it.isNotBlank() }
    val title = metadata?.title?.toString() ?: stringResource(R.string.unknown_song)

    // 缓存在播放器与歌词切换时保留，切歌时不沿用上一首的波形。
    val amplituda = koinInject<Amplituda>()
    val mediaId = currentMediaItem?.mediaId
    var ampState by remember(mediaId, progressBarStyle) { mutableStateOf(emptyList<Int>()) }
    LaunchedEffect(mediaId, progressBarStyle) {
        if (progressBarStyle != ProgressBarStyle.TimeDomainWaveform || mediaId == null) return@LaunchedEffect
        ampState =
            amplitudeCache[mediaId] ?: loadAmplitudeData(currentMediaItem, amplituda, songUseCases).also { data ->
                if (amplitudeCache.size >= 3) amplitudeCache.remove(amplitudeCache.keys.first())
                amplitudeCache[mediaId] = data
            }
    }

    val window = LocalWindowLayout.current
    val compact = window.height < 700.dp
    PlayerPageLayout(
        modifier = modifier.navigationBarsPadding(),
        twoColumns = window.twoColumnPlayer && !window.tableTopPlayer && window.width >= 480.dp,
        compact = compact,
        cover = {
            Box(
                modifier =
                    Modifier
                        .aspectRatio(1f)
                        .holographicCoverTilt(
                            enabled = coverEffectsEnabled,
                            highlightColor = Color.White,
                            spectralColor = MaterialTheme.colorScheme.tertiary,
                        ).clip(Shapes.LargeCornerBasedShape)
                        .then(coverTransition.cover(coverTransition.player)),
            ) {
                AnimatedContent(
                    currentMediaItem,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true)
                    },
                    contentKey = { it?.mediaId ?: "-1" },
                ) { item ->
                    AudioCover(
                        artwork = item?.mediaMetadata?.artwork(),
                        transparentLoading = true,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clickHighlight(
                                    onClickLabel = stringResource(R.string.tab_lrc),
                                    role = Role.Button,
                                    onClick = onLyricsClick,
                                ),
                    )
                }
            }
        },
        songInfo = {
            SongInfo(
                title = title,
                artist = artist ?: stringResource(R.string.unknown_artist),
                onArtistClick =
                    if (artist != null && mediaStoreId != null) {
                        { openDetails { id -> artistRouteFor(artistUseCases.getSongCredits(id)) } }
                    } else {
                        null
                    },
                mediaId = mediaId,
                isLike = isLike,
                playAnimations = playAnimations,
                onFavoriteClick = onFavoriteClick,
                onMoreClick = { openDetails { id -> songUseCases.getSongByMediaStoreId(id)?.let(::SongMenuRoute) } },
                modifier = Modifier.playerReveal(progressProvider, 0.35f, 0.75f),
            )
            MiniLyric(
                onClick = onLyricsClick,
                modifier = Modifier.fillMaxWidth().playerReveal(progressProvider, 0.45f, 0.80f),
            )
        },
    ) {
        Spacer(Modifier.height(if (compact) Spacing.ExtraSmall else Spacing.Medium))
        SeekBarSection(
            seekPositionProvider = seekPositionProvider,
            realPositionProvider = realPositionProvider,
            duration = duration,
            amplitudes = ampState,
            progressBarStyle = progressBarStyle,
            fftDrawData = fftDrawData,
            quality = audioQualityInfo.label(),
            sliderHeight = if (compact) 56.dp else 80.dp,
            isPlaying = isPlaying,
            animationsEnabled = playAnimations,
            isSeekingState = isSeekingState,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.playerReveal(progressProvider, 0.50f, 0.85f),
        )
        Spacer(Modifier.height(if (compact) Spacing.Small else Spacing.Large))
        TransportControls(
            modifier = Modifier.playerReveal(progressProvider, 0.55f, 0.95f),
            isPlaying = isPlaying,
            playAnimations = playAnimations,
            hazeState = hazeState,
            playMode = playMode,
            onPlayModeChange = onPlayModeChange,
            onPlayPauseClick = onPlayPauseClick,
            onPreviousClick = onPreviousClick,
            onNextClick = onNextClick,
        )
        Spacer(Modifier.height(if (compact) Spacing.Medium else Spacing.ExtraLarge))
        PlayerBottomBar(
            modifier = Modifier.playerReveal(progressProvider, 0.60f, 1f),
            hazeState = hazeState,
            timerActive = timerActive,
            onCollapse = onCollapse,
            onSleepTimerClick = { onNavigate(SleepTimerRoute) },
            onLyricsClick = onLyricsClick,
            onPlaylistClick = onPlaylistClick,
            onAudioEffectsClick = { onNavigate(AudioEffectsRoute) },
        )
    }
}

/** 窄屏保留底部控制区，封面占剩余空间。宽屏将两者并排放置。 */
@Composable
internal fun PlayerPageLayout(
    twoColumns: Boolean,
    compact: Boolean,
    cover: @Composable () -> Unit,
    songInfo: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    controls: @Composable () -> Unit,
) {
    val content =
        modifier
            .widthIn(max = if (twoColumns) 1080.dp else 560.dp)
            .fillMaxSize()
            .padding(horizontal = Spacing.Large)
            .padding(bottom = if (compact) Spacing.Small else Spacing.Large)
    if (twoColumns) {
        Row(
            modifier = content,
            horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraLarge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { cover() }
                if (compact) {
                    Spacer(Modifier.height(Spacing.Medium))
                    songInfo()
                }
            }
            Column(
                modifier = Modifier.widthIn(min = 264.dp).fillMaxWidth(.5f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!compact) songInfo()
                controls()
            }
        }
    } else {
        Column(modifier = content, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) { cover() }
            Spacer(Modifier.height(if (compact) Spacing.Medium else Spacing.ExtraLarge))
            songInfo()
            controls()
        }
    }
}

private fun Modifier.playerReveal(
    progress: () -> Float,
    start: Float,
    end: Float,
): Modifier =
    graphicsLayer {
        alpha = calculateFadeAlpha(progress(), start, end)
        translationY = (1f - alpha) * 24f
    }

// 界面子组件

/** 独立进度条，局部读取播放位置。 */
@Composable
internal fun SeekBarSection(
    seekPositionProvider: () -> Float,
    realPositionProvider: () -> Float,
    duration: Long,
    amplitudes: List<Int>,
    progressBarStyle: ProgressBarStyle,
    fftDrawData: StateFlow<FloatArray>,
    quality: String,
    sliderHeight: Dp,
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    isSeekingState: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seekPosition = seekPositionProvider()
    val realPosition = realPositionProvider()
    // FFT 插值计算随下方 collectAsStateWithLifecycle 收集自动启停，无需手动订阅/解绑
    val useDynamicWaveform =
        progressBarStyle == ProgressBarStyle.DynamicWaveform &&
            animationsEnabled
    // 保存已绘制的画面；播放片段变化由插值器平滑处理，不直接重建成空白。
    val fftDataHolder = remember { FftDrawDataHolder() }
    Column(modifier = modifier) {
        val sliderModifier = Modifier.fillMaxWidth().height(sliderHeight)
        val sliderProgress = if (duration > 0) (seekPosition / duration).coerceIn(0f, 1f) else 0f
        when (progressBarStyle) {
            ProgressBarStyle.DynamicWaveform -> {
                val amplitudesToDraw =
                    if (useDynamicWaveform) {
                        val drawData by fftDrawData.collectAsStateWithLifecycle()
                        SideEffect { fftDataHolder.data = drawData }
                        drawData
                    } else {
                        fftDataHolder.data
                    }
                AudioDynamicWaveSlider(
                    progress = sliderProgress,
                    fftAmplitudes = amplitudesToDraw,
                    onProgressChange = onValueChange,
                    onProgressChangeFinished = onValueChangeFinished,
                    waveformBrush = SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest),
                    progressBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    modifier = sliderModifier,
                )
            }

            ProgressBarStyle.TimeDomainWaveform -> {
                AudioWaveSlider(
                    progress = sliderProgress,
                    amplitudes = amplitudes,
                    onProgressChange = onValueChange,
                    onProgressChangeFinished = onValueChangeFinished,
                    waveformBrush = SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest),
                    progressBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    modifier = sliderModifier,
                )
            }

            ProgressBarStyle.GlowParticles -> {
                GlowParticleSeekBar(
                    progress = sliderProgress,
                    onProgressChange = onValueChange,
                    onProgressChangeFinished = onValueChangeFinished,
                    animationsEnabled = isPlaying && animationsEnabled && !LocalReducedMotion.current,
                    modifier = sliderModifier,
                )
            }
        }
        // 拖动时让出中间的空间，避免预览时间和音质信息重叠。
        val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.ExtraSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            Text(
                text = formatTime(realPosition.toLong()),
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.ExtraSmall),
            )
            // 只在开始和结束拖动时过渡，拖动中的时间更新不重启动画。
            val reducedMotion = LocalReducedMotion.current
            val slideDistance = rememberSlideDistance(Spacing.Small)
            AnimatedContent(
                targetState = isSeekingState,
                modifier = Modifier.weight(1f).wrapContentWidth(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    when {
                        !animationsEnabled -> EnterTransition.None togetherWith ExitTransition.None
                        reducedMotion -> fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                        else -> materialSharedAxisY(forward = targetState, slideDistance = slideDistance, durationMillis = 180)
                    }.using(null)
                },
                label = "seekTimeOrQuality",
            ) { seeking ->
                if (seeking) {
                    Text(
                        text = formatTime(seekPosition.toLong()),
                        style = timeStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier =
                            Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .padding(vertical = Spacing.ExtraSmall, horizontal = Spacing.Small),
                    )
                } else if (quality.isNotEmpty()) {
                    Text(
                        text = quality,
                        style = timeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                }
            }
            Text(
                text = formatTime(duration),
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// 播放器控制组件

@Composable
private fun SongInfo(
    title: String,
    artist: String,
    mediaId: String?,
    isLike: Boolean?,
    playAnimations: Boolean,
    onArtistClick: (() -> Unit)?,
    onFavoriteClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.Small)) {
            AnimatedContent(
                title,
                transitionSpec = { materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true) },
                label = "playerTitle",
            ) { text ->
                Text(
                    text = text,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            AnimatedContent(
                artist,
                transitionSpec = { materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true) },
                label = "playerArtist",
            ) { text ->
                Text(
                    text = text,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickHighlight(
                                enabled = onArtistClick != null,
                                onClickLabel = stringResource(R.string.view_artist),
                                role = Role.Button,
                                onClick = { onArtistClick?.invoke() },
                            ).padding(top = Spacing.ExtraSmall)
                            .basicMarquee(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.W500,
                    color =
                        if (onArtistClick != null) {
                            MaterialTheme.colorScheme.onSurface.copy(.9f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    maxLines = 1,
                )
            }
        }
        FavoriteButton(
            mediaId = mediaId,
            isLike = isLike,
            playAnimations = playAnimations,
            onClick = onFavoriteClick,
        )
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            SongRowMoreButton(onClick = onMoreClick, enabled = mediaId?.toLongOrNull() != null)
        }
    }
}

/** 随机与循环共用播放器的互斥模式，关闭随机时回到列表循环。 */
@Composable
internal fun TransportControls(
    isPlaying: Boolean,
    playAnimations: Boolean,
    playMode: PlayMode,
    onPlayModeChange: (PlayMode) -> Unit,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState = rememberHazeState(),
) {
    val colors = MaterialTheme.colorScheme
    val motionEnabled = playAnimations && !LocalReducedMotion.current
    val shuffle = playMode == PlayMode.SHUFFLE
    val repeatOne = playMode == PlayMode.LIST
    Row(
        modifier = modifier.widthIn(max = 384.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { onPlayModeChange(if (shuffle) PlayMode.LOOP else PlayMode.SHUFFLE) },
            modifier = Modifier.size(48.dp).semantics { selected = shuffle },
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = stringResource(R.string.shuffle_play),
                tint = if (shuffle) colors.primary else colors.onSurface,
            )
        }
        TrackSkipButton(previous = true, motionEnabled = motionEnabled, onClick = onPreviousClick)
        PlayPauseButton(
            isPlaying = isPlaying,
            motionEnabled = motionEnabled,
            hazeState = hazeState,
            onClick = onPlayPauseClick,
            modifier = Modifier.weight(1f, fill = false),
        )
        TrackSkipButton(previous = false, motionEnabled = motionEnabled, onClick = onNextClick)
        IconButton(
            onClick = { onPlayModeChange(if (playMode == PlayMode.LOOP) PlayMode.LIST else PlayMode.LOOP) },
            modifier = Modifier.size(48.dp).semantics { selected = !shuffle },
        ) {
            Icon(
                imageVector = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = stringResource(if (repeatOne) R.string.play_mode_repeat_one else R.string.play_mode_loop),
                tint = if (shuffle) colors.onSurface else colors.primary,
            )
        }
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    motionEnabled: Boolean,
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val usePrimary = !isPlaying && !LocalLiquidGlassConfig.current.enabled
    val label = stringResource(if (isPlaying) R.string.pause else R.string.play)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 1100f),
        label = "playPressScale",
    )
    IconButton(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = if (usePrimary) colors.onPrimary else colors.onSurface,
            ),
        modifier =
            modifier
                .size(width = 96.dp, height = 56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.liquidGlass(
                    hazeState = hazeState,
                    variant = LiquidGlassVariant.PlayButton,
                    shape = CircleShape,
                    fallbackColor = if (usePrimary) colors.primary else colors.surfaceContainerHighest,
                ).semantics { contentDescription = label },
    ) {
        PlayPauseIcon(
            isPlaying = isPlaying,
            motionEnabled = motionEnabled,
            tint = LocalContentColor.current,
        )
    }
}

@Composable
private fun TrackSkipButton(
    previous: Boolean,
    motionEnabled: Boolean,
    onClick: () -> Unit,
) {
    var clickCount by remember(motionEnabled) { mutableIntStateOf(0) }
    val label = stringResource(if (previous) R.string.previous_track else R.string.next_track)
    IconButton(
        onClick = {
            if (motionEnabled) clickCount++
            onClick()
        },
        modifier = Modifier.size(48.dp).semantics { contentDescription = label },
    ) {
        LottieFeedbackIcon(
            animation = rememberLottieFeedback(R.raw.lottie_skip_track, play = clickCount != 0, replayKey = clickCount),
            fallbackIcon = Icons.Rounded.SkipNext,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(32.dp).graphicsLayer { scaleX = if (previous) -1f else 1f },
        )
    }
}

@Composable
private fun PlayPauseIcon(
    isPlaying: Boolean,
    motionEnabled: Boolean,
    tint: Color,
) {
    val fallbackIcon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
    if (!motionEnabled) {
        Icon(imageVector = fallbackIcon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
        return
    }

    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_play_pause))
    val progress =
        animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = tween(durationMillis = 280, easing = LinearEasing),
            label = "playPauseMorph",
        )
    LottieFeedbackIcon(
        composition = composition,
        progress = { progress.value },
        fallbackIcon = fallbackIcon,
        tint = tint,
        modifier = Modifier.size(32.dp),
    )
}

@Composable
private fun PlayerBottomBar(
    hazeState: HazeState,
    timerActive: Boolean,
    onCollapse: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    onAudioEffectsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val surface =
        Modifier.liquidGlass(
            hazeState = hazeState,
            variant = LiquidGlassVariant.TopBar,
            shape = CircleShape,
            fallbackColor = colors.surfaceContainerHigh,
        )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCollapse, modifier = Modifier.size(48.dp).then(surface)) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.collapse),
                tint = colors.onSurface,
            )
        }
        Row(modifier = surface, horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
            IconButton(
                onClick = onSleepTimerClick,
                modifier = Modifier.size(48.dp).semantics { selected = timerActive },
                shape = CircleShape,
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = if (timerActive) colors.secondary else Color.Transparent,
                        contentColor = if (timerActive) colors.onSecondary else colors.onSurface,
                    ),
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = stringResource(R.string.settings_sleep_timer))
            }
            IconButton(onClick = onLyricsClick, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Lyrics, contentDescription = stringResource(R.string.tab_lrc), tint = colors.onSurface)
            }
            IconButton(onClick = onPlaylistClick, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Default.PlaylistPlay, contentDescription = stringResource(R.string.queue), tint = colors.onSurface)
            }
            IconButton(onClick = onAudioEffectsClick, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.settings_sound_effects), tint = colors.onSurface)
            }
        }
    }
}

@Composable
private fun FavoriteButton(
    mediaId: String?,
    isLike: Boolean?,
    playAnimations: Boolean,
    onClick: () -> Unit,
) {
    val motionEnabled = playAnimations && !LocalReducedMotion.current
    val animation =
        key(mediaId, motionEnabled) {
            var previousLike by remember { mutableStateOf(isLike) }
            var previousClip by remember { mutableStateOf<LottieClipSpec?>(null) }
            val clip =
                when {
                    !motionEnabled -> null
                    isLike == previousLike -> previousClip
                    previousLike == null || isLike == null -> null
                    isLike -> LottieClipSpec.Marker("favorite")
                    else -> LottieClipSpec.Marker("unfavorite")
                }
            SideEffect {
                previousLike = isLike
                previousClip = clip
            }
            rememberLottieFeedback(R.raw.lottie_player_favorite, play = clip != null, clip = clip)
        }
    val liked = isLike == true
    val label = stringResource(R.string.favorite)
    IconButton(
        modifier =
            Modifier.size(48.dp).semantics {
                contentDescription = label
                selected = liked
            },
        shape = CircleShape,
        onClick = onClick,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        LottieFeedbackIcon(
            animation = animation,
            fallbackIcon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            tint = LocalContentColor.current,
            modifier = Modifier.size(26.dp),
        )
    }
}

// 工具函数

/**
 * 格式化时间 (毫秒 -> mm:ss)
 */
fun formatTime(millis: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
    return String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
}

/**
 * 计算淡入透明度
 * @param progress 当前进度 (0-1)
 * @param start 开始淡入的进度
 * @param end 完成淡入的进度
 * @return 透明度值 (0-1)
 */
private fun calculateFadeAlpha(
    progress: Float,
    start: Float,
    end: Float,
): Float = ((progress - start) / (end - start)).coerceIn(0f, 1f)

/**
 * 加载音频波形数据
 */
private suspend fun loadAmplitudeData(
    mediaItem: MediaItem?,
    amplituda: Amplituda,
    songUseCases: SongUseCases,
): List<Int> =
    withContext(Dispatchers.IO) {
        val config = mediaItem?.localConfiguration ?: return@withContext emptyList()

        // ALAC 和 MP4 格式不支持波形提取
        if (config.mimeType == MimeTypes.AUDIO_ALAC || config.mimeType == MimeTypes.AUDIO_MP4) {
            return@withContext emptyList()
        }

        val cache = mediaItem.mediaMetadata.extras?.getString("waveformData")

        if (!TextUtils.isEmpty(cache)) {
            val cachedList = cache!!.split(",").mapNotNull { it.toIntOrNull() }
            if (cachedList.isNotEmpty()) {
                Timber.tag("ExpandedPlayerScreen").d("使用缓存的波形数据，长度: ${cachedList.size}")
                return@withContext cachedList
            }
        }
        Timber.tag("ExpandedPlayerScreen").d("没有缓存的波形数据，开始提取...")
        return@withContext try {
            val uri = config.uri
            App.getInstance().contentResolver.openInputStream(uri)?.use { inputStream ->
                val tempFile =
                    File.createTempFile("amplitude_cache", null, App.getInstance().cacheDir)

                try {
                    tempFile.outputStream().use { outputStream ->
                        FileUtils.copy(inputStream, outputStream)
                    }

                    var result = emptyList<Int>()
                    Timber.tag("ExpandedPlayerScreen").d("处理缓存文件: ${tempFile.absolutePath}")
                    amplituda.processAudio(tempFile).get(
                        {
                            result = it.amplitudesAsList()
                        },
                        { result = emptyList() },
                    )
                    songUseCases.updateSongWaveform(
                        mediaId = mediaItem.mediaId.toLongOrNull() ?: 0L,
                        waveformData = result.joinToString(","),
                    )
                    mediaItem.mediaMetadata.extras?.putString(
                        "waveformData",
                        result.joinToString(","),
                    )
                    result
                } finally {
                    tempFile.delete()
                }
            } ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }
