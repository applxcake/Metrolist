package com.metrolist.shared.auth

import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.clearWebCookies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AuthManager {
    val cookieMap = parseCookieString(Settings.shared.innerTubeCookie)

    val isLoggedIn = cookieMap.containsKey("SAPISID") ||
            cookieMap.containsKey("APISID") ||
            cookieMap.containsKey("__Secure-3PAPISID") ||
            cookieMap.containsKey("__Secure-1PAPISID")

    val accountName = Settings.shared.accountName
    val accountEmail = Settings.shared.accountEmail
    val accountChannelHandle = Settings.shared.accountChannelHandle
    val accountThumbnail = Settings.shared.accountThumbnail
    val innerTubeCookie = Settings.shared.innerTubeCookie
    val visitorData = Settings.shared.visitorData
    val dataSyncId = Settings.shared.dataSyncId
    val authUser = Settings.shared.innerTubeAuthUser

    fun saveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        accountInfo: AccountInfo,
        authUser: String = Settings.shared.innerTubeAuthUser,
    ) {
        val sanitizedCookie = sanitizeCookieString(cookie)
        Settings.shared.innerTubeCookie = sanitizedCookie
        Settings.shared.visitorData = visitorData
        Settings.shared.dataSyncId = dataSyncId
        Settings.shared.innerTubeAuthUser = sanitizeAuthUser(authUser)
        Settings.shared.accountName = accountInfo.name
        Settings.shared.accountEmail = accountInfo.email ?: ""
        Settings.shared.accountChannelHandle = accountInfo.channelHandle ?: ""
        Settings.shared.accountThumbnail = accountInfo.thumbnailUrl ?: ""
        Settings.shared.useLoginForBrowse = true

        syncToInnerTube(sanitizedCookie, visitorData, dataSyncId, Settings.shared.innerTubeAuthUser, useLoginForBrowse = true)
    }

    fun setUseLoginForBrowse(enabled: Boolean) {
        Settings.shared.useLoginForBrowse = enabled
        GlobalInnerTube.instance.useLoginForBrowse = enabled
    }

    fun clearAllCredentials() {
        clearWebCookies()
        Settings.shared.innerTubeCookie = ""
        Settings.shared.visitorData = ""
        Settings.shared.dataSyncId = ""
        Settings.shared.innerTubeAuthUser = "0"
        Settings.shared.accountName = ""
        Settings.shared.accountEmail = ""
        Settings.shared.accountChannelHandle = ""
        Settings.shared.accountThumbnail = ""
        Settings.shared.useLoginForBrowse = false

        resetInnerTube()
    }

    suspend fun fetchAndSaveAccountInfo() {
        try {
            val info = GlobalYouTubeRepository.instance.getAccountInfo()
            if (info != null && info.name != "Unknown") {
                Settings.shared.accountName = info.name
                Settings.shared.accountEmail = info.email ?: ""
                Settings.shared.accountChannelHandle = info.channelHandle ?: ""
                Settings.shared.accountThumbnail = info.thumbnailUrl ?: ""
            }
        } catch (e: Exception) {
            // Log error
        }
    }

    fun restoreSession() {
        CoroutineScope(Dispatchers.Default).launch {
            val cookie = Settings.shared.innerTubeCookie
            var vData = Settings.shared.visitorData
            val dSyncId = Settings.shared.dataSyncId
            val authUser = Settings.shared.innerTubeAuthUser
            val useLoginForBrowse = Settings.shared.useLoginForBrowse

            if (vData.isBlank()) {
                try {
                    val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                    if (!freshVisitorData.isNullOrBlank()) {
                        vData = freshVisitorData
                        Settings.shared.visitorData = freshVisitorData
                    }
                } catch (e: Exception) {
                    // Ignore
                }
            }

            syncToInnerTube(
                cookie = cookie,
                visitorData = vData,
                dataSyncId = dSyncId,
                authUser = authUser,
                useLoginForBrowse = useLoginForBrowse,
            )

            if (cookie.isNotBlank()) {
                fetchAndSaveAccountInfo()
            }
        }
    }

    private fun syncToInnerTube(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
        useLoginForBrowse: Boolean,
    ) {
        val innerTube = GlobalInnerTube.instance
        val repository = GlobalYouTubeRepository.instance
        repository.setCookie(cookie)
        innerTube.visitorData = visitorData.takeIf { it.isNotEmpty() }
        innerTube.dataSyncId = dataSyncId.takeIf { it.isNotEmpty() }
        innerTube.authUser = authUser
        innerTube.useLoginForBrowse = useLoginForBrowse
    }

    private fun resetInnerTube() {
        val innerTube = GlobalInnerTube.instance
        val repository = GlobalYouTubeRepository.instance
        repository.setCookie(null)
        innerTube.visitorData = null
        innerTube.dataSyncId = null
        innerTube.authUser = "0"
        innerTube.useLoginForBrowse = false
    }

    private fun sanitizeAuthUser(authUser: String): String = authUser.filter { it.isDigit() }.ifBlank { "0" }
}
