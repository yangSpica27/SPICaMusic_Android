package me.spica27.spicamusic.ui.home.player_bar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeLayoutState
import androidx.compose.ui.layout.SubcomposeSlotReusePolicy
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.BottomBarLayout
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.Spacing
import kotlin.math.roundToInt

private const val MiniPlayerFadeEnd = 0.3f
private const val NavigationFadeEnd = 0.5f

private enum class PlayerLayoutSlot { MiniPlayer, Navigation, Page, Player, Overlay }

/** 尺寸不纳入状态观察，拖拽仅更新布局和绘制。 */
private class PlayerLayoutMeasurements {
    var height = 0
    var miniPlayerHeight = 0
    var navigationHeight = 0
    val travel: Float get() = (height - miniPlayerHeight - navigationHeight).coerceAtLeast(0).toFloat()
}

/** 将全屏播放器裁剪为随进度扩展的卡片。 */
private class PlayerRevealShape(
    private val height: Float,
    private val radius: Float,
    private val bottomRadius: Float,
    private val leftInset: Float,
    private val rightInset: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Rounded(
            RoundRect(
                left = leftInset,
                top = 0f,
                right = size.width - rightInset,
                bottom = height.coerceIn(0f, size.height),
                topLeftCornerRadius = CornerRadius(radius),
                topRightCornerRadius = CornerRadius(radius),
                bottomLeftCornerRadius = CornerRadius(bottomRadius),
                bottomRightCornerRadius = CornerRadius(bottomRadius),
            ),
        )
}

