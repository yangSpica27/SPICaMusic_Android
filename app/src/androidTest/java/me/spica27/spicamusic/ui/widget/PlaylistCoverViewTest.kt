package me.spica27.spicamusic.ui.widget

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.skydoves.landscapist.core.ImageRequest
import com.skydoves.landscapist.core.Landscapist
import com.skydoves.landscapist.core.network.FetchResult
import com.skydoves.landscapist.core.network.ImageFetcher
import com.skydoves.landscapist.image.LocalLandscapist
import kotlinx.coroutines.CompletableDeferred
import me.spica27.spicamusic.ui.ComposeTestHost
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.utils.Nav3Transitions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class PlaylistCoverViewTest : ComposeTestHost() {
    private val entrance = mutableStateOf(PlaylistCoverEntrance.Fade)

    private fun showCover(
        reducedMotion: Boolean = false,
        ids: List<Long> = List(5) { 0L },
        loader: Landscapist? = null,
    ) {
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme(colorScheme = lightColorScheme(surfaceContainerHigh = Color.Magenta)) {
                    CompositionLocalProvider(LocalReducedMotion provides reducedMotion, LocalLandscapist provides loader) {
                        // 默认用无效 ID 同步返回默认图，避免依赖设备曲库。
                        PlaylistCoverView(
                            coverMediaStoreIds = ids,
                            modifier = Modifier.size(160.dp).testTag("cover"),
                            entrance = entrance.value,
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun frame() = compose.onNodeWithTag("cover").captureToImage().asAndroidBitmap()

    @Test
    fun readyCollageStillRevealsTilesAfterDetailNavigationSettles() {
        val routes = mutableStateListOf("list")
        val resumed = AtomicBoolean()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme(colorScheme = lightColorScheme(surfaceContainerHigh = Color.Magenta)) {
                    NavDisplay(
                        backStack = routes,
                        transitionSpec = { Nav3Transitions.iosStyle() },
                    ) { route ->
                        NavEntry(route) {
                            if (route == "detail") {
                                LifecycleResumeEffect(Unit) {
                                    resumed.set(true)
                                    onPauseOrDispose { resumed.set(false) }
                                }
                                PlaylistCoverView(
                                    coverMediaStoreIds = List(5) { 0L },
                                    modifier = Modifier.size(160.dp).testTag("cover"),
                                    entrance = PlaylistCoverEntrance.Staggered,
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(32)
        compose.runOnUiThread { routes.add("detail") }
        compose.waitUntil(5_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            resumed.get()
        }
        compose.mainClock.advanceTimeBy(96)
        val early = frame()
        val x = early.width * 4 / 5
        val y = early.height / 2
        assertNotEquals(android.graphics.Color.MAGENTA, early.getPixel(early.width / 4, y))
        assertEquals(android.graphics.Color.MAGENTA, early.getPixel(x, y))
        compose.mainClock.advanceTimeBy(600)
        val settled = frame()
        assertNotEquals(android.graphics.Color.MAGENTA, settled.getPixel(x, y))
        compose.mainClock.advanceTimeBy(160)
        assertTrue(settled.sameAs(frame()))
    }

    private fun delayedLoader(result: CompletableDeferred<FetchResult>): Landscapist {
        val fetcher =
            object : ImageFetcher {
                override fun canHandle(model: Any?) = true

                override suspend fun fetch(request: ImageRequest) = result.await()
            }
        return Landscapist.builder().fetcher(fetcher).build()
    }

    @Test
    fun tileLoadedAfterOtherAnimationsFinishStillFadesIn() {
        val last = CompletableDeferred<FetchResult>()
        entrance.value = PlaylistCoverEntrance.Staggered
        showCover(ids = listOf(0L, 0L, 0L, 0L, 5L), loader = delayedLoader(last))
        compose.mainClock.advanceTimeBy(800)

        fun green(): Int {
            val image = frame()
            return android.graphics.Color.green(image.getPixel(image.width * 4 / 5, image.height / 2))
        }
        assertEquals(0, green())
        val cyan = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.CYAN) }
        last.complete(FetchResult.Decoded(cyan, cyan.width, cyan.height))
        var firstVisible = 0
        compose.waitUntil(5_000) {
            compose.mainClock.advanceTimeByFrame()
            firstVisible = green()
            firstVisible > 0
        }
        assertTrue("Expected a partial fade, green=$firstVisible", firstVisible < 255)
        compose.mainClock.advanceTimeBy(350)
        assertEquals(255, green())
    }

    @Test
    fun listFadesInPlaceAndDoesNotReplayWhenScrollingStops() {
        showCover()
        compose.mainClock.advanceTimeBy(48)
        val fading = frame()
        assertNotEquals(android.graphics.Color.MAGENTA, fading.getPixel(fading.width / 2, 2))
        entrance.value = PlaylistCoverEntrance.None
        compose.mainClock.advanceTimeBy(32)
        val settled = frame()
        assertFalse(fading.sameAs(settled))
        entrance.value = PlaylistCoverEntrance.Fade
        compose.mainClock.advanceTimeBy(48)
        assertTrue(settled.sameAs(frame()))
    }

    @Test
    fun slowPrimaryDoesNotBlockOtherTiles() {
        val primary = CompletableDeferred<FetchResult>()
        entrance.value = PlaylistCoverEntrance.Staggered
        try {
            showCover(ids = listOf(1L, 0L, 0L, 0L, 0L), loader = delayedLoader(primary))
            compose.mainClock.advanceTimeBy(512)
            val waiting = frame()
            val y = waiting.height / 2
            assertEquals(android.graphics.Color.MAGENTA, waiting.getPixel(waiting.width / 4, y))
            assertNotEquals(android.graphics.Color.MAGENTA, waiting.getPixel(waiting.width * 4 / 5, y))
        } finally {
            primary.cancel()
        }
    }

    @Test
    fun reducedMotionImmediatelyShowsTheFinalCollage() {
        entrance.value = PlaylistCoverEntrance.Staggered
        showCover(reducedMotion = true)
        val first = frame()
        assertNotEquals(android.graphics.Color.MAGENTA, first.getPixel(first.width / 2, first.height / 2))
        compose.mainClock.advanceTimeBy(400)
        assertTrue(first.sameAs(frame()))
    }
}
