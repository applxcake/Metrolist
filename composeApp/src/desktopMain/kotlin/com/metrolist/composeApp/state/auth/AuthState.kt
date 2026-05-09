/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state
import com.metrolist.shared.settings.Settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

object AuthState {
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    var callbacks: AuthCallbacks? = null

    var isSignedIn by mutableStateOf(false)
    var profilePicUrl by mutableStateOf<String?>(null)

    fun updateAuth(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
    ) {
        Settings.shared.settings.putString("COOKIES", cookie)
        Settings.shared.settings.putString("VISITOR_DATA", visitorData)
        Settings.shared.settings.putString("DATASYNC_ID", dataSyncId)

        GlobalYouTubeRepository.instance.setCookie(cookie)
        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        isSignedIn = true
        callbacks?.onSignInRequested(false)
        fetchAccountInfo()
        callbacks?.onHomeDataRefreshNeeded()
        callbacks?.onLibraryDataRefreshNeeded()
    }

    fun loadSession() {
        val cookies = Settings.shared.settings.getStringOrNull("COOKIES")
        val visitorData = Settings.shared.settings.getStringOrNull("VISITOR_DATA")
        val dataSyncId = Settings.shared.settings.getStringOrNull("DATASYNC_ID")

        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        if (cookies != null) {
            GlobalYouTubeRepository.instance.setCookie(cookies)
            isSignedIn = true
            profilePicUrl = Settings.shared.settings.getStringOrNull("PFP_URL")
            fetchAccountInfo()
            callbacks?.onLibraryDataRefreshNeeded()
        }

        callbacks?.onHomeDataRefreshNeeded()
    }

    fun fetchAccountInfo() {
        scope.launch {
            try {
                val info = GlobalYouTubeRepository.instance.getAccountInfo()
                if (info != null) {
                    profilePicUrl = info.thumbnailUrl
                    Settings.shared.settings.putString("PFP_URL", info.thumbnailUrl ?: "")
                }
            } catch (_: Exception) {
            }
        }
    }

    fun signOut() {
        Settings.shared.settings.remove("COOKIES")
        Settings.shared.settings.remove("VISITOR_DATA")
        Settings.shared.settings.remove("DATASYNC_ID")
        Settings.shared.settings.remove("PFP_URL")
        isSignedIn = false
        GlobalYouTubeRepository.instance.setCookie(null)
        GlobalInnerTube.instance.visitorData = null
        GlobalInnerTube.instance.dataSyncId = null
        profilePicUrl = null
        callbacks?.onSignOut()
    }
}
