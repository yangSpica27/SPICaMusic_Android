package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 页面选中值由调用方持有；这里仅管理指示器的连续位置与短暂交互。 */
@Stable
internal class GlassNavigationIndicatorState(
    initialIndex: Int,
    private val tabCount: Int,
    private val scope: CoroutineScope,
) {
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var velocity by mutableFloatStateOf(0f)
        private set
    var isPressed by mutableStateOf(false)
        private set
    var isDragging by mutableStateOf(false)
        private set
    var isSettling by mutableStateOf(false)
        private set

    val isInteracting: Boolean
        get() = isPressed || isDragging

    private val motion = Animatable(initialIndex.toFloat())
    private var motionJob: Job? = null
    private var targetIndex = initialIndex
    private var pressedSelection: Int? = null
    private var dragPosition = initialIndex.toFloat()
    private var dragStartPosition = initialIndex.toFloat()
    private var dragFollowProgress = 1f

    fun press(
        index: Int,
        reducedMotion: Boolean,
    ) {
        isPressed = true
        pressedSelection = null
        if (!reducedMotion) animateTo(index, reducedMotion = false)
    }

    fun select(
        index: Int,
        reducedMotion: Boolean,
    ) {
        if (isPressed) pressedSelection = index
        animateTo(index, reducedMotion)
    }

    fun release(
        selectedIndex: Int,
        reducedMotion: Boolean,
    ) {
        val index = pressedSelection ?: selectedIndex
        pressedSelection = null
        isPressed = false
        animateTo(index, reducedMotion)
    }

    fun beginDrag(
        startPosition: Float,
        reducedMotion: Boolean,
    ) {
        motionJob?.cancel()
        isSettling = false
        isDragging = true
        dragStartPosition = position
        dragPosition = startPosition
        velocity = 0f

        val targetPosition = resistedDragPosition()
        if (reducedMotion || abs(targetPosition - position) < 0.002f) {
            dragFollowProgress = 1f
            position = targetPosition
            return
        }

        // 按压预览可能仍在移动，从当前显示的位置渐进接入实时拖动目标。
        dragFollowProgress = 0f
        motionJob =
            scope.launch {
                motion.snapTo(0f)
                motion.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 1f, stiffness = 700f, visibilityThreshold = 0.002f),
                ) {
                    dragFollowProgress = value
                    updateDragPosition()
                }
                dragFollowProgress = 1f
                updateDragPosition()
            }
    }

    fun dragBy(
        delta: Float,
        dragVelocity: Float,
    ) {
        dragPosition += delta
        velocity = dragVelocity.coerceIn(-6f, 6f)
        updateDragPosition()
    }

    private fun updateDragPosition() {
        position = dragStartPosition + (resistedDragPosition() - dragStartPosition) * dragFollowProgress
    }

    private fun resistedDragPosition(): Float {
        val lastIndex = (tabCount - 1).toFloat()
        val edge = dragPosition.coerceIn(0f, lastIndex)
        val excess = dragPosition - edge
        // 手指可以越过首尾，阻力逐渐增大；仅最终页面索引受标签范围限制。
        return edge + excess / (1f + abs(excess) / 0.3f)
    }

    fun nearestIndex(): Int = (if (isDragging) dragPosition else position).roundToInt().coerceIn(0, tabCount - 1)

    fun synchronize(
        index: Int,
        reducedMotion: Boolean,
    ) {
        if (!isInteracting) animateTo(index, reducedMotion)
    }

    private fun animateTo(
        index: Int,
        reducedMotion: Boolean,
    ) {
        val target = index.coerceIn(0, tabCount - 1)
        if (!reducedMotion && !isDragging && targetIndex == target && isSettling) return
        if (!isDragging && !isSettling && abs(position - target) < 0.001f) return

        motionJob?.cancel()
        targetIndex = target
        isDragging = false
        if (reducedMotion) {
            position = target.toFloat()
            velocity = 0f
            isSettling = false
            return
        }

        isSettling = true
        val initialVelocity = velocity
        motionJob =
            scope.launch {
                motion.snapTo(position)
                motion.animateTo(
                    targetValue = target.toFloat(),
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f, visibilityThreshold = 0.002f),
                    initialVelocity = initialVelocity,
                ) {
                    position = value
                    this@GlassNavigationIndicatorState.velocity = velocity
                }
                position = target.toFloat()
                velocity = 0f
                isSettling = false
            }
    }
}
