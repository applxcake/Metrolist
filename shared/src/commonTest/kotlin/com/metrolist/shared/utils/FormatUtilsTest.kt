package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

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
    fun playbackPitchConvertsToSemitonesAndBack() {
        assertEquals(0f, playbackPitchToSemitones(1f))
        assertEquals(-12f, playbackPitchToSemitones(0.5f))
        assertEquals(12f, playbackPitchToSemitones(2f))
        assertEquals(12f, playbackPitchToSemitones(4f))
        assertEquals(-12f, playbackPitchToSemitones(0.25f))
        assertEquals(0.5f, semitonesToPlaybackPitch(-12f))
        assertEquals(1f, semitonesToPlaybackPitch(0f))
        assertEquals(2f, semitonesToPlaybackPitch(12f))
        assertEquals(2f, semitonesToPlaybackPitch(24f))
        assertEquals(0.5f, semitonesToPlaybackPitch(-24f))
        for (step in -240..240) {
            val semitones = step / 20f
            assertEquals(semitones, playbackPitchToSemitones(semitonesToPlaybackPitch(semitones)), 0.00001f)
        }
    }

    @Test
    fun playbackPitchFormatsSignedFractionalSemitonesWithSpeedPrecision() {
        val separator = localeDecimalSeparator()
        assertEquals("+1${separator}25", formatPlaybackPitch(1.25f))
        assertEquals("-0${separator}05", formatPlaybackPitch(-0.05f))
        assertEquals("0${separator}00", formatPlaybackPitch(0f))
        assertEquals("+12${separator}00", formatPlaybackPitch(12f))
        assertEquals("-12${separator}00", formatPlaybackPitch(-12f))
        assertEquals("0${separator}00", formatPlaybackPitch(-0.001f))
        assertEquals("0${separator}00", formatPlaybackPitch(0.001f))
        assertEquals("+1${separator}25", formatPlaybackPitch(1.249999f))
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
    fun fileSizeUsesSuppliedUnitsAtEveryBinaryBoundary() {
        val units = FileSizeUnits("o", "ko", "Mo", "Go", "To")
        val cases =
            listOf(
                0L to "0\u00a0o",
                1L to "1\u00a0o",
                1023L to "1023\u00a0o",
                1024L to "1\u00a0ko",
                1024L * 1024 to "1\u00a0Mo",
                1024L * 1024 * 1024 to "1\u00a0Go",
                1024L * 1024 * 1024 * 1024 to "1\u00a0To",
                1536L to "1${localeDecimalSeparator()}5\u00a0ko",
                -1536L to "-1${localeDecimalSeparator()}5\u00a0ko",
                -500L to "-500\u00a0o",
                Long.MIN_VALUE to "-8388608\u00a0To",
                Long.MAX_VALUE to "8388608\u00a0To",
            )
        cases.forEach { (bytes, expected) -> assertEquals(expected, formatFileSize(bytes, units)) }
    }

    @Test
    fun fileSizeRoundsToOneDecimalAndOmitsTrailingZeros() {
        val units = FileSizeUnits("Б", "кБ", "МБ", "ГБ", "ТБ")
        assertEquals("1${localeDecimalSeparator()}1\u00a0кБ", formatFileSize(1126L, units))
        assertEquals("2\u00a0кБ", formatFileSize(2048L, units))
        assertEquals("1${localeDecimalSeparator()}3\u00a0кБ", formatFileSize(1280L, units))
        assertEquals("-1${localeDecimalSeparator()}3\u00a0кБ", formatFileSize(-1280L, units))
    }
}
