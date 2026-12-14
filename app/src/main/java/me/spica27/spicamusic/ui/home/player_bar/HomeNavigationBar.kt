package me.spica27.spicamusic.ui.home.player_bar

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import me.spica27.spicamusic.common.entity.BottomBarLayout
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.glass.glassRimHighlightIntensity
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.roundToInt

private val IndicatorInset = 8.dp
private val GlassIndicatorOverhang = 2.dp

/** 两种布局共用导航交互，悬浮布局与迷你播放器共享页面玻璃背景。 */
@Composable
internal fun HomeNavigationBar(
    selectedPage: HomePage,
    onPageSelected: (HomePage) -> Unit,
    modifier: Modifier = Modifier,
    glassEnabled: Boolean = LocalLiquidGlassConfig.current.enabled,
    hazeState: HazeState? = null,
    layout: BottomBarLayout = BottomBarLayout.Traditional,
) {
    val appearance = BottomBarAppearance.forLayout(layout)
    val pages = HomePage.entries
    val scope = rememberCoroutineScope()
    val indicator = remember(scope) { GlassNavigationIndicatorState(selectedPage.ordinal, pages.size, scope) }
    val currentSelection by rememberUpdatedState(selectedPage)
    val onSelection by rememberUpdatedState(onPageSelected)
    val reducedMotion = LocalReducedMotion.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val selectedColor = appearance.accentColor(colors)
    val glassBackdrop =
        hazeState?.takeIf {
            glassEnabled && appearance.isFloating && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        }
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val tabWidth = bounds.width.toFloat() / pages.size
    val inset = with(density) { IndicatorInset.toPx() }
    val interacting = indicator.isInteracting && !reducedMotion
    val press =
        animateFloatAsState(
            targetValue = if (interacting) 1f else 0f,
            animationSpec =
                when {
                    reducedMotion -> snap()
                    interacting -> spring(dampingRatio = 0.85f, stiffness = 900f)
                    else -> tween(140)
                },
            label = "navigationPress",
        )
    val lensVisible by remember(glassBackdrop, reducedMotion, indicator, press) {
        derivedStateOf {
            glassBackdrop != null && !reducedMotion && (indicator.isInteracting || press.value > 0.001f)
        }
    }
    val lensBackdrop = glassBackdrop?.takeIf { lensVisible }

    LaunchedEffect(selectedPage, reducedMotion) { indicator.synchronize(selectedPage.ordinal, reducedMotion) }

    fun select(page: HomePage) {
        indicator.select(page.ordinal, reducedMotion)
        if (page != currentSelection) onSelection(page)
    }

    Box(
        modifier
            .fillMaxWidth()
            .selectableGroup()
            .onSizeChanged { bounds = it }
            .pointerInput(indicator, tabWidth, isLtr, reducedMotion) {
                if (tabWidth <= 0f) return@pointerInput
                val direction = if (isLtr) 1f else -1f

                fun tabPosition(x: Float): Float = (if (isLtr) x else size.width - x) / tabWidth - 0.5f

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    indicator.press(tabPosition(down.position.x).roundToInt(), reducedMotion)
                    try {
                        val dragStart =
                            awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                indicator.beginDrag(tabPosition(change.position.x), reducedMotion)
                                tracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                            }
                        if (dragStart != null) {
                            val completed =
                                horizontalDrag(dragStart.id) { change ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    indicator.dragBy(
                                        direction * change.positionChange().x / tabWidth,
                                        direction * tracker.calculateVelocity().x / tabWidth,
                                    )
                                    change.consume()
                                }
                            if (completed) select(pages[indicator.nearestIndex()])
                        }
                    } finally {
                        indicator.release(currentSelection.ordinal, reducedMotion)
                    }
                }
            },
    ) {
        // 底栏与标签作为透镜的采样源，指示器单独绘制，放大时可越出底栏形状。
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (lensBackdrop != null) {
                        Modifier.hazeSource(lensBackdrop, zIndex = 1f, key = NavigationBarLensSource)
                    } else {
                        Modifier
                    },
                ).playerBarSurface(
                    hazeState,
                    appearance.navigationContainerColor(colors),
                    glassEnabled && appearance.isFloating,
                    appearance.navigationShape,
                    appearance.isFloating,
                ),
        ) {
            pages.forEach { page ->
                val selected = page == selectedPage
                val color = if (selected) selectedColor else colors.onSurfaceVariant
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = appearance.navigationMinHeight)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = null,
                            indication = null,
                            onClick = { select(page) },
                        ).padding(horizontal = 8.dp, vertical = appearance.navigationVerticalPadding)
                        .then(
                            if (lensVisible) {
                                Modifier.graphicsLayer {
                                    val proximity = (1f - abs(indicator.position - page.ordinal)).coerceIn(0f, 1f)
                                    val scale = 1f + 0.06f * proximity * press.value.coerceIn(0f, 1f)
                                    scaleX = scale
                                    scaleY = scale
                                }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Icon(if (selected) page.selectedIcon else page.icon, null, Modifier.size(24.dp), tint = color)
                    Text(
                        stringResource(page.titleRes),
                        color = color,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (bounds.width > 0 && bounds.height > 0) {
            val shape = appearance.indicatorShape
            val lensWidth = (tabWidth - 2f * inset).coerceAtLeast(1f)
            val lensHeight = (bounds.height - 2f * inset).coerceAtLeast(1f)
            val overhang = with(density) { GlassIndicatorOverhang.toPx() }
            val glassIndicator = glassBackdrop != null
            val pressedHeightScale = if (glassIndicator) (bounds.height + 2f * overhang) / lensHeight else 1.045f
            val indicatorSurface =
                Modifier.background(colors.primary.copy(alpha = 0.09f), shape).then(
                    if (lensBackdrop != null) {
                        Modifier.navigationIndicatorGlass(lensBackdrop, shape, colors.primary, press)
                    } else {
                        Modifier
                    },
                )
            Box(
                Modifier
                    .size(with(density) { lensWidth.toDp() }, with(density) { lensHeight.toDp() })
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            val progress = press.value.coerceIn(0f, 1f)
                            val stretch = (abs(indicator.velocity) / 6f).coerceIn(0f, 1f) * progress
                            val widthScale =
                                if (glassIndicator) {
                                    1f + 0.12f * progress + 0.04f * stretch
                                } else {
                                    1f + 0.035f * progress + 0.025f * stretch
                                }
                            val heightScale = 1f + (pressedHeightScale - 1f) * progress - 0.02f * stretch
                            val edgeInset = inset / 2f
                            val outerInset = if (glassIndicator) edgeInset - (edgeInset + overhang) * progress else edgeInset
                            // 按放大后的边缘限制位移，让透镜能进入底栏留白。
                            val minX = outerInset + (widthScale - 1f) * placeable.width / 2f
                            val maxX = (bounds.width - placeable.width - minX).coerceAtLeast(minX)
                            val x = (indicator.position * tabWidth + inset).coerceIn(minX, maxX)
                            placeable.placeRelativeWithLayer(x.roundToInt(), inset.roundToInt()) {
                                scaleX = widthScale
                                scaleY = heightScale
                            }
                        }
                    }.then(indicatorSurface)
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun Modifier.navigationIndicatorGlass(
    backdrop: HazeState,
    shape: RoundedCornerShape,
    color: Color,
    press: State<Float>,
): Modifier {
    val rimIntensity = glassRimHighlightIntensity()
    val style =
        remember(shape, color, press, rimIntensity) {
            GlassStyle.clear.then {
                val progress = press.value.coerceIn(0f, 1f)
                shape(shape)
                optics {
                    copy(
                        refractionStrength = 0.8f * progress,
                        refractionDisplacement = 14.dp,
                        refractionProfile = RefractionProfile.Edge(14.dp),
                        blurRadius = OpticalSizeValue.Fixed(0.dp),
                        refractionDetailIntensity = 0f,
                    )
                }
                backgroundColor(Color.Transparent)
                tint(color.copy(alpha = 0.09f + 0.04f * progress))
                specularIntensity(0.7f * progress)
                rimHighlight(intensity = rimIntensity * progress, width = 1.dp, sides = 0f)
                ambientResponse(0.18f * progress)
                edgeShadow(Color.Black.copy(alpha = 0.12f * progress))
                lightPosition(Alignment.TopStart)
            }
        }
    return hazeGlass(input = HazeInput.Sources(backdrop), style = style, performanceMode = HazePerformanceMode.Quality)
}

@Preview(widthDp = 360)
@Composable
private fun HomeNavigationBarPreview() {
    var page by remember { mutableStateOf(HomePage.Music) }
    MaterialTheme { HomeNavigationBar(page, { page = it }) }
}
