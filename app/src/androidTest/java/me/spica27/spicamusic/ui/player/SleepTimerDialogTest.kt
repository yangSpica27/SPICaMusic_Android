package me.spica27.spicamusic.ui.player

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.spica27.spicamusic.R
import me.spica27.spicamusic.player.api.SleepTimerState
import me.spica27.spicamusic.ui.ComposeTestHost
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SleepTimerDialogTest : ComposeTestHost() {
    private val timer = mutableStateOf<SleepTimerState?>(null)
    private val starts = mutableListOf<Long>()
    private var cancellations = 0

    private fun showDialog() {
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalReducedMotion provides true) {
                        SleepTimerDialog(
                            timer = timer.value,
                            onSetTimer = { starts.add(it) },
                            onCancelTimer = { cancellations++ },
                            onDismiss = {},
                        )
                    }
                }
            }
        }
    }

    private fun text(id: Int) = compose.onNodeWithText(activity.getString(id))

    private fun wheel(id: Int) = compose.onNodeWithContentDescription(activity.getString(id))

    private fun value(id: Int) =
        wheel(id)
            .fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current
            .toInt()

    private fun select(
        id: Int,
        value: Int,
    ) {
        wheel(id).performSemanticsAction(SemanticsActions.SetProgress) { it(value.toFloat()) }
    }

    private fun openEditor() {
        text(R.string.settings_sleep_timer_custom).performScrollTo().performClick()
        wheel(R.string.settings_sleep_timer_unit_hours).assertIsDisplayed()
    }

    @Test
    fun aFlingSnapsToFiveMinuteStepsAndSubmitsTheVisibleValue() {
        showDialog()
        openEditor()
        val minutes = R.string.settings_sleep_timer_unit_minutes
        wheel(minutes).performTouchInput {
            swipe(Offset(centerX, height * 0.75f), Offset(centerX, height * 0.25f), durationMillis = 300)
        }
        val selected = value(minutes)
        assertTrue(selected in 25..55 && selected % 5 == 0)
        compose.runOnIdle { assertTrue(starts.isEmpty()) }
        text(R.string.settings_sleep_timer_start).performClick()
        compose.runOnIdle { assertEquals(listOf(TimeUnit.MINUTES.toMillis(selected.toLong())), starts) }
    }

    @Test
    fun enforcesRangeAndRestoresMinutesWhenLeavingFourHours() {
        showDialog()
        openEditor()
        val hours = R.string.settings_sleep_timer_unit_hours
        val minutes = R.string.settings_sleep_timer_unit_minutes
        select(minutes, 0)
        text(R.string.settings_sleep_timer_start).assertIsNotEnabled()
        select(minutes, 55)
        select(hours, 4)
        wheel(minutes).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
        select(hours, 3)
        assertEquals(55, value(minutes))
        select(hours, 4)
        text(R.string.settings_sleep_timer_start).performClick()
        compose.runOnIdle { assertEquals(listOf(TimeUnit.HOURS.toMillis(4)), starts) }
    }

    @Test
    fun countdownRefreshDoesNotChangeTheDraftAndBackLeavesTimerRunning() {
        timer.value = SleepTimerState(5_400_000, 900_000, 6_000_000)
        showDialog()
        openEditor()
        assertEquals(1, value(R.string.settings_sleep_timer_unit_hours))
        val minutes = R.string.settings_sleep_timer_unit_minutes
        assertEquals(30, value(minutes))
        select(minutes, 35)
        compose.runOnIdle { timer.value = timer.value?.copy(remainingMs = 899_000) }
        assertEquals(35, value(minutes))
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        text(R.string.settings_sleep_timer_cancel).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, cancellations)
            assertTrue(starts.isEmpty())
        }
    }
}
