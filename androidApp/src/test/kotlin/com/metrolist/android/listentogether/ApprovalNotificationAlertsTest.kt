package com.metrolist.android.listentogether

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalNotificationAlertsTest {
    @Test
    fun burstsAndReopeningTheRoomDoNotRepeatAlerts() {
        val alerts = ApprovalNotificationAlerts()
        assertTrue(alerts.shouldAlert(setOf("room/a"), false, 0))
        assertFalse(alerts.shouldAlert(setOf("room/a", "room/b"), false, 1))
        assertFalse(alerts.shouldAlert(setOf("room/a", "room/b"), true, 20_000))
        assertFalse(alerts.shouldAlert(setOf("room/a", "room/b"), false, 21_000))
        assertTrue(alerts.shouldAlert(setOf("room/a", "room/b", "room/c"), false, 22_000))
        assertFalse(alerts.shouldAlert(setOf("room/d"), true, 40_000))
        assertFalse(alerts.shouldAlert(setOf("room/d"), false, 41_000))
        assertTrue(alerts.shouldAlert(setOf("new-room/a"), false, 42_000))
    }
}
