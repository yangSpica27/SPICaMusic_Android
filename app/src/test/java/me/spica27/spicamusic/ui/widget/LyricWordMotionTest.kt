package me.spica27.spicamusic.ui.widget

import androidx.compose.ui.geometry.Rect
import me.spica27.spicamusic.common.entity.LyricItem.WordsLyric.WordWithTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricWordMotionTest {
    @Test
    fun overlappingLiftsEaseInAndSettleWithoutMovingTheSweepTime() {
        val words = listOf(word(100, 400), word(400, 700))
        val first = WordLift(words, 0)
        val second = WordLift(words, 1)
        assertEquals(0f, first.progressAt(100))
        assertEquals(0f, second.progressAt(370))
        assertTrue(first.progressAt(400) < 1f)
        assertTrue(second.progressAt(400) > 0f)
        assertEquals(1f, first.progressAt(430))
        assertEquals(1f, second.progressAt(700))
        assertTrue(first.progressAt(101) < 0.0001f)
        assertTrue(second.progressAt(699) > 0.9999f)
        assertEquals(SweepPosition.of(1, 0f), words.sweepAt(400))
    }

    @Test
    fun fastAndSlowPairsRespectBothOverlapLimits() {
        val words = listOf(word(0, 80), word(80, 680), word(680, 1_680))
        val middle = WordLift(words, 1)
        assertEquals(0f, middle.progressAt(72))
        assertTrue(middle.progressAt(73) > 0f)
        assertTrue(middle.progressAt(719) < 1f)
        assertEquals(1f, middle.progressAt(720))
    }

    @Test
    fun sweepingAcrossAnInterWordSpaceUsesASharedCenter() {
        val words = listOf(word(0, 200), word(200, 600))
        val run = runs(words, box(10), box(44)).single()
        assertEquals(-5f, run.centerAt(words.sweepAt(0)))
        assertEquals(39f, run.centerAt(SweepPosition.of(0, 1f)))
        assertEquals(39f, run.centerAt(words.sweepAt(200)))
        assertEquals(83f, run.centerAt(words.sweepAt(600)))
        val centers = (0L..600L).map { run.centerAt(words.sweepAt(it)) }
        assertTrue(centers.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun unequalDurationsMatchSpeedOnBothSidesOfEachBoundary() {
        val words = listOf(word(0, 380), word(380, 480), word(480, 1200))
        for (boxes in listOf(listOf(box(0), box(24), box(48)), listOf(box(48), box(24), box(0)))) {
            val run = runs(words, *boxes.toTypedArray()).single()

            fun x(ms: Long) = run.centerAt(words.sweepAt(ms))

            for (ms in listOf(380L, 480L)) {
                val leftSpeed = x(ms) - x(ms - 1)
                val rightSpeed = x(ms + 1) - x(ms)
                assertEquals(leftSpeed, rightSpeed, 0.005f)
            }
            for (ms in 1L..1200L) {
                if (run.leftToRight) assertTrue(x(ms) >= x(ms - 1)) else assertTrue(x(ms) <= x(ms - 1))
            }
        }
    }

    @Test
    fun timestampRoundingDoesNotRestartTheFeatherOrFreezeTheFront() {
        val words = listOf(word(0, 195), word(200, 500))
        val run = runs(words, box(0), box(24)).single()
        val before = run.centerAt(words.sweepAt(195))
        val during = run.centerAt(words.sweepAt(198))
        val boundary = run.centerAt(words.sweepAt(200))
        assertTrue(before < during && during < boundary)
        assertEquals(24f, boundary)
    }

    @Test
    fun aPauseLeavesTheNextWordFullyDimAndAtRest() {
        val words = listOf(word(100, 200), word(350, 550))
        val (first, second) = runs(words, box(0), box(28))
        assertEquals(first.bounds.right, second.bounds.left)
        assertEquals(1f, WordLift(words, 0).progressAt(200))
        assertEquals(0f, WordLift(words, 1).progressAt(349))
        assertEquals(SweepPosition.of(0, 1f), words.sweepAt(349))
        assertEquals(39f, first.centerAt(words.sweepAt(200)))
        assertEquals(13f, second.centerAt(words.sweepAt(350)))
    }

    @Test
    fun wrappedRowsHaveSeparateFeatherAndNoOverlappingMask() {
        val words = listOf(word(0, 200), word(200, 500), word(500, 700))
        val (first, second) = runs(words, box(4), box(28), box(4, 30))
        assertEquals(1, first.last)
        assertEquals(2, second.first)
        assertEquals(first.bounds.bottom, second.bounds.top)
        assertEquals(67f, first.centerAt(SweepPosition.of(1, 1f)))
        assertEquals(-11f, second.centerAt(words.sweepAt(500)))
    }

    @Test
    fun rightToLeftRowsSweepBackwardsIncludingSingleWordRows() {
        val words = listOf(word(0, 200), word(200, 500), word(500, 700))
        val (first, second) = runs(words, box(60), box(32), box(50, 30), rtl = true)
        assertFalse(first.leftToRight)
        assertFalse(second.leftToRight)
        assertEquals(99f, first.centerAt(words.sweepAt(0)))
        assertEquals(58f, first.centerAt(words.sweepAt(200)))
        assertEquals(89f, second.centerAt(words.sweepAt(500)))
        assertEquals(35f, second.centerAt(words.sweepAt(700)))
    }

    @Test
    fun overlappingTimestampsSeekAndZeroLengthWordsAreDeterministic() {
        val words = listOf(word(10, 300), word(110, 210), word(210, 210))
        assertEquals(SweepPosition.Before, words.sweepAt(9))
        assertEquals(0.5f, words.sweepAt(60).progressOf(0))
        assertEquals(1f, words.sweepAt(110).progressOf(0))
        assertEquals(1f, words.sweepAt(211).progressOf(2))
        assertEquals(0f, words.sweepAt(60).progressOf(2))
        assertEquals(0f, WordLift(words, 2).progressAt(60))
        assertEquals(0.5f, words.sweepAt(60).progressOf(0))
    }

    @Test
    fun glowAndScaleReturnSmoothlyToRest() {
        assertEquals(0f, lyricPulse(0f))
        assertEquals(1f, lyricPulse(0.5f))
        assertEquals(0f, lyricPulse(1f))
        assertTrue(lyricPulse(0.999f) < 0.0001f)
        assertEquals(lyricPulse(0.25f), lyricPulse(0.75f))
    }

    private fun word(
        start: Long,
        end: Long,
    ) = WordWithTiming("音", start, end)

    private fun box(
        left: Int,
        top: Int = 0,
    ) = Rect(left.toFloat(), top.toFloat(), left + 24f, top + 30f)

    private fun runs(
        words: List<WordWithTiming>,
        vararg boxes: Rect,
        rtl: Boolean = false,
    ) = lyricSweepRuns(words, boxes.toList(), width = 100f, feather = 30f, lift = 2f, overflow = 0f, rtl = rtl)
}
