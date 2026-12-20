package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerSheetStateTest {
    @Test
    fun backgroundWaitsForSpringToFinishEvenWhenProgressIsClamped() =
        runTest {
            val clock = BroadcastFrameClock()
            val sheet = PlayerSheetState(this + clock)
            sheet.beginDrag()
            sheet.dragBy(-90f, 100f)
            sheet.animateTo(expanded = true, velocity = 8f)
            runCurrent()
            clock.sendFrame(0L)
            runCurrent()
            clock.sendFrame(50_000_000L)
            runCurrent()
            assertEquals(1f, sheet.progress, 0f)
            assertFalse(sheet.isFullyExpanded)

            clock.sendFrame(1_000_000_000L)
            runCurrent()
            assertTrue(sheet.isFullyExpanded)
            sheet.animateTo(expanded = false)
            assertFalse(sheet.isFullyExpanded)
            sheet.reset()
        }

    @Test
    fun touchingTheTopDuringADragDoesNotStartTheBackground() =
        runTest {
            val sheet = PlayerSheetState(this)
            sheet.beginDrag()
            sheet.dragBy(-100f, 100f)
            assertFalse(sheet.isFullyExpanded)
            sheet.dragBy(60f, 100f)
            sheet.animateTo(expanded = false, reducedMotion = true)
            assertFalse(sheet.isFullyExpanded)

            sheet.beginDrag()
            sheet.dragBy(-100f, 100f)
            sheet.settle(0f, 100f, 50f, 700f, reducedMotion = false)
            assertTrue(sheet.isFullyExpanded)
            sheet.beginDrag()
            assertFalse(sheet.isFullyExpanded)
        }

    @Test
    fun restoredAndInstantExpansionDoNotRequireAnimationFrames() =
        runTest {
            val sheet = PlayerSheetState(this, initiallyExpanded = true)
            assertTrue(sheet.isFullyExpanded)
            sheet.reset()
            assertFalse(sheet.isFullyExpanded)
            sheet.animateTo(expanded = true, reducedMotion = true)
            assertTrue(sheet.isFullyExpanded)
        }
}
