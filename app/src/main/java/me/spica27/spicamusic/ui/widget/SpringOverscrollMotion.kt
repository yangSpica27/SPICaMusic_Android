package me.spica27.spicamusic.ui.widget

import androidx.compose.animation.core.FloatSpringSpec
import kotlin.math.abs
import kotlin.math.expm1
import kotlin.math.ln1p
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

/** 分开记录手势位移与显示偏移，反向拖动消除越界后可把剩余位移交还给滚动容器。 */
internal class SpringOverscrollMotion(
    maxGroups: Int,
) {
    private val position = FloatArray(maxGroups + 1)
    private val velocity = FloatArray(position.size)
    private val grabbed = FloatArray(position.size)
    private val chainSpring = origamiSpring(tension = 150f, friction = 10f)
    private val verticalSpring = origamiSpring(tension = 16f * 2.15f, friction = 12.19f)
    private val horizontalSpring = origamiSpring(tension = 16f * 3.2f, friction = 12.19f)

    private var sharedSpring = verticalSpring
    private var sharedRange = 0f
    private var chainRange = 0f
    private var groupCount = 0
    private var extraStep = 0
    private var grabbedTravel = 0f
    private var travel = 0f
    private var timeRemainder = 0L

    val sharedOffset: Float get() = position[0]
    val hasPull: Boolean get() = travel != 0f
    var hasOffset: Boolean = false
        private set

    fun offsetOf(rank: Int): Float =
        sharedOffset +
            if (groupCount == 0) 0f else position[1 + rank.coerceIn(0, groupCount - 1)]

    fun configurePull(
        viewportExtent: Int,
        windowExtent: Int,
        visibleGroups: Int,
        fromStart: Boolean,
        horizontal: Boolean,
    ) {
        sharedSpring = if (horizontal) horizontalSpring else verticalSpring
        sharedRange = windowExtent * SHARED_RANGE_FRACTION
        chainRange = viewportExtent * CHAIN_RANGE_MULTIPLE
        groupCount = visibleGroups.coerceIn(0, position.lastIndex)
        extraStep = if (fromStart) 0 else 1
    }

    fun grab() {
        if (sharedRange <= 0f || !hasOffset) return
        velocity.fill(0f)
        timeRemainder = 0L
        val fraction = (abs(sharedOffset) / sharedRange).coerceAtMost(MAX_FRACTION)
        travel = -ln1p(-fraction) * sharedRange / SHARED_DRAG_GAIN * sharedOffset.sign
        grabbedTravel = travel
        position.copyInto(grabbed)
    }

    fun pull(delta: Float): Float {
        if (delta == 0f || sharedRange <= 0f || (travel != 0f && delta * travel < 0f)) return 0f
        val maxTravel = MAX_PULL * sharedRange / SHARED_DRAG_GAIN
        val before = travel
        setTravel((travel + delta).coerceIn(-maxTravel, maxTravel))
        return travel - before
    }

    fun unwind(delta: Float): Float {
        if (delta * travel >= 0f) return 0f
        val used = if (travel > 0f) delta.coerceAtLeast(-travel) else delta.coerceAtMost(-travel)
        setTravel(travel + used)
        return used
    }

    private fun setTravel(value: Float) {
        travel = value
        if (value == 0f) {
            reset()
            return
        }
        // 根据累计位移计算阻力，使显示偏移与触摸事件频率无关。
        position[0] = -sharedRange * expm1(-abs(value) * SHARED_DRAG_GAIN / sharedRange) * value.sign
        if (groupCount == 0) {
            hasOffset = true
            return
        }
        val chainDistance = chainRange * tanh(value / chainRange)
        val grabbedDistance = chainRange * tanh(grabbedTravel / chainRange)
        // 接住回弹时保留各组当前位置，再逐渐过渡到新拖动的偏移。
        val anchorWeight =
            if (grabbedTravel != 0f && abs(value) <= abs(grabbedTravel)) {
                abs(value / grabbedTravel)
            } else {
                (1f - abs(value - grabbedTravel) / sharedRange).coerceIn(0f, 1f)
            }
        for (i in 1..groupCount) {
            val weight = (i + extraStep) * CHAIN_STEP_FRACTION
            position[i] = chainDistance * weight + (grabbed[i] - grabbedDistance * weight) * anchorWeight
        }
        hasOffset = true
    }

    fun release() {
        travel = 0f
        grabbedTravel = 0f
        grabbed.fill(0f)
        timeRemainder = 0L
    }

    fun advance(deltaNanos: Long): Boolean {
        timeRemainder += deltaNanos.coerceIn(0, MAX_FRAME_NANOS)
        var stepped = false
        while (timeRemainder >= STEP_NANOS) {
            timeRemainder -= STEP_NANOS
            stepped = true
            // 从尾部更新，使每组读取前一组在上一步的位置。
            for (i in groupCount downTo 0) {
                val target = if (i <= 1) 0f else position[i - 1]
                val spring = if (i == 0) sharedSpring else chainSpring
                val current = position[i]
                val speed = velocity[i]
                position[i] = spring.getValueFromNanos(STEP_NANOS, current, target, speed)
                velocity[i] = spring.getVelocityFromNanos(STEP_NANOS, current, target, speed)
            }
        }
        if (stepped && position.all { abs(it) < REST_DISTANCE } && velocity.all { abs(it) < REST_SPEED }) {
            reset()
        }
        return stepped
    }

    fun reset() {
        position.fill(0f)
        velocity.fill(0f)
        grabbed.fill(0f)
        travel = 0f
        grabbedTravel = 0f
        timeRemainder = 0L
        hasOffset = false
    }

    companion object {
        const val MAX_GROUPS = 12
        private const val SHARED_DRAG_GAIN = 0.33f
        private const val SHARED_RANGE_FRACTION = 0.18f
        private const val CHAIN_RANGE_MULTIPLE = 2f
        private const val CHAIN_STEP_FRACTION = 0.06f
        private const val MAX_PULL = 2.5f
        private val MAX_FRACTION = -expm1(-MAX_PULL)
        private const val STEP_NANOS = 8_000_000L
        private const val MAX_FRAME_NANOS = 33_333_333L
        private const val REST_DISTANCE = 0.1f
        private const val REST_SPEED = 0.1f

        private fun origamiSpring(
            tension: Float,
            friction: Float,
        ): FloatSpringSpec {
            val stiffness = (tension - 30f) * 3.62f + 194f
            val damping = (friction - 8f) * 3f + 25f
            return FloatSpringSpec(dampingRatio = damping / (2f * sqrt(stiffness)), stiffness = stiffness)
        }
    }
}
