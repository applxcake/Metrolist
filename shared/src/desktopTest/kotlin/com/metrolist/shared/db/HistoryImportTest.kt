package com.metrolist.shared.db

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryImportTest {
    @Test
    fun yearFirstMonthHeadingsUseLocalizedPatterns() {
        val now = Instant.parse("2026-10-04T12:00:00Z").toEpochMilli()
        val september = Instant.parse("2026-09-01T00:00:00Z").toEpochMilli()
        for ((tag, heading) in listOf("ja" to "2026年9月", "zh" to "2026年9月", "ko" to "2026년 9월")) {
            assertEquals(september, estimateHistoryPlayedAtMs(heading, 0, now, Locale.forLanguageTag(tag), ZoneId.of("UTC")))
        }
    }

    @Test
    fun requestLocaleWinsOverAppLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMAN)
            val now = Instant.parse("2026-10-04T12:00:00Z").toEpochMilli()
            assertEquals(now, estimateHistoryPlayedAtMs("Dzisiaj", 0, now, Locale.forLanguageTag("pl")))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun localizedHeadingsAndMonthsUseContentLocale() {
        val now = Instant.parse("2026-10-04T12:00:00Z").toEpochMilli()
        val utc = ZoneId.of("UTC")
        for ((locale, today, yesterday) in listOf(
            Triple(Locale.GERMAN, "Heute", "Gestern"),
            Triple(Locale.forLanguageTag("pl"), "Dzisiaj", "Wczoraj"),
        )) {
            assertEquals(now, estimateHistoryPlayedAtMs(today, 0, now, locale, utc))
            assertEquals(now - 86_400_000L, estimateHistoryPlayedAtMs(yesterday, 0, now, locale, utc))
            assertNull(estimateHistoryPlayedAtMs("unknown", 0, now, locale, utc))
        }
        val september = Instant.parse("2026-09-01T00:00:00Z").toEpochMilli()
        assertEquals(september, estimateHistoryPlayedAtMs("September 2026", 0, now, Locale.GERMAN, utc))
        assertEquals(september, estimateHistoryPlayedAtMs("wrzesień 2026", 0, now, Locale.forLanguageTag("pl"), utc))
        assertEquals(now - 86_400_000L, estimateHistoryPlayedAtMs("1 day ago", 0, now, Locale.ENGLISH, utc))
        assertEquals(now - 86_400_000L, estimateHistoryPlayedAtMs("vor 1 Tag", 0, now, Locale.GERMAN, utc))
        assertEquals(now - 2 * 86_400_000L, estimateHistoryPlayedAtMs("vorgestern", 0, now, Locale.GERMAN, utc))
        assertEquals(now - 120_000L, estimateHistoryPlayedAtMs("vor 2 Minuten", 0, now, Locale.GERMAN, utc))
    }

    @Test
    fun unknownHistoryDatesAreNotInvented() {
        val now = 2_000_000_000_000L
        listOf(
            "",
            " ",
            "History",
            "Earlier",
            "unrecognized date",
            "最近",
            "some day",
            "Today’s picks",
            "999999999999999999999 years ago",
            "9999999999 years ago",
        ).forEach {
            assertNull(estimateHistoryPlayedAtMs(it, 0, now, Locale.ENGLISH))
        }
        assertEquals(now - 1000L, estimateHistoryPlayedAtMs("Today", 1, now, Locale.ENGLISH))
    }

    @Test
    fun relativeHistoryEstimatesRetainDesktopAndAndroidSharedSemantics() {
        val now = 2_000_000_000_000L
        assertEquals(now - 2 * 60_000L - 1000L, estimateHistoryPlayedAtMs("2 minutes ago", 1, now, Locale.ENGLISH))
        assertEquals(now - 86_400_000L, estimateHistoryPlayedAtMs("yesterday", 0, now, Locale.ENGLISH))
        assertEquals(now - 10 * 86_400_000L, estimateHistoryPlayedAtMs("last week", 0, now, Locale.ENGLISH))
        assertEquals(now - 15 * 86_400_000L, estimateHistoryPlayedAtMs("this month", 0, now, Locale.ENGLISH))
    }
}
