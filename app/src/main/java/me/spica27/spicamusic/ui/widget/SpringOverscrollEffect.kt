package me.spica27.spicamusic.ui.widget

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import kotlin.math.abs

/** 为未设置列表项分组的滚动容器提供整体回弹。 */
internal object SpringOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = SpringOverscrollEffect(orientation = null)

    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = 0
}

@Composable
internal fun rememberSpringOverscroll(orientation: Orientation): OverscrollEffect? {
    val reducedMotion = LocalReducedMotion.current
    return remember(orientation, reducedMotion) {
        if (reducedMotion) null else SpringOverscrollEffect(orientation)
    }
}

@Composable
internal fun rememberSpringOverscroll(
    state: LazyListState,
    enabled: Boolean = true,
    allowStartPull: Boolean = true,
): SpringOverscrollEffect {
    val effect = remember(state) { SpringOverscrollEffect(Orientation.Vertical, ListSpringRows(state)) }
    val reducedMotion = LocalReducedMotion.current
    SideEffect { effect.updatePolicy(enabled && !reducedMotion, allowStartPull) }
    return effect
}

@Composable
internal fun rememberSpringOverscroll(state: LazyGridState): SpringOverscrollEffect {
    val effect = remember(state) { SpringOverscrollEffect(Orientation.Vertical, GridSpringRows(state)) }
    val reducedMotion = LocalReducedMotion.current
    SideEffect { effect.updatePolicy(enabled = !reducedMotion) }
    return effect
}

/** 将所在行组的越界位移应用到列表项根节点。 */
internal fun Modifier.springOverscrollItem(
    effect: SpringOverscrollEffect,
    key: Any,
): Modifier =
    graphicsLayer {
        translationY = effect.itemOffset(key)
    }

