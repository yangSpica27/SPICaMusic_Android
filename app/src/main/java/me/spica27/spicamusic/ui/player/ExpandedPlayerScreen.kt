@file:Suppress("ktlint:standard:function-naming")

package me.spica27.spicamusic.ui.player

import android.os.FileUtils
import android.text.TextUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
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
import me.spica27.spicamusic.player.api.SleepTimerState
import me.spica27.spicamusic.ui.dialog.artistRouteFor
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.SleepTimerRoute
import me.spica27.spicamusic.ui.player.pages.CurrPlaylistPage
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.FluidMusicBackground
import me.spica27.spicamusic.ui.widget.LottieFeedbackIcon
import me.spica27.spicamusic.ui.widget.ShowOnIdleContent
import me.spica27.spicamusic.ui.widget.audio_seekbar.AudioDynamicWaveSlider
import me.spica27.spicamusic.ui.widget.audio_seekbar.AudioWaveSlider
import me.spica27.spicamusic.ui.widget.audio_seekbar.GlowParticleSeekBar
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.holographicCoverTilt
import me.spica27.spicamusic.ui.widget.materialSharedAxisYIn
import me.spica27.spicamusic.ui.widget.materialSharedAxisYOut
import me.spica27.spicamusic.ui.widget.rememberLottieFeedback
import me.spica27.spicamusic.ui.widget.rememberSpringOverscroll
import me.spica27.spicamusic.utils.Nav3Transitions
import me.spica27.spicamusic.utils.rememberDominantColorFromUri
import org.koin.compose.koinInject
import timber.log.Timber
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import androidx.compose.ui.util.lerp as floatLerp

// 常量定义

