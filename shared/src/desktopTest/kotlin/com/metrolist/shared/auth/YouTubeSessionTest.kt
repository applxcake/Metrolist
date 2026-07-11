package com.metrolist.shared.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YouTubeSessionTest {
    @Test
    fun onlyUnauthorizedAccountResponseExpiresSession() {
        assertTrue(isExpiredYouTubeSessionResponse(401, hasAuthenticatedSession = true))
        assertFalse(isExpiredYouTubeSessionResponse(401, hasAuthenticatedSession = false))
        assertFalse(isExpiredYouTubeSessionResponse(400, hasAuthenticatedSession = true))
        assertFalse(isExpiredYouTubeSessionResponse(403, hasAuthenticatedSession = true))
        assertFalse(isExpiredYouTubeSessionResponse(429, hasAuthenticatedSession = true))
        assertFalse(isExpiredYouTubeSessionResponse(500, hasAuthenticatedSession = true))
    }

    @Test
    fun expiredSessionNoticeCanBeConsumed() {
        YouTubeSessionState.notifyExpiredSession()
        try {
            assertTrue(YouTubeSessionState.showExpiredSessionNotice)
            YouTubeSessionState.dismissExpiredSessionNotice()
            assertFalse(YouTubeSessionState.showExpiredSessionNotice)
        } finally {
            YouTubeSessionState.dismissExpiredSessionNotice()
        }
    }
}
