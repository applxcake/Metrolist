/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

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

    var isSignedIn by mutableStateOf(false)
    var profilePicUrl by mutableStateOf<String?>(null)

    fun updateAuth(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
    ) {
        AppSettings.settings.putString("COOKIES", cookie)
        AppSettings.settings.putString("VISITOR_DATA", visitorData)
        AppSettings.settings.putString("DATASYNC_ID", dataSyncId)

        GlobalYouTubeRepository.instance.setCookie(cookie)
        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        isSignedIn = true
        UiState.showSignIn = false
        fetchAccountInfo()
        HomeState.fetchHomeData()
        HomeState.fetchLibraryData()
    }

    fun loadSession() {
        val cookies = AppSettings.settings.getStringOrNull("COOKIES")
        val visitorData = AppSettings.settings.getStringOrNull("VISITOR_DATA")
        val dataSyncId = AppSettings.settings.getStringOrNull("DATASYNC_ID")

        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        if (cookies != null) {
            GlobalYouTubeRepository.instance.setCookie(cookies)
            isSignedIn = true
            profilePicUrl = AppSettings.settings.getStringOrNull("PFP_URL")
            fetchAccountInfo()
            HomeState.fetchLibraryData()
        }

        HomeState.fetchHomeData()
    }

    fun fetchAccountInfo() {
        scope.launch {
            try {
                val info = GlobalYouTubeRepository.instance.getAccountInfo()
                if (info != null) {
                    profilePicUrl = info.thumbnailUrl
                    AppSettings.settings.putString("PFP_URL", info.thumbnailUrl ?: "")
                }
            } catch (_: Exception) {
            }
        }
    }

    fun signOut() {
        AppSettings.settings.remove("COOKIES")
        AppSettings.settings.remove("VISITOR_DATA")
        AppSettings.settings.remove("DATASYNC_ID")
        AppSettings.settings.remove("PFP_URL")
        isSignedIn = false
        GlobalYouTubeRepository.instance.setCookie(null)
        GlobalInnerTube.instance.visitorData = null
        GlobalInnerTube.instance.dataSyncId = null
        profilePicUrl = null
        HomeState.homePageData = HomePageData()
        HomeState.librarySections = emptyMap()
        HomeState.fetchHomeData()
    }
}
