package me.spica27.spicamusic.ui.widget

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class SpringOverscrollTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ComponentActivity

    @Before
    fun launchHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val component = instrumentation.targetContext.packageName + "/androidx.activity.ComponentActivity"
        val descriptor = instrumentation.uiAutomation.executeShellCommand("am start -W -n $component")
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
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

    @Test
    fun reversingAtTheStartMovesTheListInTheSameDragEvent() {
        lateinit var state: LazyListState
        lateinit var effect: SpringOverscrollEffect
        compose.runOnUiThread {
            activity.setContent {
                state = rememberLazyListState()
                effect = rememberSpringOverscroll(state)
                LazyColumn(
                    state = state,
                    overscrollEffect = effect,
                    modifier = Modifier.fillMaxWidth().height(320.dp).testTag("spring_list"),
                ) {
                    items(30, key = { "row_$it" }) { index ->
                        Box(Modifier.fillMaxWidth().height(48.dp).springOverscrollItem(effect, "row_$index"))
                    }
                }
            }
        }
        val list = compose.onNodeWithTag("spring_list")
        list.performTouchInput {
            down(center)
            moveBy(Offset(0f, height * 0.18f))
        }
        compose.runOnIdle {
            assertTrue(effect.isInProgress)
            assertTrue(effect.itemOffset("row_2") > effect.itemOffset("row_0"))
        }
        list.performTouchInput { moveBy(Offset(0f, -height * 0.35f)) }
        compose.runOnIdle {
            assertFalse(effect.isInProgress)
            assertTrue(state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0)
        }
        list.performTouchInput { up() }
    }

    @Test
    fun adaptiveGridFollowsMeasuredRowsAndReboundsToZero() {
        lateinit var effect: SpringOverscrollEffect
        compose.runOnUiThread {
            activity.setContent {
                val state = rememberLazyGridState()
                effect = rememberSpringOverscroll(state)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    state = state,
                    overscrollEffect = effect,
                    modifier = Modifier.fillMaxWidth().height(320.dp).testTag("spring_grid"),
                ) {
                    item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().height(48.dp).springOverscrollItem(effect, "header"))
                    }
                    items(30, key = { "card_$it" }) { index ->
                        Box(Modifier.fillMaxWidth().height(48.dp).springOverscrollItem(effect, "card_$index"))
                    }
                }
            }
        }
        val grid = compose.onNodeWithTag("spring_grid")
        grid.performTouchInput {
            down(center)
            moveBy(Offset(0f, height * 0.22f))
        }
        compose.runOnIdle {
            assertTrue(effect.itemOffset("header") > 0f)
            assertTrue(effect.itemOffset("card_0") > effect.itemOffset("header"))
            assertEquals(effect.itemOffset("card_0"), effect.itemOffset("card_1"), 0f)
        }
        grid.performTouchInput { up() }
        compose.waitUntil(timeoutMillis = 5_000) { !effect.isInProgress }
        compose.runOnIdle { assertEquals(0f, effect.itemOffset("card_0"), 0f) }
    }

    @Test
    fun queueOpeningEdgeLeavesTheDragToTheVerticalPager() {
        lateinit var pager: PagerState
        lateinit var effect: SpringOverscrollEffect
        compose.runOnUiThread {
            activity.setContent {
                pager = rememberPagerState(initialPage = 1) { 2 }
                VerticalPager(
                    state = pager,
                    overscrollEffect = rememberSpringOverscroll(Orientation.Vertical),
                    modifier = Modifier.fillMaxWidth().height(320.dp).testTag("spring_pager"),
                ) { page ->
                    if (page == 0) {
                        Box(Modifier.fillMaxSize())
                    } else {
                        val queue = rememberLazyListState()
                        effect = rememberSpringOverscroll(queue, allowStartPull = !pager.canScrollBackward)
                        LazyColumn(
                            state = queue,
                            overscrollEffect = effect,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(30, key = { "queue_$it" }) { index ->
                                Box(Modifier.fillMaxWidth().height(48.dp).springOverscrollItem(effect, "queue_$index"))
                            }
                        }
                    }
                }
            }
        }
        val pagerNode = compose.onNodeWithTag("spring_pager")
        pagerNode.performTouchInput {
            down(Offset(centerX, height * 0.1f))
            moveBy(Offset(0f, height * 0.65f))
        }
        compose.runOnIdle {
            assertFalse(effect.isInProgress)
            assertTrue(pager.currentPage == 0 || pager.currentPageOffsetFraction < -0.1f)
        }
        pagerNode.performTouchInput { up() }
        compose.waitUntil(timeoutMillis = 5_000) {
            pager.currentPage == 0 &&
                !pager.isScrollInProgress &&
                abs(pager.currentPageOffsetFraction) < 0.01f
        }
    }
}
