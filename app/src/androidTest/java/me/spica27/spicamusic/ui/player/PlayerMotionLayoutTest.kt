package me.spica27.spicamusic.ui.player

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.spica27.spicamusic.ui.ComposeTestHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerMotionLayoutTest : ComposeTestHost() {
    private val progress = mutableFloatStateOf(0f)
    private var controlsCreated = 0

    private fun showPlayer(
        width: Dp,
        height: Dp,
        fontScale: Float = 1f,
        hasDuration: Boolean = true,
    ) {
        compose.runOnUiThread {
            activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    MaterialTheme {
                        PlayerMotionLayout(
                            modifier = Modifier.requiredSize(width, height),
                            progress = progress,
                            twoColumns = width > height,
                            compact = height < 700.dp,
                            hasDuration = hasDuration,
                            dragHandle = {},
                            cover = { Box(Modifier.aspectRatio(1f).testTag("artwork")) },
                            songInfo = { Box(Modifier.fillMaxSize().testTag("title")) },
                            actions = {},
                            preview = { Box(Modifier.fillMaxSize().testTag("mini")) },
                            seek = { _, _ -> Box(Modifier.fillMaxSize().testTag("progress")) },
                            transport = {
                                DisposableEffect(Unit) {
                                    controlsCreated++
                                    onDispose {}
                                }
                                Box(Modifier.fillMaxSize().testTag("controls"))
                            },
                            bottomBar = { Box(Modifier.fillMaxSize().testTag("bar")) },
                            lyricsHeader = { Box(Modifier.fillMaxSize().testTag("toolbar")) },
                            lyrics = { Box(Modifier.fillMaxSize().testTag("lines")) },
                        )
                    }
                }
            }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun moveTo(value: Float) = compose.runOnIdle { progress.floatValue = value }

    @Test
    fun portraitMovesSharedControlsAndKeepsTheLyricsViewportStable() {
        showPlayer(360.dp, 740.dp)
        val large = bounds("artwork")
        val controls = bounds("controls")
        assertTrue(large.bottom <= bounds("title").top)
        assertTrue(bounds("mini").bottom <= bounds("progress").top)
        assertTrue(controls.bottom <= bounds("bar").top)
        compose.onNodeWithTag("lines").assertDoesNotExist()
        moveTo(.7f)
        val moving = bounds("artwork")
        val viewport = bounds("lines")
        moveTo(1f)
        val small = bounds("artwork")
        assertTrue(large.width > moving.width && moving.width > small.width)
        assertTrue(small.right <= bounds("title").left)
        assertTrue(bounds("toolbar").bottom <= viewport.top)
        assertTrue(viewport.bottom <= bounds("progress").top)
        assertEquals(viewport, bounds("lines"))
        assertTrue(controls.top < bounds("controls").top)
        compose.onNodeWithTag("bar").assertDoesNotExist()
        compose.onNodeWithTag("mini").assertDoesNotExist()
        moveTo(0f)
        assertEquals(large, bounds("artwork"))
        assertEquals(controls, bounds("controls"))
        assertEquals(1, controlsCreated)
    }

    @Test
    fun compactLandscapeKeepsLyricsBesidePlaybackControls() {
        showPlayer(720.dp, 340.dp, fontScale = 1.4f)
        assertTrue(bounds("artwork").right <= bounds("progress").left)
        assertTrue(bounds("title").bottom <= bounds("mini").top)
        moveTo(1f)
        assertTrue(bounds("controls").right <= bounds("lines").left)
        assertTrue(bounds("artwork").right <= bounds("title").left)
        assertTrue(bounds("title").bottom <= bounds("progress").top)
        assertTrue(bounds("progress").bottom <= bounds("controls").top)
    }

    @Test
    fun smallWindowFitsLyricsControlsEvenWhenPlayerNeedsScrolling() {
        showPlayer(320.dp, 360.dp, fontScale = 1.4f)
        moveTo(1f)
        assertTrue(bounds("controls").bottom - bounds("toolbar").top <= 360.dp)
        assertTrue(bounds("toolbar").bottom <= bounds("lines").top)
        assertTrue(bounds("lines").bottom <= bounds("progress").top)
    }

    @Test
    fun tabletRetainsLargeCoverAndReclaimsMissingSeekBarSpace() {
        showPlayer(960.dp, 760.dp, hasDuration = false)
        assertTrue(bounds("artwork").right <= bounds("title").left)
        moveTo(1f)
        val art = bounds("artwork")
        assertTrue(art.width > 200.dp)
        assertTrue(art.top >= bounds("toolbar").bottom)
        assertTrue(art.bottom <= bounds("controls").top)
        assertTrue(art.right <= bounds("lines").left)
        assertEquals(bounds("progress").top, bounds("progress").bottom)
    }
}
