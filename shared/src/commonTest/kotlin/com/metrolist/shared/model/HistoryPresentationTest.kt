package com.metrolist.shared.model

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class HistoryPresentationTest {
    private val utc = TimeZone.UTC
    private val now = Instant.parse("2026-08-20T12:00:00Z").toEpochMilliseconds()

    @Test
    fun groupsRelativeDatesAtTheirBoundaries() {
        assertEquals(HistoryDateBucket.TODAY, bucket("2026-08-20T00:00:00Z"))
        assertEquals(HistoryDateBucket.YESTERDAY, bucket("2026-08-19T12:00:00Z"))
        assertEquals(HistoryDateBucket.THIS_WEEK, bucket("2026-08-14T12:00:00Z"))
        assertEquals(HistoryDateBucket.LAST_WEEK, bucket("2026-08-13T12:00:00Z"))
        assertEquals(HistoryDateBucket.MONTH, bucket("2026-08-06T12:00:00Z"))
    }

    private fun bucket(timestamp: String) = historyDateBucket(Instant.parse(timestamp).toEpochMilliseconds(), now, utc)
}
