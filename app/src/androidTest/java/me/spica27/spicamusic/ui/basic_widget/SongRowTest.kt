package me.spica27.spicamusic.ui.basic_widget

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class SongRowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ComponentActivity

    @Before
    fun launchHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // 某些设备会中止 startActivitySync 发起的启动，改用测试驱动的 Shell 启动。
        val component = instrumentation.targetContext.packageName + "/androidx.activity.ComponentActivity"
        val descriptor = instrumentation.uiAutomation.executeShellCommand("am start -W -n " + component)
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
        compose.waitUntil(timeoutMillis = 10000) {
            var resumed: ComponentActivity? = null
            instrumentation.runOnMainSync {
                resumed =
                    ActivityLifecycleMonitorRegistry
                        .getInstance()
                        .getActivitiesInStage(Stage.RESUMED)
                        .filterIsInstance<ComponentActivity>()
                        .firstOrNull()
            }
            resumed?.let { activity = it }
            resumed != null
        }
    }

    @After
    fun finishHost() {
        if (::activity.isInitialized) {
            compose.runOnUiThread { activity.finish() }
        }
    }

    private val song =
        SongRowContent(
            title = AnnotatedString("测试歌曲"),
            subtitle = AnnotatedString("测试艺人 · 测试专辑"),
            durationText = "4:28",
        )

    @Test
    fun moreButtonDoesNotActivateRowAndCallerModifierIsApplied() {
        var rowClicks = 0
        var moreClicks = 0
        setContent {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp).height(80.dp).testTag("row"),
                onClick = { rowClicks++ },
                trailingContent = {
                    SongRowMoreButton(onClick = { moreClicks++ }, modifier = Modifier.testTag("more"))
                },
            )
        }

        compose.onNodeWithTag("row").assertHeightIsEqualTo(80.dp)
        compose.onNodeWithTag("more").performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(1, moreClicks)
            assertEquals(0, rowClicks)
        }
        compose.onNodeWithTag("row").performTouchInput { click(Offset(4f, centerY)) }
        compose.runOnIdle { assertEquals(1, rowClicks) }
    }

    @Test
    fun multiSelectCheckboxIsLeadingAndTogglesExactlyOnce() {
        val selected = mutableStateOf(false)
        var toggles = 0
        setContent {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp).testTag("row"),
                selection = SongRowSelection.MultiSelect(selected.value),
                onClick = {
                    toggles++
                    selected.value = !selected.value
                },
                trailingContent = {
                    SongRowMoreButton(onClick = {}, modifier = Modifier.testTag("more"))
                },
            )
        }

        compose.onNodeWithTag("more").assertDoesNotExist()
        val checkbox = compose.onNode(isToggleable(), useUnmergedTree = true)
        val checkboxBounds = checkbox.fetchSemanticsNode().boundsInRoot
        val titleBounds =
            compose
                .onNodeWithText(song.title.text, useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(checkboxBounds.right <= titleBounds.left)
        checkbox.performTouchInput { click() }
        checkbox.assertIsOn()
        compose.runOnIdle { assertEquals(1, toggles) }
        compose.onNodeWithTag("row").performTouchInput { click(Offset(width - 4f, centerY)) }
        checkbox.assertIsOff()
        compose.runOnIdle { assertEquals(2, toggles) }
    }

    @Test
    fun pickerCheckboxIsTrailingAndReplacesActionSlot() {
        val selected = mutableStateOf(false)
        setContent {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp),
                selection = SongRowSelection.Picker(selected.value),
                onClick = { selected.value = !selected.value },
                trailingContent = {
                    SongRowMoreButton(onClick = {}, modifier = Modifier.testTag("more"))
                },
            )
        }

        compose.onNodeWithTag("more").assertDoesNotExist()
        val checkbox = compose.onNode(isToggleable(), useUnmergedTree = true)
        val titleBounds =
            compose
                .onNodeWithText(song.title.text, useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(checkbox.fetchSemanticsNode().boundsInRoot.left >= titleBounds.right)
        checkbox.performTouchInput { click() }
        checkbox.assertIsOn()
    }

    @Test
    fun disabledRowsBlockActivationLongClickAndStandardActions() {
        var events = 0
        setContent {
            Column(Modifier.width(320.dp)) {
                SongRow(
                    content = song,
                    modifier = Modifier.testTag("row"),
                    enabled = false,
                    onClick = { events++ },
                    onLongClick = { events++ },
                    trailingContent = {
                        SongRowMoreButton(onClick = { events++ }, modifier = Modifier.testTag("more"))
                    },
                )
                SongRow(
                    content = song,
                    enabled = false,
                    selection = SongRowSelection.Picker(true),
                    onClick = { events++ },
                )
            }
        }

        compose.onNodeWithTag("more").assertIsNotEnabled().performTouchInput { click() }
        compose.onNodeWithTag("row").assertIsNotEnabled().performTouchInput {
            click()
            longClick()
        }
        compose
            .onNode(isToggleable(), useUnmergedTree = true)
            .assertIsNotEnabled()
            .assertIsOn()
            .performTouchInput { click() }
        compose.runOnIdle { assertEquals(0, events) }
    }

    @Test
    fun longPressDoesNotAlsoInvokeClick() {
        var clicks = 0
        var longClicks = 0
        setContent {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp).testTag("row"),
                onClick = { clicks++ },
                onLongClick = { longClicks++ },
            )
        }

        compose.onNodeWithTag("row").performTouchInput { longClick() }
        compose.runOnIdle {
            assertEquals(0, clicks)
            assertEquals(1, longClicks)
        }
    }

    @Test
    fun longTextAtLargeFontKeepsActionVisibleAndExpandsHeight() {
        val title = "这是一首非常非常长的歌曲名称，用于验证省略以及尾随操作的空间"
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SongRow(
                    content =
                        song.copy(
                            title = AnnotatedString(title),
                            durationText = "123:45",
                            albumText = "额外的专辑列同样需要受剩余宽度约束",
                        ),
                    modifier = Modifier.width(320.dp).testTag("row"),
                    playback = SongRowPlayback.CurrentPaused,
                    onClick = {},
                    trailingContent = {
                        SongRowMoreButton(onClick = {}, modifier = Modifier.testTag("more"))
                    },
                )
            }
        }

        compose.onNodeWithTag("more").assertIsDisplayed()
        val rowBounds = compose.onNodeWithTag("row").fetchSemanticsNode().boundsInRoot
        val moreBounds = compose.onNodeWithTag("more").fetchSemanticsNode().boundsInRoot
        assertTrue(moreBounds.right <= rowBounds.right)
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(title, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(layouts.single().isLineEllipsized(0))
        compose.runOnIdle {
            val density = compose.density
            assertTrue(rowBounds.height > with(density) { 56.dp.toPx() })
        }
    }

    @Test
    fun colorOverridesRespectDisabledAndSelectedPriorityOverCurrent() {
        val enabled = mutableStateOf(true)
        val selected = mutableStateOf(true)
        setContent {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp).testTag("row"),
                playback = SongRowPlayback.CurrentPaused,
                selection = SongRowSelection.MultiSelect(selected.value),
                enabled = enabled.value,
                colors =
                    SongRowDefaults.colors().copy(
                        containerColor = Color.Blue,
                        currentTitleColor = Color.Green,
                        selectedContainerColor = Color.Red,
                        selectedContentColor = Color.White,
                        disabledContainerColor = Color.DarkGray,
                        disabledContentColor = Color.LightGray,
                    ),
                onClick = {},
            )
        }

        assertBackground(Color.Red)
        assertTitleContainsColor(Color.White)
        compose.runOnIdle { enabled.value = false }
        assertBackground(Color.DarkGray)
        assertTitleContainsColor(Color.LightGray)
        compose.runOnIdle {
            enabled.value = true
            selected.value = false
        }
        assertBackground(Color.Blue)
        assertTitleContainsColor(Color.Green)
    }

    @Test
    fun themeChangeUpdatesDefaultColors() {
        val dark = mutableStateOf(false)
        hostContent {
            val scheme =
                if (dark.value) {
                    darkColorScheme().copy(secondaryContainer = Color.Blue)
                } else {
                    lightColorScheme().copy(secondaryContainer = Color.Red)
                }
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    SongRow(
                        content = song,
                        modifier = Modifier.width(320.dp).testTag("row"),
                        selection = SongRowSelection.MultiSelect(true),
                        onClick = {},
                    )
                }
            }
        }

        assertBackground(Color.Red)
        compose.runOnIdle { dark.value = true }
        assertBackground(Color.Blue)
    }

    @Test
    fun playbackIndicatorAnimatesWhilePlayingAndStopsWhilePaused() {
        val playback = mutableStateOf(SongRowPlayback.CurrentPlaying)
        compose.mainClock.autoAdvance = false
        setContent(reducedMotion = false) {
            SongRow(
                content = song,
                modifier = Modifier.width(320.dp).testTag("row"),
                playback = playback.value,
            )
        }

        compose.mainClock.advanceTimeByFrame()
        val playingStart = compose.onNodeWithTag("row").captureToImage().asAndroidBitmap()
        compose.mainClock.advanceTimeBy(240)
        val playingEnd = compose.onNodeWithTag("row").captureToImage().asAndroidBitmap()
        assertTrue("Playing bars should change between frames", !playingStart.sameAs(playingEnd))

        compose.runOnIdle { playback.value = SongRowPlayback.CurrentPaused }
        compose.mainClock.advanceTimeByFrame()
        val pausedStart = compose.onNodeWithTag("row").captureToImage().asAndroidBitmap()
        compose.mainClock.advanceTimeBy(1000)
        val pausedEnd = compose.onNodeWithTag("row").captureToImage().asAndroidBitmap()
        assertTrue("Paused bars should remain static", pausedStart.sameAs(pausedEnd))
    }

    private fun setContent(
        reducedMotion: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        hostContent {
            MaterialTheme {
                CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                    Surface(content = content)
                }
            }
        }
    }

    private fun hostContent(content: @Composable () -> Unit) {
        compose.runOnUiThread { activity.setContent(content = content) }
    }

    private fun assertBackground(expected: Color) {
        val pixels = compose.onNodeWithTag("row").captureToImage().toPixelMap()
        assertTrue("Unexpected row background", matches(pixels[1, pixels.height / 2], expected))
    }

    private fun assertTitleContainsColor(expected: Color) {
        val pixels =
            compose
                .onNodeWithText(song.title.text, useUnmergedTree = true)
                .captureToImage()
                .toPixelMap()
        var found = false
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (matches(pixels[x, y], expected)) {
                    found = true
                    break
                }
            }
            if (found) break
        }
        assertTrue("Title does not contain expected foreground color", found)
    }

    private fun matches(
        actual: Color,
        expected: Color,
    ): Boolean =
        abs(actual.red - expected.red) < 0.03f &&
            abs(actual.green - expected.green) < 0.03f &&
            abs(actual.blue - expected.blue) < 0.03f
}
