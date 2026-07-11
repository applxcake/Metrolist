/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.sanitizeAuthUser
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
        authUser: String = Settings.shared.innerTubeAuthUser,
        refreshData: Boolean = true,
    ) {
        val sanitizedCookie = sanitizeCookieString(cookie)
        Settings.shared.innerTubeCookie = sanitizedCookie
        Settings.shared.visitorData = visitorData
        Settings.shared.dataSyncId = dataSyncId
        Settings.shared.innerTubeAuthUser = sanitizeAuthUser(authUser)

        GlobalYouTubeRepository.instance.setCookie(sanitizedCookie)
        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId
        GlobalInnerTube.instance.authUser = Settings.shared.innerTubeAuthUser

        isSignedIn = true
        callbacks?.onSignInRequested(false)
        fetchAccountInfo()
        PlayerState.refreshHistory()
        if (refreshData) {
            callbacks?.onHomeDataRefreshNeeded()
            callbacks?.onLibraryDataRefreshNeeded()
        }
    }

    fun loadSession() {
        val cookies = Settings.shared.innerTubeCookie
        val visitorData = Settings.shared.visitorData
        val dataSyncId = Settings.shared.dataSyncId
        val authUser = Settings.shared.innerTubeAuthUser

        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId
        GlobalInnerTube.instance.authUser = authUser

        if (cookies.isNotEmpty()) {
            GlobalYouTubeRepository.instance.setCookie(cookies)
            isSignedIn = true
            profilePicUrl = Settings.shared.accountThumbnail
            fetchAccountInfo()
            PlayerState.refreshHistory()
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
                    Settings.shared.accountThumbnail = info.thumbnailUrl ?: ""
                }
            } catch (_: Exception) {
            }
        }
    }

    fun signOut() {
        Settings.shared.innerTubeCookie = ""
        Settings.shared.visitorData = ""
        Settings.shared.accountThumbnail = ""
        Settings.shared.dataSyncId = ""
        Settings.shared.innerTubeAuthUser = "0"
        isSignedIn = false
        GlobalYouTubeRepository.instance.setCookie(null)
        GlobalInnerTube.instance.visitorData = null
        GlobalInnerTube.instance.dataSyncId = null
        GlobalInnerTube.instance.authUser = "0"
        profilePicUrl = null
        callbacks?.onSignOut()
    }
}
