package me.spica27.spicamusic.ui.widget

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.skydoves.landscapist.core.ImageRequest
import com.skydoves.landscapist.core.Landscapist
import com.skydoves.landscapist.core.network.FetchResult
import com.skydoves.landscapist.core.network.ImageFetcher
import com.skydoves.landscapist.image.LocalLandscapist
import kotlinx.coroutines.CompletableDeferred
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistCoverViewTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ComponentActivity
    private val entrance = mutableStateOf(PlaylistCoverEntrance.Fade)

    @Before
    fun launchHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val component = instrumentation.targetContext.packageName + "/androidx.activity.ComponentActivity"
        val descriptor = instrumentation.uiAutomation.executeShellCommand("am start -W -n $component")
        val result = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
        check("Error" !in result) { result }
        compose.waitUntil(timeoutMillis = 10_000) {
            instrumentation.runOnMainSync {
                ActivityLifecycleMonitorRegistry
                    .getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<ComponentActivity>()
                    .firstOrNull()
                    ?.let { activity = it }
            }
            ::activity.isInitialized
        }
    }

    @After
    fun finishHost() {
        if (::activity.isInitialized) compose.runOnUiThread { activity.finish() }
    }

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
    fun detailRevealsLargeTileBeforeSmallTilesAndSettles() {
        entrance.value = PlaylistCoverEntrance.Staggered
        showCover()
        compose.mainClock.advanceTimeBy(48)
        val start = frame()
        val x = start.width * 4 / 5
        val y = start.height / 2
        assertNotEquals(android.graphics.Color.MAGENTA, start.getPixel(start.width / 4, y))
        assertEquals(android.graphics.Color.MAGENTA, start.getPixel(x, y))
        compose.mainClock.advanceTimeBy(336)
        val end = frame()
        assertNotEquals(android.graphics.Color.MAGENTA, end.getPixel(x, y))
        compose.mainClock.advanceTimeBy(160)
        assertTrue(end.sameAs(frame()))
    }

    @Test
    fun slowPrimaryDoesNotBlockOtherTiles() {
        val primary = CompletableDeferred<FetchResult>()
        val fetcher =
            object : ImageFetcher {
                override fun canHandle(model: Any?) = true

                override suspend fun fetch(request: ImageRequest) = primary.await()
            }
        entrance.value = PlaylistCoverEntrance.Staggered
        try {
            showCover(ids = listOf(1L, 0L, 0L, 0L, 0L), loader = Landscapist.builder().fetcher(fetcher).build())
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
