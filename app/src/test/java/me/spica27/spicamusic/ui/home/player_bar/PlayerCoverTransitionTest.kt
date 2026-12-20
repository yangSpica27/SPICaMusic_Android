package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerCoverTransitionTest {
    private val mini = Rect(10f, 8f, 54f, 52f)
    private val player = Rect(30f, 80f, 330f, 380f)

    @Test
    fun reversingDragRetracesTheSameLocalBounds() =
        runTest {
            val sheet = PlayerSheetState(this)
            sheet.beginDrag()
            sheet.dragBy(-200f, 400f)
            val middle = coverFrame(true, sheet.progress, mini, player)
            assertEquals(Rect(20f, 44f, 192f, 216f), middle)
            sheet.dragBy(-100f, 400f)
            assertEquals(236f, coverFrame(true, sheet.progress, mini, player)!!.width, 0.001f)
            sheet.dragBy(100f, 400f)
            assertEquals(middle, coverFrame(true, sheet.progress, mini, player))
        }

    @Test
    fun endpointsAndUnavailableAnchorsUseOriginalCovers() {
        assertNull(coverFrame(true, 0f, mini, player))
        assertNull(coverFrame(true, 1f, mini, player))
        assertNull(coverFrame(false, 0.5f, mini, player))
        assertNull(coverFrame(true, 0.5f, null, player))
        assertNull(coverFrame(true, 0.5f, mini, null))
        assertNull(coverFrame(true, 0.5f, Rect.Zero, player))
    }
}
