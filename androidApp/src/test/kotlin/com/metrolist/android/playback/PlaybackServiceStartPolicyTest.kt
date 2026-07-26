package com.metrolist.android.playback

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackServiceStartPolicyTest {
    @Test
    fun ignoresBlockedMediaButtonForegroundStart() {
        assertTrue(
            isBlockedMediaButtonForegroundStart(
                action = Intent.ACTION_MEDIA_BUTTON,
                errorClassName = "android.app.ForegroundServiceStartNotAllowedException",
                isSecurityException = false,
                errorMessage = "Service.startForeground() not allowed",
            ),
        )
        assertTrue(
            isBlockedMediaButtonForegroundStart(
                action = Intent.ACTION_MEDIA_BUTTON,
                errorClassName = SecurityException::class.java.name,
                isSecurityException = true,
                errorMessage = "Permission Denial: startForeground() not allowed",
            ),
        )
    }

    @Test
    fun doesNotHideUnrelatedSecurityFailures() {
        assertFalse(
            isBlockedMediaButtonForegroundStart(
                action = "action_play",
                errorClassName = "android.app.ForegroundServiceStartNotAllowedException",
                isSecurityException = false,
                errorMessage = "Service.startForeground() not allowed",
            ),
        )
        assertFalse(
            isBlockedMediaButtonForegroundStart(
                action = Intent.ACTION_MEDIA_BUTTON,
                errorClassName = SecurityException::class.java.name,
                isSecurityException = true,
                errorMessage = "Permission Denial: unrelated operation",
            ),
        )
        assertFalse(
            isBlockedMediaButtonForegroundStart(
                action = Intent.ACTION_MEDIA_BUTTON,
                errorClassName = IllegalStateException::class.java.name,
                isSecurityException = false,
                errorMessage = "Unrelated failure",
            ),
        )
    }
}
