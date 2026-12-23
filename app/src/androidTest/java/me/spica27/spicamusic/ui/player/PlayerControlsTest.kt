package me.spica27.spicamusic.ui.player

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.ProgressBarStyle
import me.spica27.spicamusic.player.api.PlayMode
import me.spica27.spicamusic.ui.ComposeTestHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerControlsTest : ComposeTestHost() {
    private fun button(label: Int) = compose.onNodeWithContentDescription(activity.getString(label))

    @Test
    fun shuffleAndRepeatUseTheSamePlaybackMode() {
        var mode by mutableStateOf<PlayMode>(PlayMode.LOOP)
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme {
                    TransportControls(
                        isPlaying = false,
                        playAnimations = false,
                        playMode = mode,
                        onPlayModeChange = { mode = it },
                        onPlayPauseClick = {},
                        onPreviousClick = {},
                        onNextClick = {},
                        modifier = Modifier.width(288.dp),
                    )
                }
            }
        }

        button(R.string.play_mode_loop).assertIsSelected().performClick()
        button(R.string.play_mode_repeat_one).assertIsSelected()
        button(R.string.shuffle_play).assertIsNotSelected().performClick()
        button(R.string.shuffle_play).assertIsSelected()
        button(R.string.play_mode_loop).assertIsNotSelected().performClick()
        button(R.string.play_mode_loop).assertIsSelected()
        button(R.string.shuffle_play).performClick()
        button(R.string.shuffle_play).performClick().assertIsNotSelected()
        compose.runOnIdle { assertEquals(PlayMode.LOOP, mode) }
    }

    @Test
    fun bothLayoutsPreviewAndCommitOneSeekForEachSlider() {
        val styles = ProgressBarStyle.presets
        var style by mutableStateOf<ProgressBarStyle>(styles.first())
        var lyricsMode by mutableStateOf(false)
        var seeking by mutableStateOf(false)
        var position by mutableFloatStateOf(0f)
        val commits = mutableListOf<Float>()
        val fft = MutableStateFlow(FloatArray(31))
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme {
                    SeekBarSection(
                        seekPositionProvider = { position },
                        realPositionProvider = { 0f },
                        duration = 100_000L,
                        amplitudes = listOf(10, 20, 30),
                        progressBarStyle = style,
                        lyricsMode = lyricsMode,
                        fftDrawData = fft,
                        quality = "44.1 kHz",
                        sliderHeight = 56.dp,
                        isPlaying = false,
                        animationsEnabled = true,
                        isSeekingState = seeking,
                        onValueChange = {
                            seeking = true
                            position = it * 100_000
                        },
                        onValueChangeFinished = {
                            commits.add(position)
                            seeking = false
                        },
                    )
                }
            }
        }

        val cases = styles.map { it to false } + (ProgressBarStyle.DynamicWaveform to true)
        cases.forEachIndexed { index, (nextStyle, lyrics) ->
            compose.runOnIdle {
                position = 0f
                style = nextStyle
                lyricsMode = lyrics
            }
            val slider = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            slider.performTouchInput {
                down(Offset(width * 0.1f, centerY))
                moveTo(Offset(width * 0.25f, centerY))
                moveTo(center)
            }
            compose.mainClock.advanceTimeBy(300)
            val preview =
                compose.runOnIdle {
                    assertTrue(seeking)
                    formatTime(position.toLong())
                }
            compose.onNodeWithText("44.1 kHz").assertDoesNotExist()
            compose.onNodeWithText(preview).assertIsDisplayed()
            slider.performTouchInput {
                moveTo(centerRight)
                up()
            }
            compose.runOnIdle {
                assertEquals(index + 1, commits.size)
                assertTrue(commits.last() > 90_000f)
            }
            if (lyrics) {
                compose.onNodeWithText("44.1 kHz").assertDoesNotExist()
            } else {
                compose.onNodeWithText("44.1 kHz").assertIsDisplayed()
            }
        }
    }
}