/** 复用迷你播放条，随展开进度移动并渐隐。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomePlayerScaffold(
    playerAvailable: Boolean,
    sheetState: PlayerSheetState,
    coverTransition: PlayerCoverTransition,
    navigationBar: @Composable () -> Unit,
    miniPlayer: @Composable (dragModifier: Modifier) -> Unit,
    fullScreenPlayer: @Composable (progress: () -> Float, dragModifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onMiniPlayerDragStart: () -> Unit = {},
    layout: BottomBarLayout = BottomBarLayout.Traditional,
    content: @Composable (PaddingValues) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val keyboardVisible = WindowInsets.isImeVisible
    val colors = MaterialTheme.colorScheme
    val appearance = BottomBarAppearance.forLayout(layout)
    val collapsedPlayerColor = appearance.miniPlayerContainerColor(colors)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeDrawing
    val horizontalMargin = with(density) { appearance.horizontalMargin.toPx() }
    val leftInset = if (appearance.isFloating) horizontalMargin + safeInsets.getLeft(density, layoutDirection) else 0f
    val rightInset = if (appearance.isFloating) horizontalMargin + safeInsets.getRight(density, layoutDirection) else 0f
    val miniPlayerGap = with(density) { appearance.gap.toPx() }
    val measurements = remember { PlayerLayoutMeasurements() }
    val layoutState = remember { SubcomposeLayoutState(SubcomposeSlotReusePolicy(1)) }
    val progress = remember(sheetState) { { sheetState.progress } }
    val sheetVisible = sheetState.isVisible
    val dragState = rememberDraggableState { sheetState.dragBy(it, measurements.travel) }
    val distanceThreshold = with(density) { 56.dp.toPx() }
    val velocityThreshold = with(density) { 700.dp.toPx() }
    val dragModifier =
        Modifier.draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            enabled = active && playerAvailable,
            onDragStarted = {
                if (!sheetState.isVisible) onMiniPlayerDragStart()
                sheetState.beginDrag()
            },
            onDragStopped = { velocity ->
                sheetState.settle(velocity, measurements.travel, distanceThreshold, velocityThreshold, reducedMotion)
            },
        )
    val enter =
        if (reducedMotion) {
            fadeIn(snap())
        } else {
            fadeIn(tween(180, easing = EaseOutEmphasized)) +
                expandVertically(tween(220, easing = EaseOutEmphasized), expandFrom = Alignment.Bottom)
        }
    val exit =
        if (reducedMotion) {
            fadeOut(snap())
        } else {
            fadeOut(tween(140, easing = EaseOutEmphasized)) +
                shrinkVertically(tween(180, easing = EaseOutEmphasized), shrinkTowards = Alignment.Bottom)
        }
    val hiddenSemantics = if (sheetVisible) Modifier.clearAndSetSemantics {} else Modifier

    LaunchedEffect(playerAvailable, reducedMotion) {
        if (!playerAvailable) sheetState.animateTo(false, reducedMotion)
    }
    // 播放器后注册，优先处理队列和歌词的返回操作。
    BackHandler(enabled = active && sheetVisible) { sheetState.animateTo(false, reducedMotion) }

    // 复用槽位内容，展开进度仅在布局和绘制阶段读取。
    val miniSlot: @Composable () -> Unit =
        remember(coverTransition, playerAvailable, keyboardVisible, miniPlayer, dragModifier, appearance, enter, exit, hiddenSemantics) {
            {
                Box(
                    hiddenSemantics.onPlaced { coverTransition.mini.slot = it }.graphicsLayer {
                        alpha = (1f - progress() / MiniPlayerFadeEnd).coerceIn(0f, 1f)
                    },
                ) {
                    AnimatedVisibility(visible = playerAvailable && !keyboardVisible, enter = enter, exit = exit) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (appearance.isFloating) {
                                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                    } else {
                                        Modifier
                                    },
                                ).padding(
                                    start = appearance.horizontalMargin,
                                    end = appearance.horizontalMargin,
                                    bottom = appearance.gap,
                                ),
                        ) {
                            DisposableEffect(coverTransition) {
                                onDispose { coverTransition.mini.bounds = null }
                            }
                            miniPlayer(dragModifier)
                        }
                    }
                }
            }
        }
    val navigationSlot: @Composable () -> Unit =
        remember(keyboardVisible, navigationBar, appearance, colors.surface, enter, exit, hiddenSemantics) {
            {
                Box(
                    hiddenSemantics.graphicsLayer {
                        val fraction = progress()
                        alpha = (1f - fraction / NavigationFadeEnd).coerceIn(0f, 1f)
                        translationY = size.height * fraction
                    },
                ) {
                    AnimatedVisibility(visible = !keyboardVisible, enter = enter, exit = exit) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(if (appearance.isFloating) Modifier else Modifier.background(colors.surface))
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                                ).padding(
                                    start = appearance.horizontalMargin,
                                    end = appearance.horizontalMargin,
                                    bottom = appearance.bottomMargin,
                                ),
                        ) { navigationBar() }
                    }
                }
            }
        }
    val playerSlot: @Composable () -> Unit =
        remember(
            sheetVisible,
            coverTransition,
            fullScreenPlayer,
            dragModifier,
            colors,
            appearance,
            collapsedPlayerColor,
            leftInset,
            rightInset,
            miniPlayerGap,
        ) {
            {
                Box(
                    if (sheetVisible) {
                        Modifier
                            .fillMaxSize()
                            .onPlaced { coverTransition.player.slot = it }
                            .graphicsLayer {
                                val fraction = progress()
                                val miniHeight = (measurements.miniPlayerHeight - miniPlayerGap).coerceAtLeast(0f)
                                val cardHeight = miniHeight + (size.height - miniHeight) * fraction
                                shape =
                                    PlayerRevealShape(
                                        cardHeight,
                                        appearance.revealTopRadius.toPx() * (1f - fraction),
                                        appearance.revealBottomRadius.toPx() * (1f - fraction),
                                        leftInset * (1f - fraction),
                                        rightInset * (1f - fraction),
                                    )
                                clip = true
                            }.drawBehind { drawRect(lerp(collapsedPlayerColor, colors.surface, progress())) }
                    } else {
                        Modifier
                    },
                ) {
                    if (sheetVisible) fullScreenPlayer(progress, dragModifier)
                }
            }
        }

    SubcomposeLayout(state = layoutState, modifier = modifier.fillMaxSize().imePadding().clipToBounds()) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val chromeConstraints = constraints.copy(minWidth = width, minHeight = 0)
        val mini = subcompose(PlayerLayoutSlot.MiniPlayer, miniSlot).single().measure(chromeConstraints)
        val navigation = subcompose(PlayerLayoutSlot.Navigation, navigationSlot).single().measure(chromeConstraints)
        measurements.height = height
        measurements.miniPlayerHeight = mini.height
        measurements.navigationHeight = navigation.height
        val bottomPadding = (mini.height + navigation.height).toDp()
        val padding = PaddingValues(bottom = bottomPadding)
        // 按底栏实测高度设置页面留白。
        val page =
            subcompose(PlayerLayoutSlot.Page) {
                Box(Modifier.fillMaxSize().consumeWindowInsets(padding)) {
                    Box(hiddenSemantics.fillMaxSize()) { content(padding) }
                    if (appearance.isFloating && bottomPadding > 0.dp) {
                        // 渐隐覆盖两栏之间的空隙，放在页面采样源之外，保留玻璃折射的细节。
                        val fade =
                            remember(colors.surface) {
                                Brush.verticalGradient(
                                    0f to colors.surface.copy(alpha = 0f),
                                    0.42f to colors.surface.copy(alpha = 0.88f),
                                    0.7f to colors.surface,
                                )
                            }
                        Spacer(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(bottomPadding + Spacing.Large)
                                .drawBehind { drawRect(fade, alpha = (1f - progress() / NavigationFadeEnd).coerceIn(0f, 1f)) },
                        )
                    }
                    if (sheetVisible) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = progress() * 0.18f }
                                .background(colors.scrim)
                                .clickable(interactionSource = null, indication = null) { sheetState.animateTo(false, reducedMotion) }
                                .clearAndSetSemantics {},
                        )
                    }
                }
            }.single().measure(Constraints.fixed(width, height))
        val player = subcompose(PlayerLayoutSlot.Player, playerSlot).single().measure(Constraints.fixed(width, height))
        val overlay =
            if (sheetVisible) {
                subcompose(PlayerLayoutSlot.Overlay) {
                    PlayerCoverTransitionOverlay(coverTransition, appearance.coverShape)
                }.single().measure(Constraints.fixed(width, height))
            } else {
                null
            }
        layout(width, height) {
            val fraction = progress()
            val top = (measurements.travel * (1f - fraction)).roundToInt()
            page.placeRelative(0, 0)
            navigation.placeRelative(0, height - navigation.height)
            // 透明后置于播放器下层，避免拦截触摸。
            if (fraction < MiniPlayerFadeEnd) {
                player.placeRelative(0, top)
                mini.placeRelative(0, top)
            } else {
                mini.placeRelative(0, top)
                player.placeRelative(0, top)
            }
            overlay?.place(0, top)
        }
    }
}

@Composable
internal fun PlayerSheetHandle(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.collapse)
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onCollapse)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
    }
}
