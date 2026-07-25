/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.sanitizeAuthUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AuthState {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var accountInfoJob: Job? = null
    private var accountInfoGeneration = 0L

    var callbacks: AuthCallbacks? = null

    val isSignedIn: Boolean
        get() = AuthManager().isLoggedIn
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
        GlobalInnerTube.instance.useLoginForBrowse = true
        Settings.shared.useLoginForBrowse = true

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
        GlobalInnerTube.instance.useLoginForBrowse = Settings.shared.useLoginForBrowse

        if (isSignedIn) {
            GlobalYouTubeRepository.instance.setCookie(cookies)
            profilePicUrl = Settings.shared.accountThumbnail
            fetchAccountInfo()
            PlayerState.refreshHistory()
            callbacks?.onLibraryDataRefreshNeeded()
        }

        callbacks?.onHomeDataRefreshNeeded()
    }

    fun fetchAccountInfo() {
        val generation = ++accountInfoGeneration
        accountInfoJob?.cancel()
        accountInfoJob =
            scope.launch {
                try {
                    val info = GlobalYouTubeRepository.instance.getAccountInfo()
                    if (info != null && generation == accountInfoGeneration && isSignedIn) {
                        profilePicUrl = info.thumbnailUrl
                        Settings.shared.accountName = info.name.takeUnless { it == "Unknown" }.orEmpty()
                        Settings.shared.accountEmail = info.email.orEmpty()
                        Settings.shared.accountChannelHandle = info.channelHandle.orEmpty()
                        Settings.shared.accountThumbnail = info.thumbnailUrl ?: ""
                    }
                } catch (_: Exception) {
                }
            }
    }

    suspend fun signOut(): Throwable? {
        accountInfoGeneration++
        accountInfoJob?.cancel()
        accountInfoJob = null
        val cleanupFailure = withContext(Dispatchers.IO) { AuthManager().clearAllCredentials().exceptionOrNull() }
        profilePicUrl = null
        callbacks?.onSignOut()
        return cleanupFailure
    }
}
