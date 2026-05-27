package com.metrolist.android.auth

import android.content.Context
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class AuthManager(
    private val context: Context,
) {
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

    fun saveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        accountInfo: AccountInfo,
    ) {
        val sanitizedCookie = sanitizeCookieString(cookie)
        Settings.shared.innerTubeCookie = sanitizedCookie
        Settings.shared.visitorData = visitorData
        Settings.shared.dataSyncId = dataSyncId
        Settings.shared.accountName = accountInfo.name
        Settings.shared.accountEmail = accountInfo.email ?: ""
        Settings.shared.accountChannelHandle = accountInfo.channelHandle ?: ""
        Settings.shared.accountThumbnail = accountInfo.thumbnailUrl ?: ""
        Settings.shared.useLoginForBrowse = true

        syncToInnerTube(sanitizedCookie, visitorData, dataSyncId, useLoginForBrowse = true)
    }

    fun setUseLoginForBrowse(enabled: Boolean) {
        Settings.shared.useLoginForBrowse = enabled
        GlobalInnerTube.instance.useLoginForBrowse = enabled
    }

    fun clearAllCredentials() {
        Settings.shared.innerTubeCookie = ""
        Settings.shared.visitorData = ""
        Settings.shared.dataSyncId = ""
        Settings.shared.accountName = ""
        Settings.shared.accountEmail = ""
        Settings.shared.accountChannelHandle = ""
        Settings.shared.accountThumbnail = ""
        Settings.shared.useLoginForBrowse = false

        resetInnerTube()
    }

    suspend fun fetchAndSaveAccountInfo() {
        try {
            Timber.tag("AuthManager").d("Fetching account info...")
            val info = GlobalYouTubeRepository.instance.getAccountInfo()
            Timber
                .tag("AuthManager")
                .d("Account info received: name=${info?.name}, thumbnail=${info?.thumbnailUrl}")
            if (info != null && info.name != "Unknown") {
                Settings.shared.accountName = info.name
                Settings.shared.accountEmail = info.email ?: ""
                Settings.shared.accountChannelHandle = info.channelHandle ?: ""
                Settings.shared.accountThumbnail = info.thumbnailUrl ?: ""

                Timber.tag("AuthManager").d("Saved account info to settings")
            } else {
                Timber.tag("AuthManager").w("getAccountInfo returned null or Unknown")
            }
        } catch (e: Exception) {
            Timber.tag("AuthManager").e(e, "Failed to fetch account info")
        }
    }

    fun restoreSession() {
        CoroutineScope(Dispatchers.IO).launch {
            val cookie = Settings.shared.innerTubeCookie
            var vData = Settings.shared.visitorData
            val dSyncId = Settings.shared.dataSyncId

            val useLoginForBrowse = Settings.shared.useLoginForBrowse
            Timber
                .tag("AuthManager")
                .d("restoreSession: cookie=${cookie.take(20)}..., visitorData=${vData.take(20)}...")

            // Ensure visitor data exists even for non-logged-in users
            if (vData.isBlank()) {
                try {
                    val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                    if (!freshVisitorData.isNullOrBlank()) {
                        vData = freshVisitorData
                        Settings.shared.visitorData = freshVisitorData
                        Timber.tag("AuthManager").d("Fetched fresh visitor data")
                    }
                } catch (e: Exception) {
                    Timber.tag("AuthManager").e(e, "Failed to fetch fresh visitor data")
                }
            }

            withContext(Dispatchers.Main) {
                syncToInnerTube(
                    cookie = cookie,
                    visitorData = vData,
                    dataSyncId = dSyncId,
                    useLoginForBrowse = useLoginForBrowse,
                )
            }

            if (cookie.isNotBlank()) {
                fetchAndSaveAccountInfo()
            }
        }
    }

    private fun syncToInnerTube(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        useLoginForBrowse: Boolean,
    ) {
        val innerTube = GlobalInnerTube.instance
        val repository = GlobalYouTubeRepository.instance
        repository.setCookie(cookie)
        innerTube.visitorData = visitorData.takeIf { it.isNotEmpty() }
        innerTube.dataSyncId = dataSyncId.takeIf { it.isNotEmpty() }
        innerTube.useLoginForBrowse = useLoginForBrowse
    }

    private fun resetInnerTube() {
        val innerTube = GlobalInnerTube.instance
        val repository = GlobalYouTubeRepository.instance
        repository.setCookie(null)
        innerTube.visitorData = null
        innerTube.dataSyncId = null
        innerTube.useLoginForBrowse = false
    }
}