internal class SpringOverscrollEffect(
    private val orientation: Orientation?,
    private val rows: SpringOverscrollRows? = null,
) : OverscrollEffect {
    private val motion = SpringOverscrollMotion(if (rows == null) 0 else SpringOverscrollMotion.MAX_GROUPS)

    // 回弹数据保存在普通字段中，绘制层通过帧计数感知位移变化。
    private var frame by mutableIntStateOf(0)
    private var axis: Orientation? = null
    private var ranks: Map<Any, Int> = emptyMap()
    private var atStart = false
    private var enabled = true
    private var allowStartPull = true
    private var touching = false
    private var touchMoved = false
    private var releasedAxis: Orientation? = null
    private var rebound: Job? = null
    private var viewport = IntSize.Zero
    private var window = IntSize.Zero
    private var rtl = false

    override val isInProgress: Boolean
        get() {
            frame
            return motion.hasOffset
        }

    fun itemOffset(key: Any): Float {
        frame
        val rank = ranks[key]
        return if (rank == null) motion.sharedOffset else motion.offsetOf(rank)
    }

    override val node: Modifier.Node =
        object : Modifier.Node(), LayoutModifierNode, PointerInputModifierNode, CompositionLocalConsumerModifierNode {
            private var activePointer: PointerId? = null
            private var ignoreUntilUp = false

            override fun MeasureScope.measure(
                measurable: Measurable,
                constraints: Constraints,
            ): MeasureResult {
                val placeable = measurable.measure(constraints)
                viewport = IntSize(placeable.width, placeable.height)
                window = currentValueOf(LocalWindowInfo).containerSize
                rtl = layoutDirection == LayoutDirection.Rtl
                return layout(placeable.width, placeable.height) {
                    if (rows != null) {
                        placeable.place(0, 0)
                    } else {
                        placeable.placeWithLayer(0, 0) {
                            frame
                            translationX = if (axis == Orientation.Horizontal) motion.sharedOffset else 0f
                            translationY = if (axis == Orientation.Vertical) motion.sharedOffset else 0f
                        }
                    }
                }
            }

            override fun onPointerEvent(
                pointerEvent: PointerEvent,
                pass: PointerEventPass,
                bounds: IntSize,
            ) {
                if (pass != PointerEventPass.Initial) return
                val changes = pointerEvent.changes
                val pressed = changes.count { it.pressed }
                if (!enabled) {
                    activePointer = null
                    ignoreUntilUp = pressed != 0
                    return
                }
                if (ignoreUntilUp) {
                    if (pressed == 0) ignoreUntilUp = false
                    return
                }
                if (pressed > 1) {
                    endTouch(cancelled = true)
                    activePointer = null
                    ignoreUntilUp = true
                    return
                }
                val pointer = activePointer
                if (pointer == null) {
                    val down =
                        changes.firstOrNull {
                            it.type == PointerType.Touch && it.changedToDownIgnoreConsumed()
                        } ?: return
                    activePointer = down.id
                    beginTouch()
                } else if (changes.none { it.id == pointer && it.pressed }) {
                    activePointer = null
                    endTouch()
                }
            }

            override fun onCancelPointerInput() {
                activePointer = null
                ignoreUntilUp = false
                endTouch(cancelled = true)
            }

            override fun onReset() = resetNode()

            override fun onDetach() = resetNode()

            private fun resetNode() {
                activePointer = null
                ignoreUntilUp = false
                touching = false
                releasedAxis = null
                clearMotion()
            }
        }

    fun updatePolicy(
        enabled: Boolean,
        allowStartPull: Boolean = true,
    ) {
        this.enabled = enabled
        this.allowStartPull = allowStartPull
        if (!enabled) {
            touching = false
            releasedAxis = null
            clearMotion()
        } else if (atStart && !allowStartPull && motion.hasOffset) {
            clearMotion()
        }
    }

    private fun beginTouch() {
        touching = true
        touchMoved = false
        releasedAxis = null
        rebound?.cancel()
        rebound = null
        motion.grab()
    }

    private fun endTouch(cancelled: Boolean = false) {
        if (!touching) return
        touching = false
        releasedAxis = axis.takeIf { !cancelled && touchMoved && motion.hasPull }
        motion.release()
        if (!motion.hasOffset || !node.isAttached) return
        rebound =
            node.coroutineScope.launch {
                var previous = withFrameNanos { it }
                while (motion.hasOffset) {
                    val now = withFrameNanos { it }
                    if (motion.advance(now - previous)) frame++
                    previous = now
                }
                axis = null
                ranks = emptyMap()
                releasedAxis = null
            }
    }

    private fun clearMotion() {
        rebound?.cancel()
        rebound = null
        val hadOffset = motion.hasOffset
        motion.reset()
        axis = null
        ranks = emptyMap()
        if (hadOffset) frame++
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source != NestedScrollSource.UserInput || !enabled || !touching) {
            if (source == NestedScrollSource.UserInput) releasedAxis = null
            return performScroll(delta)
        }
        if (motion.hasOffset && rows?.canScrollTowards(atStart) == true) clearMotion()

        val scrollAxis = axis ?: orientation ?: if (abs(delta.x) > abs(delta.y)) Orientation.Horizontal else Orientation.Vertical
        val reversed = motion.unwind(delta.along(scrollAxis))
        if (reversed != 0f) {
            touchMoved = true
            if (!motion.hasOffset) {
                axis = null
                ranks = emptyMap()
            }
            frame++
        }
        val undoOffset = scrollAxis.toOffset(reversed)
        val available = delta - undoOffset
        val scrolled = performScroll(available)
        val remaining = (available - scrolled).along(scrollAxis)
        if (abs(remaining) < 0.01f) return undoOffset + scrolled

        val reverseLayout = (rows?.reverseLayout == true) != (scrollAxis == Orientation.Horizontal && rtl)
        val start = (remaining > 0f) != reverseLayout
        if ((start && !allowStartPull) || rows?.canScrollTowards(start) == true) return undoOffset + scrolled

        if (!motion.hasOffset) {
            val horizontal = scrollAxis == Orientation.Horizontal
            val viewportExtent = if (horizontal) viewport.width else viewport.height
            if (viewportExtent <= 0) return undoOffset + scrolled
            val windowExtent = if (horizontal) window.width else window.height
            axis = scrollAxis
            atStart = start
            ranks = rows?.ranksFrom(start).orEmpty()
            motion.configurePull(
                viewportExtent = viewportExtent,
                windowExtent = if (windowExtent > 0) windowExtent else viewportExtent,
                visibleGroups = (ranks.values.maxOrNull() ?: -1) + 1,
                fromStart = start,
                horizontal = horizontal,
            )
        }
        val pulled = motion.pull(remaining)
        if (pulled != 0f) {
            touchMoved = true
            frame++
        }
        return undoOffset + scrolled + scrollAxis.toOffset(pulled)
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        val settledAxis = releasedAxis
        releasedAxis = null
        val actual =
            when (settledAxis) {
                Orientation.Vertical -> Velocity(velocity.x, 0f)
                Orientation.Horizontal -> Velocity(0f, velocity.y)
                null -> velocity
            }
        performFling(actual)
    }

    private fun Offset.along(axis: Orientation): Float = if (axis == Orientation.Vertical) y else x

    private fun Orientation.toOffset(amount: Float): Offset = if (this == Orientation.Vertical) Offset(0f, amount) else Offset(amount, 0f)
}

internal interface SpringOverscrollRows {
    val scrollable: ScrollableState
    val reverseLayout: Boolean

    fun canScrollTowards(start: Boolean): Boolean = if (start) scrollable.canScrollBackward else scrollable.canScrollForward

    fun ranksFrom(start: Boolean): Map<Any, Int>
}

private class ListSpringRows(
    private val state: LazyListState,
) : SpringOverscrollRows {
    override val scrollable get() = state
    override val reverseLayout get() = state.layoutInfo.reverseLayout

    override fun ranksFrom(start: Boolean): Map<Any, Int> {
        val visible = state.layoutInfo.visibleItemsInfo
        val ordered = if (start) visible.sortedBy { it.index } else visible.sortedByDescending { it.index }
        return buildMap {
            ordered.forEachIndexed { rank, item -> put(item.key, rank) }
        }
    }
}

private class GridSpringRows(
    private val state: LazyGridState,
) : SpringOverscrollRows {
    override val scrollable get() = state
    override val reverseLayout get() = state.layoutInfo.reverseLayout

    override fun ranksFrom(start: Boolean): Map<Any, Int> {
        val byRow =
            state.layoutInfo.visibleItemsInfo
                .filter { it.row >= 0 }
                .groupBy { it.row }
        val ordered = if (start) byRow.keys.sorted() else byRow.keys.sortedDescending()
        return buildMap {
            ordered.forEachIndexed { rank, row ->
                byRow.getValue(row).forEach { put(it.key, rank) }
            }
        }
    }
}
