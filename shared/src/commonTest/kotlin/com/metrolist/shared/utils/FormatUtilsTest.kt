package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FormatUtilsTest {
    @Test
    fun formatDurationHidesLeadingZeroUnitsForSleepTimer() {
        assertEquals("01:02:03", formatDuration(3_723_000L, hideLeadingZeroUnits = true))
        assertEquals("02:03", formatDuration(123_000L, hideLeadingZeroUnits = true))
        assertEquals("03", formatDuration(3_000L, hideLeadingZeroUnits = true))
        assertEquals("00", formatDuration(0L, hideLeadingZeroUnits = true))
    }

    @Test
    fun formatDurationAndQueueDurationUseMinutesUntilAnHourAndDashesWhenUnknown() {
        assertEquals("1:02:03", formatDuration(3_723_000L))
        assertEquals("1:05:00", formatDuration(3_900_000L))
        assertEquals("3:30", formatDuration(210_000L))
        assertEquals("0:00", formatDuration(-1L))
        assertEquals("3:30", formatQueueDuration(210_000L))
        assertEquals("--:--", formatQueueDuration(0L))
        assertEquals("--:--", formatQueueDuration(null))
    }

    @Test
    fun formatPlaybackSpeedFormatsTwoDecimals() {
        val speedOne = formatPlaybackSpeed(1.0f)
        assertTrue(speedOne.length >= 4)
        assertTrue(speedOne.startsWith("1") && speedOne.endsWith("00"))

        val speedOnePointTwentyFive = formatPlaybackSpeed(1.25f)
        assertTrue(speedOnePointTwentyFive.startsWith("1") && speedOnePointTwentyFive.endsWith("25"))

        val speedZeroPointSevenFive = formatPlaybackSpeed(0.75f)
        assertTrue(speedZeroPointSevenFive.startsWith("0") && speedZeroPointSevenFive.endsWith("75"))

        val speedDouble = formatPlaybackSpeed(1.5)
        assertTrue(speedDouble.startsWith("1") && speedDouble.endsWith("50"))
    }

    @Test
    fun formatPlaybackPitchAddsSignForPositiveSemitones() {
        assertEquals("+3", formatPlaybackPitch(3))
        assertEquals("-3", formatPlaybackPitch(-3))
        assertEquals("0", formatPlaybackPitch(0))
    }

    @Test
    fun playbackPitchConvertsToSemitonesAndBack() {
        assertEquals(0, playbackPitchToSemitones(1f))
        assertEquals(-12, playbackPitchToSemitones(0.5f))
        assertEquals(12, playbackPitchToSemitones(2f))
        assertEquals(12, playbackPitchToSemitones(4f))
        assertEquals(0.5f, semitonesToPlaybackPitch(-12))
        assertEquals(1f, semitonesToPlaybackPitch(0))
        assertEquals(2f, semitonesToPlaybackPitch(12))
        assertEquals(2f, semitonesToPlaybackPitch(24))
        for (semitones in -12..12) {
            assertEquals(semitones, playbackPitchToSemitones(semitonesToPlaybackPitch(semitones)))
        }
    }

    @Test
    fun formatLoudnessFormatsTwoDecimals() {
        val loudnessFloat = formatLoudness(-7.523456f)
        assertTrue(loudnessFloat.startsWith("-7") && loudnessFloat.endsWith("52"))

        val loudnessDouble = formatLoudness(-9.876543)
        assertTrue(loudnessDouble.startsWith("-9") && loudnessDouble.endsWith("88"))
        assertEquals("-0${localeDecimalSeparator()}50", formatLoudness(-0.5))
    }

    @Test
    fun formatFileSizeFormatsProperly() {
        assertEquals("500 B", formatFileSize(500))
        assertEquals("1${localeDecimalSeparator()}5 KB", formatFileSize(1536))
    }
}
