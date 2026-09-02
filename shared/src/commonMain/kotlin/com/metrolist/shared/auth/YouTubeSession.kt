package com.metrolist.shared.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger

object YouTubeSessionState {
    var showExpiredSessionNotice by mutableStateOf(false)
        private set

    internal fun notifyExpiredSession() {
        showExpiredSessionNotice = true
    }

    fun dismissExpiredSessionNotice() {
        showExpiredSessionNotice = false
    }
}

internal fun isExpiredYouTubeSessionResponse(
    statusCode: Int,
    hasAuthenticatedSession: Boolean,
): Boolean = statusCode == 401 && hasAuthenticatedSession

internal fun invalidateYouTubeSession(innerTube: InnerTube) {
    clearStoredYouTubeSession()
    innerTube.replaceSession(
        cookie = null,
        visitorData = null,
        dataSyncId = null,
        authUser = "0",
        useLoginForBrowse = false,
    )
}

internal fun invalidateYouTubeSessionIfCurrent(
    innerTube: InnerTube,
    expectedSession: InnerTube.SessionSnapshot,
): Boolean {
    if (!innerTube.clearSessionIfMatches(expectedSession)) return false
    if (Settings.shared.innerTubeCookie.trim() == expectedSession.cookie.orEmpty()) {
        clearStoredYouTubeSession()
    }
    return true
}

private fun clearStoredYouTubeSession() {
    YtLogger
        .w("YouTubeSession", "Clearing stored YouTube session data from Settings")
    Settings.shared.innerTubeCookie = ""
    Settings.shared.visitorData = ""
    Settings.shared.dataSyncId = ""
    Settings.shared.innerTubeAuthUser = "0"
    Settings.shared.accountName = ""
    Settings.shared.accountEmail = ""
    Settings.shared.accountChannelHandle = ""
    Settings.shared.accountThumbnail = ""
    Settings.shared.useLoginForBrowse = false
    Settings.shared.lastLibraryRefreshEpoch = 0L
    Settings.shared.lastLibraryRefreshAccount = ""
    Settings.shared.lastRemoteLibraryItemKeysJson = "[]"
    Settings.shared.pendingRemoteLibraryRemovalKeysJson = "[]"
    Settings.shared.queuedYouTubeHistoryJson = ""
}
