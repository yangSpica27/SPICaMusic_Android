package me.spica27.spicamusic.ui.listeningstats

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.PlayStats
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.storage.api.ListeningDay
import me.spica27.spicamusic.storage.api.ListeningFormat
import me.spica27.spicamusic.storage.api.ListeningRank
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.navigation.AppNavigator
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.TextInputDialogRoute
import me.spica27.spicamusic.ui.navigation.rememberAppNavigator
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ListeningStatsPageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ComponentActivity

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

    private val today = LocalDate.of(2026, 12, 18)
    private val stats =
        ListeningStats(
            totals = PlayStats(18_000_000L, 105, 40),
            days = listOf(48L, 74L, 41L, 87L, 50L).mapIndexed { i, m -> ListeningDay(today.toEpochDay() - 4 + i, m * 60000, m * 36000) },
            topSongs = emptyList(),
            formats =
                listOf(
                    ListeningFormat(AudioSourceFormat("FLAC", 96_000, 24, 2), 10_800_000L, false),
                    ListeningFormat(AudioSourceFormat("AAC", 44_100, 0, 2), 7_200_000L, false),
                ),
            comparison = null,
            earliestAvailableDay = null,
            hasIncompleteHistory = false,
            topArtists = listOf(ListeningRank(Artist(1, "Alice", 4), 2, 1_800_000L, 3)),
            topAlbums = listOf(ListeningRank(Album(1, "North", "Alice"), 2, 1_800_000L, 3)),
        )
    private lateinit var navigator: AppNavigator
    private var played: Long? = null
    private var saved = emptyList<Long>()

    private fun track(id: Long) =
        Song(
            mediaStoreId = id,
            path = "",
            displayName = "Track $id",
            artist = "Alice",
            album = "North",
            duration = 180_000L,
            albumId = 1L,
            sort = 0,
            size = 0L,
            like = false,
            mimeType = "audio/flac",
            sampleRate = 96_000,
            bitRate = 0,
            channels = 2,
            digit = 24,
            isIgnore = false,
            sortName = "T",
            codec = "FLAC",
        )

    private fun show(reduced: Boolean = false) {
        val period = mutableStateOf(ListeningPeriod.Week)
        val count = mutableStateOf(false)
        val songs =
            listOf(
                TopSongDisplayItem(43, track(43), 180_000L, 3),
                TopSongDisplayItem(42, null, 150_000L, 2),
                TopSongDisplayItem(41, track(41), 120_000L, 1),
            )
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme {
                    navigator = rememberAppNavigator()
                    CompositionLocalProvider(LocalBackStack provides navigator, LocalReducedMotion provides reduced) {
                        ListeningStatsPage(
                            state =
                                ListeningStatsUiState(
                                    ListeningPeriodDates(period.value, today, today),
                                    ListeningStatsContent.Ready(stats.copy(rankedByCount = count.value), songs),
                                ),
                            onBack = {},
                            selectPeriod = { period.value = it },
                            movePeriod = {},
                            sortByCount = { count.value = it },
                            saveRanking = { _, ids -> saved = ids },
                            playSong = { played = it.mediaStoreId },
                            retry = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun label(id: Int) = compose.onNodeWithText(activity.getString(id))

    @Test
    fun playsRankedSongAndSavesAvailableTracksInOrder() {
        show()
        compose.onRoot().performTouchInput { swipe(Offset(width * 0.9f, height * 0.45f), Offset(width * 0.1f, height * 0.45f)) }
        label(R.string.listening_stats_ranking).assertIsSelected()
        val list = compose.onNodeWithTag("stats_Ranking")
        list.performScrollToNode(hasText("Track 43"))
        compose.onNodeWithText("Track 43").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(43L, played) }
        list.performScrollToNode(hasText(activity.getString(R.string.save_as_playlist)))
        label(R.string.save_as_playlist).performScrollTo().performClick()
        compose.runOnIdle {
            val dialog = navigator.lastOrNull() as TextInputDialogRoute
            dialog.onConfirm("Ranking") { navigator.removeLastOrNull() }
            assertEquals(listOf(43L, 41L), saved)
        }
    }

    @Test
    fun switchesRankingsAndKeepsPeriodAcrossPages() {
        show()
        label(R.string.listening_stats_week).assertIsSelected()
        label(R.string.listening_stats_month).performClick()
        label(R.string.listening_stats_ranking).performClick()
        label(R.string.stats_by_records).performScrollTo().performClick().assertIsSelected()
        label(R.string.music_tab_artists).performScrollTo().performClick()
        compose.onNodeWithTag("stats_Ranking").performScrollToNode(hasText("Alice"))
        compose.onNodeWithText("Alice").performClick()
        compose.runOnIdle { assertEquals(1L, (navigator.lastOrNull() as ArtistDetailRoute).artist.artistId) }
        label(R.string.listening_stats_quality).performClick()
        label(R.string.listening_stats_month).assertIsSelected()
        compose.onNodeWithText("FLAC").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun draggingAcrossChartSelectsAnotherDayWithoutPaging() {
        show()
        val chart = compose.onNodeWithTag("listening_trend")
        chart.performScrollTo()
        val original = chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        chart.performTouchInput { swipe(Offset(width * 0.53f, centerY), Offset(width * 0.07f, centerY)) }
        label(R.string.listening_stats_overview).assertIsSelected()
        org.junit.Assert.assertNotEquals(original, chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
    }

    @Test
    fun codecBarFollowsCodecWhenRankingsReverseAndFormatsDisappear() {
        val flac = mutableStateOf(80L)
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val formats =
                            listOf(
                                ListeningFormat(AudioSourceFormat("FLAC"), flac.value, false),
                                ListeningFormat(AudioSourceFormat("AAC"), 100L - flac.value, false),
                            ).filter { it.playedDuration > 0L }
                        ListeningQuality(
                            dates = ListeningPeriodDates(ListeningPeriod.Week, today, today),
                            stats = stats.copy(totals = PlayStats(100L, 2, 2), formats = formats),
                        )
                    }
                }
            }
        }

        fun bar() = compose.onNodeWithTag("listening_codec_bar").captureToImage().asAndroidBitmap()
        compose.mainClock.advanceTimeBy(32)
        val initial = bar()
        val y = initial.height / 2
        val flacColor = initial.getPixel(initial.width / 10, y)
        val aacColor = initial.getPixel(initial.width * 9 / 10, y)
        assertNotEquals(flacColor, aacColor)

        fun flacShare(): Float {
            val image = bar()
            return (0 until image.width).count { image.getPixel(it, y) == flacColor }.toFloat() / image.width
        }
        assertEquals(0.8f, flacShare(), 0.02f)
        compose.runOnIdle { flac.value = 20L }
        // 首次重组和绘制可能跨越多帧。采样多个中间帧，验证确实发生了连续收缩。
        val samples =
            List(12) {
                compose.mainClock.advanceTimeByFrame()
                flacShare()
            }
        assertTrue("Expected intermediate widths: $samples", samples.filter { it in 0.22f..0.78f }.distinct().size >= 2)
        assertTrue("Expected decreasing widths: $samples", samples.zipWithNext().all { (a, b) -> b <= a + 0.01f })
        compose.mainClock.advanceTimeBy(350)
        assertEquals(0.2f, flacShare(), 0.02f)
        assertEquals(aacColor, bar().getPixel(initial.width / 2, y))
        compose.runOnIdle { flac.value = 0L }
        val removal =
            List(8) {
                compose.mainClock.advanceTimeBy(64)
                flacShare()
            }
        assertEquals(0f, removal.last(), 0.01f)
        assertEquals(aacColor, bar().getPixel(initial.width / 10, y))
    }

    @Test
    fun calendarAndPeriodSwitchWithReducedMotion() {
        show(reduced = true)
        label(R.string.listening_stats_month).performClick()
        val overview = compose.onNodeWithTag("stats_Overview")
        overview.performScrollToNode(hasText(activity.getString(R.string.stats_calendar)))
        label(R.string.stats_calendar).performScrollTo().performClick()
        label(R.string.stats_bars).assertIsDisplayed()
        label(R.string.stats_bars).performClick()
        compose.onNodeWithTag("listening_trend").performScrollTo().assertIsDisplayed()
    }
}
