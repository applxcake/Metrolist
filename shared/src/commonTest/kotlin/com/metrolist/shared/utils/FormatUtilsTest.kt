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
    fun normalizePlaybackTempoCoercesToSupportedRange() {
        assertEquals(1f, normalizePlaybackTempo(1f))
        assertEquals(0.5f, normalizePlaybackTempo(0f))
        assertEquals(2f, normalizePlaybackTempo(10f))
        assertEquals(null, normalizePlaybackTempo(Float.NaN))
        assertEquals(null, normalizePlaybackTempo(Float.POSITIVE_INFINITY))
        assertEquals(null, normalizePlaybackTempo(Float.NEGATIVE_INFINITY))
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
    fun fileSizeUsesSuppliedUnitsAtEveryBinaryBoundary() {
        val units = FileSizeUnits("o", "ko", "Mo", "Go", "To")
        val cases =
            listOf(
                0L to "0 o",
                1L to "1 o",
                1023L to "1023 o",
                1024L to "1 ko",
                1024L * 1024 to "1 Mo",
                1024L * 1024 * 1024 to "1 Go",
                1024L * 1024 * 1024 * 1024 to "1 To",
                1536L to "1${localeDecimalSeparator()}5 ko",
                -1536L to "-1${localeDecimalSeparator()}5 ko",
                -500L to "-500 o",
                Long.MIN_VALUE to "-8388608 To",
                Long.MAX_VALUE to "8388608 To",
            )
        cases.forEach { (bytes, expected) -> assertEquals(expected, formatFileSize(bytes, units)) }
    }

    @Test
    fun fileSizeRoundsToOneDecimalAndOmitsTrailingZeros() {
        val units = FileSizeUnits("Б", "кБ", "МБ", "ГБ", "ТБ")
        assertEquals("1${localeDecimalSeparator()}1 кБ", formatFileSize(1126L, units))
        assertEquals("2 кБ", formatFileSize(2048L, units))
        assertEquals("1${localeDecimalSeparator()}3 кБ", formatFileSize(1280L, units))
        assertEquals("-1${localeDecimalSeparator()}3 кБ", formatFileSize(-1280L, units))
    }
}
