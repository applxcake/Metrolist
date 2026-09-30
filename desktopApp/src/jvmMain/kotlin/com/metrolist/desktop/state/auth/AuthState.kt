/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.content.HomeState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.innertubex.utils.sanitizeCookieString
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.playlist.LibraryDeletionTracker
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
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

    val isSignedIn: Boolean
        get() = AuthManager().isLoggedIn
    var profilePicUrl by mutableStateOf<String?>(null)

    fun updateAuth(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String = Settings.shared.innerTubeAuthUser,
        accountInfo: AccountInfo? = null,
        refreshData: Boolean = true,
    ) {
        LibraryDeletionTracker.clear()
        val sanitizedCookie = sanitizeCookieString(cookie)
        val sanitizedAuthUser = sanitizeAuthUser(authUser)
        val accountChanged =
            sanitizedCookie != Settings.shared.innerTubeCookie ||
                dataSyncId != Settings.shared.dataSyncId ||
                sanitizedAuthUser != Settings.shared.innerTubeAuthUser
        GlobalYouTube.updateSession(sanitizedCookie, visitorData, dataSyncId, sanitizedAuthUser, useLoginForBrowse = true)
        Settings.shared.innerTubeCookie = sanitizedCookie
        Settings.shared.visitorData = visitorData
        Settings.shared.dataSyncId = dataSyncId
        Settings.shared.innerTubeAuthUser = sanitizedAuthUser
        SongLikeState.activateCurrentAccount()
        SongLikeState.refreshLikesFromRemoteAsync()
        (accountInfo ?: AccountInfo("", null, null, null).takeIf { accountChanged })?.let { info ->
            Settings.shared.accountName = info.name
            Settings.shared.accountEmail = info.email.orEmpty()
            Settings.shared.accountChannelHandle = info.channelHandle.orEmpty()
            Settings.shared.accountThumbnail = info.thumbnailUrl.orEmpty()
            profilePicUrl = info.thumbnailUrl
        }

        Settings.shared.useLoginForBrowse = true

        UiState.showSignIn = false
        UiState.showSwitchChannel = false
        fetchAccountInfo()
        PlayerState.refreshHistory()
        if (refreshData) {
            HomeState.fetchHomeData()
            LibraryContentState.fetchLibraryData(force = true)
        }
    }

    fun loadSession() {
        val cookies = Settings.shared.innerTubeCookie
        val visitorData = Settings.shared.visitorData
        val dataSyncId = Settings.shared.dataSyncId
        val authUser = Settings.shared.innerTubeAuthUser

        GlobalYouTube.updateSession(
            cookie = cookies,
            visitorData = visitorData,
            dataSyncId = dataSyncId,
            authUser = authUser,
            useLoginForBrowse = Settings.shared.useLoginForBrowse,
        )

        if (isSignedIn) {
            profilePicUrl = Settings.shared.accountThumbnail
            fetchAccountInfo()
            PlayerState.refreshHistory()
            LibraryContentState.fetchLibraryData(force = true)
        }

        HomeState.fetchHomeData()
    }

    fun fetchAccountInfo() {
        val generation = ++accountInfoGeneration
        accountInfoJob?.cancel()
        accountInfoJob =
            scope.launch {
                try {
                    val info = GlobalYouTubeRepository.instance.getAccountInfo()
                    if (info != null && info.name != "Unknown" && generation == accountInfoGeneration && isSignedIn) {
                        profilePicUrl = info.thumbnailUrl
                        Settings.shared.accountName = info.name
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
        HomeState.homePageData = HomePageData()
        LibraryContentState.fetchLibraryData(force = true)
        HomeState.fetchHomeData()
        return cleanupFailure
    }
}
