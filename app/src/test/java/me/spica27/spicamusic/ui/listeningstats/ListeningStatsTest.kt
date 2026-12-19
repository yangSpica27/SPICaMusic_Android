package me.spica27.spicamusic.ui.listeningstats

import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.PlayStats
import me.spica27.spicamusic.storage.api.ListeningDay
import me.spica27.spicamusic.storage.api.ListeningFormat
import me.spica27.spicamusic.storage.api.ListeningStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ListeningStatsTest {
    @Test
    fun habitsIgnoreMissingHistoryAndBreakStreaksOnGapsAndSilentDays() {
        val days =
            listOf(
                ListeningDay(1, 120L),
                ListeningDay(3, 60L),
                ListeningDay(4, 240L),
                ListeningDay(5, 0L),
                ListeningDay(6, 60L),
            )
        val habits = listeningHabits(days)
        assertEquals(120L, habits.activeAverage)
        assertEquals(2, habits.longestStreak)
        assertEquals(days[2], habits.peak)
        assertNull(listeningHabits(emptyList()).peak)
    }

    @Test
    fun losslessShareWeightsByListeningTimeAndLeavesSilentMonthsBlank() {
        val today = LocalDate.of(2026, 4, 14)
        val jan = today.withDayOfYear(1).toEpochDay()
        val stats =
            emptyStats.copy(
                days = listOf(ListeningDay(jan, 30, 30), ListeningDay(jan + 1, 90, 0), ListeningDay(jan + 65, 20, 0)),
            )
        val buckets = stats.toBuckets(ListeningPeriodDates(ListeningPeriod.Year, today, today), losslessShare = true)
        assertEquals(2500L, buckets[0].duration)
        assertNull(buckets[1].duration)
        assertEquals(0L, buckets[2].duration)
        assertNull(buckets.last().duration)
    }

    @Test
    fun monthComparisonUsesCompletedDaysAndFitsTheShorterMonth() {
        val today = LocalDate.of(2024, 3, 31)
        val dates = ListeningPeriodDates(ListeningPeriod.Month, today, today)
        val (current, previous) = checkNotNull(dates.comparisonRanges())

        assertEquals(29L, current.untilDay - current.fromDay)
        assertEquals(29L, previous.untilDay - previous.fromDay)
        assertEquals(LocalDate.of(2024, 3, 30).toEpochDay(), current.untilDay)
        assertEquals(LocalDate.of(2024, 3, 1).toEpochDay(), previous.untilDay)
        assertEquals(today.plusDays(1).toEpochDay(), dates.range.untilDay)
    }

    @Test
    fun trendDistinguishesMissingHistoryFromSilentDays() {
        val today = LocalDate.of(2026, 11, 5)
        val firstDay = today.withDayOfMonth(3).toEpochDay()
        val stats =
            emptyStats.copy(
                days = listOf(ListeningDay(firstDay, 10L)),
                earliestAvailableDay = firstDay,
                hasIncompleteHistory = true,
            )
        val buckets = stats.toBuckets(ListeningPeriodDates(ListeningPeriod.Month, today, today))

        assertEquals(30, buckets.size)
        assertNull(buckets[1].duration)
        assertEquals(10L, buckets[2].duration)
        assertEquals(0L, buckets[3].duration)
        assertNotNull(buckets[4].duration)
        assertNull(buckets[5].duration)
    }

    @Test
    fun allTimeIncludesRecordedDatesAfterTheClockWasSetBack() {
        val today = LocalDate.of(2026, 12, 31)
        val recordedDay = today.plusDays(1)
        val dates = ListeningPeriodDates(ListeningPeriod.All, today, today)
        val stats = emptyStats.copy(days = listOf(ListeningDay(recordedDay.toEpochDay(), 10L)))

        assertTrue(recordedDay.toEpochDay() < dates.range.untilDay)
        assertEquals(ListeningBucket(recordedDay, 10L), stats.toBuckets(dates).single())
    }

    @Test
    fun qualityUsesTotalListeningTimeAndKeepsPrunedDurationUnknown() {
        val stats =
            emptyStats.copy(
                totals = PlayStats(totalPlayedDuration = 100L),
                formats =
                    listOf(
                        ListeningFormat(AudioSourceFormat("FLAC", 96_000, 24, 2), 39L, estimated = false),
                        ListeningFormat(AudioSourceFormat("ALAC", 44_100, 0, 2), 30L, estimated = true),
                        ListeningFormat(AudioSourceFormat("MP3", 44_100, 0, 2), 21L, estimated = false),
                        ListeningFormat(AudioSourceFormat(), 3L, estimated = false),
                    ),
            )
        val quality = stats.toQualityData()

        assertEquals(100L, quality.total)
        assertEquals(69L, quality.lossless)
        assertEquals(39L, quality.hiRes)
        assertEquals(10L, quality.codecs[""])
        assertEquals(mapOf(ListeningSpec(96_000, 24) to 39L), quality.specs)
        assertTrue(quality.estimated)
        assertTrue(quality.hasIncompleteSpecs)
    }

    private val emptyStats =
        ListeningStats(PlayStats(), emptyList(), emptyList(), emptyList(), null, null, hasIncompleteHistory = false)
}