// 展开动画透明度阈值常量
private const val PAGE_COUNT = 2
const val DEFAULT_PAGE = 0
const val QUEUE_PAGE = 1
private const val PLAYER_SURFACE_ENTER_DURATION_MILLIS = 240
private const val PLAYER_SURFACE_EXIT_DURATION_MILLIS = 160
private const val HERO_REVEAL_THRESHOLD = 0.08f
private const val META_REVEAL_THRESHOLD = 0.18f
private const val MINI_LYRIC_REVEAL_THRESHOLD = 0.24f
private const val TAGS_REVEAL_THRESHOLD = 0.28f
private const val SEEKBAR_REVEAL_THRESHOLD = 0.34f
private const val PLAYER_CONTROLS_REVEAL_THRESHOLD = 0.48f
private const val COLLAPSED_HERO_SCALE = 0.82f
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
fun ExpandedPlayerScreen(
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

    // 返回手势沿用原来的进度阈值，动态背景单独等待展开动画结束。
    val isNearlyExpanded by remember(progressProvider) {
        derivedStateOf { progressProvider() > .99f }
    }
    val isPlayerPageRevealed by remember(progressProvider) {
        derivedStateOf { progressProvider() > .4f }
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
                                ShowOnIdleContent(
                                    modifier = Modifier.weight(1f),
                                    visible = isPlayerPageRevealed,
                                    delayMillis = 225,
                                    enter = Nav3Transitions.expand().targetContentEnter,
                                ) {
                                    PlayerPage(
                                        playerViewModel = viewModel,
                                        hazeState = hazeState,
                                        isSeekingState = isSeekingState,
                                        currentMediaItem = { currentMediaItem },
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
                                        onPlayModeClick = { viewModel.togglePlayMode() },
                                        onFavoriteClick = { mediaId?.let(viewModel::toggleSongFavorite) },
                                        onSleepTimerClick = { backStack.add(SleepTimerRoute) },
                                        onArtistClick = { route -> backStack.add(route) },
                                        onLyricsClick = { playerSurface = PlayerSurface.Lyrics },
                                        sleepTimer = sleepTimer,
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
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        } else {
                            ShowOnIdleContent(
                                true,
                                modifier = Modifier.fillMaxSize(),
                                delayMillis = 225,
                                enter = Nav3Transitions.slideUp().targetContentEnter,
                            ) {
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

// 播放器页面

/**
 * 播放器页面（原有的播放器内容）
 */
@Composable
private fun PlayerPage(
    playerViewModel: PlayerViewModel,
    hazeState: HazeState,
    currentMediaItem: () -> MediaItem?,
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
    onPlayModeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    /** 一位艺人时为详情页路由，多位署名时为选择框路由 */
    onArtistClick: (Route) -> Unit,
    onLyricsClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    sleepTimer: SleepTimerState?,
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
    var openingArtist by remember { mutableStateOf(false) }

    val coverEffectsEnabled = animationsEnabled && isAppInForeground && !LocalReducedMotion.current

    val title =
        currentMediaItem
            .invoke()
            ?.mediaMetadata
            ?.title
            ?.toString()
            ?: stringResource(R.string.unknown_song)
    val artistName =
        currentMediaItem
            .invoke()
            ?.mediaMetadata
            ?.artist
            ?.toString()
            ?.takeIf { it.isNotBlank() }
    val artist = artistName ?: stringResource(R.string.unknown_artist)

    Column(
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(horizontal = Spacing.ExtraLarge)
                .padding(top = Spacing.Medium, bottom = Spacing.Large),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 封面使用剩余空间，下方信息和控件保持底部对齐。
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = Spacing.Medium),
            contentAlignment = Alignment.Center,
        ) {
            // 点击封面，在当前播放器容器内切换到全屏歌词。
            Box(
                modifier =
                    Modifier
                        .aspectRatio(1f)
                        .graphicsLayer {
                            val heroReveal =
                                calculateFadeAlpha(progressProvider(), HERO_REVEAL_THRESHOLD)
                            alpha = heroReveal
                            translationY = (1f - heroReveal) * 48f
                            scaleX = floatLerp(COLLAPSED_HERO_SCALE, 1f, heroReveal)
                            scaleY = floatLerp(COLLAPSED_HERO_SCALE, 1f, heroReveal)
                        }.holographicCoverTilt(
                            enabled = coverEffectsEnabled,
                            highlightColor = Color.White,
                            spectralColor = MaterialTheme.colorScheme.tertiary,
                        ).clip(Shapes.LargeCornerBasedShape),
            ) {
                AnimatedContent(
                    currentMediaItem.invoke(),
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true)
                    },
                    contentKey = { it?.mediaId ?: "-1" },
                ) { currentMediaItem ->
                    AudioCover(
                        artwork = currentMediaItem?.mediaMetadata?.artwork(),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(Shapes.LargeCornerBasedShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickHighlight(onClick = onLyricsClick),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.Large))

        // 歌曲信息
        SongInfo(
            title = title,
            artist = artist,
            onArtistClick =
                if (artistName != null && !openingArtist) {
                    { _ ->
                        val mediaStoreId = currentMediaItem.invoke()?.mediaId?.toLongOrNull()
                        if (mediaStoreId != null) {
                            openingArtist = true
                            scope.launch {
                                try {
                                    artistRouteFor(artistUseCases.getSongCredits(mediaStoreId))?.let(
                                        onArtistClick,
                                    )
                                } finally {
                                    openingArtist = false
                                }
                            }
                        }
                    }
                } else {
                    null
                },
            modifier =
                Modifier.graphicsLayer {
                    val metaReveal = calculateFadeAlpha(progressProvider(), META_REVEAL_THRESHOLD)
                    alpha = metaReveal
                    translationY = (1f - metaReveal) * 24f
                },
        )

        Spacer(modifier = Modifier.height(Spacing.ExtraSmall))

        // 点击迷你歌词，切换到全屏歌词。
        MiniLyric(
            onClick = onLyricsClick,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val lyricReveal =
                            calculateFadeAlpha(progressProvider(), MINI_LYRIC_REVEAL_THRESHOLD)
                        alpha = lyricReveal
                        translationY = (1f - lyricReveal) * 24f
                    },
        )

        val amplituda: Amplituda = koinInject<Amplituda>()

        // 缓存由模式切换层持有，歌词返回后不会重复提取波形。
        var ampState by remember { mutableStateOf(listOf<Int>()) }

        // 音频波形数据
        LaunchedEffect(currentMediaItem.invoke()?.mediaId, progressBarStyle) {
            if (progressBarStyle != ProgressBarStyle.TimeDomainWaveform) {
                ampState = emptyList()
                return@LaunchedEffect
            }
            val mediaId = currentMediaItem.invoke()?.mediaId ?: return@LaunchedEffect

            // 检查缓存
            if (amplitudeCache.containsKey(mediaId)) {
                ampState = amplitudeCache[mediaId] ?: emptyList()
                return@LaunchedEffect
            }
            launch(Dispatchers.IO) {
                val data = loadAmplitudeData(currentMediaItem.invoke(), amplituda, songUseCases)

                // 保存到缓存，最多保留3首歌曲的数据
                if (amplitudeCache.size >= 3) {
                    // 移除最旧的项
                    amplitudeCache.remove(amplitudeCache.keys.first())
                }
                amplitudeCache[mediaId] = data
                ampState = data
            }
        }
        Spacer(modifier = Modifier.height(Spacing.Small))
        // 固定音质标签区域高度，避免布局跳动。
        val qualityTags =
            buildList {
                if (audioQualityInfo.sampleRate > 0) {
                    add("${audioQualityInfo.sampleRate / 1000}kHz")
                }
                if (audioQualityInfo.bitRate > 0) {
                    add("${audioQualityInfo.bitRate / 1000}kbps")
                }
                if (audioQualityInfo.isLossless) {
                    add(stringResource(R.string.lossless))
                }
                if (audioQualityInfo.bitRate >= 320000 && !audioQualityInfo.isLossless) {
                    add(stringResource(R.string.high_quality))
                }
            }
        Box(
            modifier =
                Modifier
                    .graphicsLayer {
                        val tagsReveal =
                            calculateFadeAlpha(progressProvider(), TAGS_REVEAL_THRESHOLD)
                        alpha = tagsReveal
                        translationY = (1f - tagsReveal) * 24f
                    },
            contentAlignment = Alignment.Center,
        ) {
            if (qualityTags.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier
                            .padding(horizontal = Spacing.Medium, vertical = 5.dp)
                            .animateContentSize(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    qualityTags.forEachIndexed { index, tag ->
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.surface,
                            modifier =
                                Modifier
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                        shape = Shapes.SmallCornerBasedShape,
                                    ).padding(horizontal = Spacing.Small, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(Spacing.Medium))
        // 进度条（位置读取下沉到该子组件，避免每秒重组整个 PlayerPage）
        SeekBarSection(
            seekPositionProvider = seekPositionProvider,
            realPositionProvider = realPositionProvider,
            duration = duration,
            amplitudes = ampState,
            progressBarStyle = progressBarStyle,
            playerViewModel = playerViewModel,
            isPlaying = isPlaying,
            isAppInForeground = isAppInForeground,
            animationsEnabled = animationsEnabled,
            isSeekingState = isSeekingState,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            progressProvider = progressProvider,
        )
        Spacer(modifier = Modifier.height(Spacing.Large))
        val transportIsPlaying by playerViewModel.transportIsPlaying.collectAsStateWithLifecycle()
        TransportControls(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val controlsReveal =
                            calculateFadeAlpha(progressProvider(), PLAYER_CONTROLS_REVEAL_THRESHOLD)
                        alpha = controlsReveal
                        translationY = (1f - controlsReveal) * 24f
                    },
            isPlaying = transportIsPlaying,
            playAnimations = animationsEnabled && isAppInForeground,
            onPlayPauseClick = onPlayPauseClick,
            onPreviousClick = onPreviousClick,
            onNextClick = onNextClick,
        )
        Spacer(modifier = Modifier.height(Spacing.Medium))
        SecondaryActions(
            modifier = Modifier.fillMaxWidth(),
            playMode = playMode,
            mediaId = currentMediaItem.invoke()?.mediaId,
            isLike = isLike,
            playAnimations = animationsEnabled && isAppInForeground,
            sleepTimer = sleepTimer,
            onPlayModeClick = onPlayModeClick,
            onFavoriteClick = onFavoriteClick,
            onSleepTimerClick = onSleepTimerClick,
            onPlaylistClick = onPlaylistClick,
        )
    }
}

// 界面子组件

/** 独立进度条，局部读取播放位置。 */
@Composable
private fun SeekBarSection(
    seekPositionProvider: () -> Float,
    realPositionProvider: () -> Float,
    duration: Long,
    amplitudes: List<Int>,
    progressBarStyle: ProgressBarStyle,
    playerViewModel: PlayerViewModel,
    isPlaying: Boolean,
    isAppInForeground: Boolean,
    animationsEnabled: Boolean,
    isSeekingState: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val seekPosition = seekPositionProvider()
    val realPosition = realPositionProvider()
    // FFT 插值计算随下方 collectAsStateWithLifecycle 收集自动启停，无需手动订阅/解绑
    val useDynamicWaveform =
        progressBarStyle == ProgressBarStyle.DynamicWaveform &&
            isAppInForeground &&
            animationsEnabled
    // 保存已绘制的画面；播放片段变化由插值器平滑处理，不直接重建成空白。
    val fftDataHolder = remember { FftDrawDataHolder() }
    Column(
        modifier =
            modifier.graphicsLayer {
                val seekbarReveal =
                    calculateFadeAlpha(progressProvider(), SEEKBAR_REVEAL_THRESHOLD)
                alpha = seekbarReveal
                translationY = (1f - seekbarReveal) * 24f
            },
    ) {
        val sliderProgress = if (duration > 0) (seekPosition / duration).coerceIn(0f, 1f) else 0f
        when (progressBarStyle) {
            ProgressBarStyle.DynamicWaveform -> {
                val fftDrawData =
                    if (useDynamicWaveform) {
                        val drawData by playerViewModel.fftDrawData.collectAsStateWithLifecycle()
                        SideEffect { fftDataHolder.data = drawData }
                        drawData
                    } else {
                        fftDataHolder.data
                    }
                AudioDynamicWaveSlider(
                    progress = sliderProgress,
                    fftAmplitudes = fftDrawData,
                    onProgressChange = {
                        onValueChange.invoke(it)
                    },
                    onProgressChangeFinished = {
                        onValueChangeFinished.invoke()
                    },
                    waveformBrush = SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest),
                    progressBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                )
            }

            ProgressBarStyle.TimeDomainWaveform -> {
                AudioWaveSlider(
                    progress = sliderProgress,
                    amplitudes = amplitudes,
                    onProgressChange = {
                        onValueChange.invoke(it)
                    },
                    onProgressChangeFinished = {
                        onValueChangeFinished.invoke()
                    },
                    waveformBrush = SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest),
                    progressBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                )
            }

            ProgressBarStyle.GlowParticles -> {
                GlowParticleSeekBar(
                    progress = sliderProgress,
                    onProgressChange = onValueChange,
                    onProgressChangeFinished = onValueChangeFinished,
                    animationsEnabled = isPlaying && isAppInForeground && animationsEnabled && !LocalReducedMotion.current,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(Spacing.Small))
        // 时间使用等宽数字，避免跳动。
        val timeStyle =
            MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = "tnum",
            )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
            ) {
                Text(
                    text = formatTime(realPosition.toLong()),
                    style = timeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                // 滑动到的地方
                AnimatedVisibility(
                    visible = isSeekingState,
                ) {
                    Text(
                        modifier =
                            Modifier
                                .background(
                                    MaterialTheme.colorScheme.inversePrimary,
                                    shape = Shapes.SmallCornerBasedShape,
                                ).padding(vertical = 4.dp, horizontal = 8.dp),
                        text = formatTime(seekPosition.toLong()),
                        style = timeStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(
                text = formatTime(duration),
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(vertical = 4.dp),
            )
        }
    }
}

// 播放器控制组件

/** 歌曲信息 */
@Composable
private fun SongInfo(
    title: String,
    artist: String,
    onArtistClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            title,
            transitionSpec = {
                materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true)
            },
            contentKey = { it },
        ) { title ->
            Text(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .basicMarquee(),
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
        AnimatedContent(
            artist,
            contentKey = { it },
            transitionSpec = {
                materialSharedAxisYIn(true) togetherWith materialSharedAxisYOut(true)
            },
        ) { artist ->
            Text(
                text = artist,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickHighlight(
                            enabled = onArtistClick != null,
                            onClickLabel = stringResource(R.string.view_artist),
                            role = Role.Button,
                            onClick = { onArtistClick?.invoke(artist) },
                        ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 播放模式按钮过渡 */
private fun controlIconTransform() = Nav3Transitions.rocket()

/** 主播放控制：上一曲、播放/暂停、下一曲。 */
@Composable
internal fun TransportControls(
    modifier: Modifier,
    isPlaying: Boolean,
    playAnimations: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
) {
    val config = LocalLiquidGlassConfig.current
    val motionEnabled = playAnimations && !LocalReducedMotion.current
    val playPauseLabel = stringResource(if (isPlaying) R.string.pause else R.string.play)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            TrackSkipButton(
                previous = true,
                motionEnabled = motionEnabled,
                onClick = onPreviousClick,
            )
            val playInteraction = remember { MutableInteractionSource() }
            val playPressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (motionEnabled && playPressed) 0.92f else 1f,
                animationSpec =
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = 1100f,
                    ),
                label = "playPressScale",
            )
            IconButton(
                onClick = onPlayPauseClick,
                interactionSource = playInteraction,
                modifier =
                    Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .semantics { contentDescription = playPauseLabel },
            ) {
                Box(
                    modifier =
                        Modifier.graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        },
                ) {
                    PlayPauseIcon(
                        isPlaying = isPlaying,
                        motionEnabled = motionEnabled,
                        tint = if (config.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            TrackSkipButton(
                previous = false,
                motionEnabled = motionEnabled,
                onClick = onNextClick,
            )
        }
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
        modifier = Modifier.size(52.dp).semantics { contentDescription = label },
        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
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
        Icon(imageVector = fallbackIcon, contentDescription = null, tint = tint, modifier = Modifier.size(44.dp))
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
        modifier = Modifier.size(44.dp),
    )
}

/** 播放辅助操作：收藏、睡眠定时、播放模式和播放队列。 */
@Composable
private fun SecondaryActions(
    modifier: Modifier,
    playMode: PlayMode,
    mediaId: String?,
    isLike: Boolean?,
    playAnimations: Boolean,
    sleepTimer: SleepTimerState?,
    onPlayModeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onPlaylistClick: () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavoriteButton(
            mediaId = mediaId,
            isLike = isLike,
            playAnimations = playAnimations,
            onClick = onFavoriteClick,
        )
        IconButton(
            shape = Shapes.SmallCornerBasedShape,
            onClick = onSleepTimerClick,
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor =
                        if (sleepTimer != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                ),
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = stringResource(R.string.settings_sleep_timer),
                tint = LocalContentColor.current,
            )
        }
        IconButton(
            shape = Shapes.SmallCornerBasedShape,
            onClick = onPlayModeClick,
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
        ) {
            AnimatedContent(
                targetState = playMode,
                transitionSpec = { controlIconTransform() },
                label = "playModeIcon",
            ) { mode ->
                Icon(
                    imageVector =
                        when (mode) {
                            PlayMode.LOOP -> Icons.Rounded.Repeat
                            PlayMode.LIST -> Icons.Rounded.RepeatOne
                            PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
                        },
                    contentDescription = stringResource(R.string.play_mode),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        IconButton(
            shape = Shapes.SmallCornerBasedShape,
            onClick = onPlaylistClick,
            colors =
                IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    containerColor = Color.Transparent,
                ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Default.PlaylistPlay,
                contentDescription = stringResource(R.string.queue),
                tint = LocalContentColor.current,
                modifier = Modifier.size(26.dp),
            )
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
            Modifier.semantics {
                contentDescription = label
                selected = liked
            },
        shape = Shapes.SmallCornerBasedShape,
        onClick = onClick,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = if (liked) Color(0xffcf1322) else MaterialTheme.colorScheme.onSurface,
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
 * @param threshold 开始淡入的阈值
 * @return 透明度值 (0-1)
 */
private fun calculateFadeAlpha(
    progress: Float,
    threshold: Float,
): Float =
    if (progress < threshold) {
        0f
    } else {
        ((progress - threshold) / (1f - threshold)).coerceIn(0f, 1f)
    }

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
