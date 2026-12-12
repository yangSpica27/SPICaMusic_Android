package me.spica27.spicamusic.ui.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SpringOverscrollMotionTest {
    @Test
    fun reversingAcrossEitherEdgeReturnsUnusedTravel() {
        for (direction in listOf(-1f, 1f)) {
            val motion = configuredMotion(fromStart = direction > 0f)
            assertEquals(30f * direction, motion.pull(30f * direction), 0.001f)
            assertEquals(-30f * direction, motion.unwind(-50f * direction), 0.001f)
            assertFalse(motion.hasOffset)
            assertEquals(0f, motion.offsetOf(4), 0f)
        }
    }

    @Test
    fun stretchingStaysWithinTheSharedRangeAndKeepsTheTailTogether() {
        val motion = configuredMotion(visibleGroups = 20)
        val used = motion.pull(2_000f)
        val offsetAtLimit = motion.sharedOffset
        assertTrue(used in 1f..1_999f)
        assertEquals(0f, motion.pull(100f), 0f)
        assertTrue(offsetAtLimit > 0f)
        assertEquals(offsetAtLimit, motion.sharedOffset, 0f)
        assertTrue(motion.offsetOf(11) > motion.offsetOf(10))
        assertEquals(motion.offsetOf(11), motion.offsetOf(12), 0f)
    }

    @Test
    fun followersLagAndAllGroupsSettle() {
        val motion = configuredMotion()
        motion.pull(128f)
        motion.release()
        repeat(15) { motion.advance(FRAME_NANOS) }
        assertTrue(motion.offsetOf(5) > motion.offsetOf(0) + 1f)
        repeat(180) { if (motion.hasOffset) motion.advance(FRAME_NANOS) }
        assertFalse(motion.hasOffset)
        assertEquals(0f, motion.sharedOffset, 0f)
        assertEquals(0f, motion.offsetOf(5), 0f)
    }

    @Test
    fun grabbingAReboundKeepsEveryGroupInPlace() {
        val motion = configuredMotion()
        motion.pull(80f)
        motion.release()
        repeat(4) { motion.advance(FRAME_NANOS) }
        val before = List(6, motion::offsetOf)
        motion.grab()
        assertEquals(before, List(6, motion::offsetOf))
        motion.pull(0.05f)
        for (rank in before.indices) {
            assertTrue(abs(motion.offsetOf(rank) - before[rank]) < 0.1f)
        }
    }

    @Test
    fun equalElapsedTimeProducesEqualMotionAt60And120Hz() {
        val at60Hz = configuredMotion()
        val at120Hz = configuredMotion()
        for (motion in listOf(at60Hz, at120Hz)) {
            motion.pull(80f)
            motion.release()
        }
        repeat(12) {
            at60Hz.advance(FRAME_NANOS * 2)
            at120Hz.advance(FRAME_NANOS)
            at120Hz.advance(FRAME_NANOS)
        }
        assertEquals(List(6, at60Hz::offsetOf), List(6, at120Hz::offsetOf))
    }

    private fun configuredMotion(
        visibleGroups: Int = 6,
        fromStart: Boolean = true,
    ): SpringOverscrollMotion =
        SpringOverscrollMotion(maxGroups = SpringOverscrollMotion.MAX_GROUPS).apply {
            configurePull(
                viewportExtent = 400,
                windowExtent = 800,
                visibleGroups = visibleGroups,
                fromStart = fromStart,
                horizontal = false,
            )
        }

    private companion object {
        const val FRAME_NANOS = 8_333_333L
    }
}
