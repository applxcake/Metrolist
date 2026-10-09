package com.metrolist.android.update

import android.icu.text.RelativeDateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class ReleaseAgeTest {
    private val formatter = RelativeDateTimeFormatter.getInstance(Locale.forLanguageTag("en-US"))
    private val publishedAt = "2026-01-01T12:00:00Z"

    @Test
    fun usesWholeMinutesHoursDaysMonthsAndYears() {
        val cases =
            listOf(
                "2026-01-01T12:00:00Z" to "now",
                "2026-01-01T12:00:59Z" to "now",
                "2026-01-01T12:01:00Z" to "1 minute ago",
                "2026-01-01T12:59:59Z" to "59 minutes ago",
                "2026-01-01T13:00:00Z" to "1 hour ago",
                "2026-01-01T14:00:00Z" to "2 hours ago",
                "2026-01-02T11:59:59Z" to "23 hours ago",
                "2026-01-02T12:00:00Z" to "1 day ago",
                "2026-01-08T12:00:00Z" to "7 days ago",
                "2026-01-31T12:00:00Z" to "30 days ago",
                "2026-02-01T11:59:59Z" to "30 days ago",
                "2026-02-01T12:00:00Z" to "1 month ago",
                "2026-03-01T12:00:00Z" to "2 months ago",
                "2027-01-01T11:59:59Z" to "11 months ago",
                "2027-01-01T12:00:00Z" to "1 year ago",
                "2028-01-01T12:00:00Z" to "2 years ago",
            )
        cases.forEach { (now, expected) ->
            assertEquals(now, expected, formatReleaseAge(publishedAt, Instant.parse(now), formatter))
        }
    }

    @Test
    fun calendarMonthsAndYearsHandleDifferentMonthLengthsAndLeapYears() {
        assertEquals(
            "2 months ago",
            formatReleaseAge("2026-01-31T12:00:00Z", Instant.parse("2026-03-31T12:00:00Z"), formatter),
        )
        assertEquals(
            "1 year ago",
            formatReleaseAge("2023-03-01T12:00:00Z", Instant.parse("2024-03-01T12:00:00Z"), formatter),
        )
        assertEquals(
            "11 months ago",
            formatReleaseAge("2023-03-01T12:00:00Z", Instant.parse("2024-02-29T12:00:00Z"), formatter),
        )
    }

    @Test
    fun usesFullTimestampIncludingItsOffset() {
        assertEquals(
            "2 hours ago",
            formatReleaseAge("2026-01-01T14:00:00+02:00", Instant.parse("2026-01-01T14:00:00Z"), formatter),
        )
    }

    @Test
    fun missingInvalidAndFutureDatesHaveNoRelativeLabel() {
        val now = Instant.parse(publishedAt)
        listOf(null, "", "not-a-date", "2026-01-01", "2026-01-01T12:00:01Z").forEach { date ->
            assertNull(date, formatReleaseAge(date, now, formatter))
        }
    }

    @Test
    fun relativeWordingAndPluralsFollowTheSelectedLocale() {
        val now = Instant.parse("2026-01-01T14:00:00Z")
        val german = RelativeDateTimeFormatter.getInstance(Locale.forLanguageTag("de"))
        val italian = RelativeDateTimeFormatter.getInstance(Locale.forLanguageTag("it"))
        val russian = RelativeDateTimeFormatter.getInstance(Locale.forLanguageTag("ru"))

        assertEquals("vor 2 Stunden", formatReleaseAge(publishedAt, now, german))
        assertEquals("2 ore fa", formatReleaseAge(publishedAt, now, italian))
        assertEquals("2 часа назад", formatReleaseAge(publishedAt, now, russian))
        assertEquals("5 часов назад", formatReleaseAge(publishedAt, now.plusSeconds(3 * 3600L), russian))
    }
}
