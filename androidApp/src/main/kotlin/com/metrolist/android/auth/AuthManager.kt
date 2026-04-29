package com.metrolist.android.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.metrolist.android.constants.AccountChannelHandleKey
import com.metrolist.android.constants.AccountEmailKey
import com.metrolist.android.constants.AccountNameKey
import com.metrolist.android.constants.AccountThumbnailKey
import com.metrolist.android.constants.DataSyncIdKey
import com.metrolist.android.constants.InnerTubeCookieKey
import com.metrolist.android.constants.UseLoginForBrowse
import com.metrolist.android.constants.VisitorDataKey
import com.metrolist.music.utils.dataStore
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class AuthManager(
    private val context: Context,
) {
    val isLoggedIn: Flow<Boolean> =
        context.dataStore.data
            .map { prefs ->
                val cookie = prefs[InnerTubeCookieKey] ?: ""
                val cookieMap = parseCookieString(cookie)
                cookieMap.containsKey("SAPISID") ||
                    cookieMap.containsKey("APISID") ||
                    cookieMap.containsKey("__Secure-3PAPISID") ||
                    cookieMap.containsKey("__Secure-1PAPISID")
            }

    val accountName: Flow<String> =
        context.dataStore.data
            .map { it[AccountNameKey] ?: "" }

    val accountEmail: Flow<String> =
        context.dataStore.data
            .map { it[AccountEmailKey] ?: "" }

    val accountChannelHandle: Flow<String> =
        context.dataStore.data
            .map { it[AccountChannelHandleKey] ?: "" }

    val accountThumbnail: Flow<String> =
        context.dataStore.data
            .map { it[AccountThumbnailKey] ?: "" }

    val innerTubeCookie: Flow<String> =
        context.dataStore.data
            .map { it[InnerTubeCookieKey] ?: "" }

    val visitorData: Flow<String> =
        context.dataStore.data
            .map { it[VisitorDataKey] ?: "" }

    val dataSyncId: Flow<String> =
        context.dataStore.data
            .map { it[DataSyncIdKey] ?: "" }

    val useLoginForBrowse: Flow<Boolean> =
        context.dataStore.data
            .map { it[UseLoginForBrowse] ?: true }

    val accountInfo: Flow<AccountInfo?> =
        combine(
            accountName,
            accountEmail,
            accountChannelHandle,
            accountThumbnail,
        ) { name, email, handle, thumbnail ->
            if (name.isNotEmpty()) {
                AccountInfo(
                    name,
                    email.takeIf { it.isNotEmpty() },
                    handle.takeIf { it.isNotEmpty() },
                    thumbnail.takeIf { it.isNotEmpty() },
                )
            } else {
                null
            }
        }

    suspend fun saveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        accountInfo: AccountInfo,
    ) {
        context.dataStore.edit { prefs ->
            prefs[InnerTubeCookieKey] = cookie
            prefs[VisitorDataKey] = visitorData
            prefs[DataSyncIdKey] = dataSyncId
            prefs[AccountNameKey] = accountInfo.name
            prefs[AccountEmailKey] = accountInfo.email ?: ""
            prefs[AccountChannelHandleKey] = accountInfo.channelHandle ?: ""
            prefs[AccountThumbnailKey] = accountInfo.thumbnailUrl ?: ""
            prefs[UseLoginForBrowse] = true
        }
        syncToInnerTube(cookie, visitorData, dataSyncId, useLoginForBrowse = true)
    }

    suspend fun setUseLoginForBrowse(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[UseLoginForBrowse] = enabled
        }
        GlobalInnerTube.instance.useLoginForBrowse = enabled
    }

    suspend fun clearAllCredentials() {
        context.dataStore.edit { prefs ->
            prefs.remove(InnerTubeCookieKey)
            prefs.remove(VisitorDataKey)
            prefs.remove(DataSyncIdKey)
            prefs.remove(AccountNameKey)
            prefs.remove(AccountEmailKey)
            prefs.remove(AccountChannelHandleKey)
            prefs.remove(AccountThumbnailKey)
            prefs.remove(UseLoginForBrowse)
        }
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
                context.dataStore.edit { prefs ->
                    prefs[AccountNameKey] = info.name
                    prefs[AccountEmailKey] = info.email ?: ""
                    prefs[AccountChannelHandleKey] = info.channelHandle ?: ""
                    prefs[AccountThumbnailKey] = info.thumbnailUrl ?: ""
                    Timber.tag("AuthManager").d("Saved account info to DataStore")
                }
            } else {
                Timber.tag("AuthManager").w("getAccountInfo returned null or Unknown")
            }
        } catch (e: Exception) {
            Timber.tag("AuthManager").e(e, "Failed to fetch account info")
        }
    }

    fun restoreSession() {
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = context.dataStore.data.first()
            val cookie = prefs[InnerTubeCookieKey]
            var vData = prefs[VisitorDataKey]
            var dSyncId = prefs[DataSyncIdKey]
            val useLoginForBrowse = prefs[UseLoginForBrowse] ?: true
            Timber
                .tag("AuthManager")
                .d("restoreSession: cookie=${cookie?.take(20)}..., visitorData=${vData?.take(20)}...")

            // Ensure visitor data exists even for non-logged-in users
            if (vData.isNullOrBlank()) {
                try {
                    val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                    if (!freshVisitorData.isNullOrBlank()) {
                        vData = freshVisitorData
                        context.dataStore.edit { ds ->
                            ds[VisitorDataKey] = freshVisitorData
                        }
                        Timber.tag("AuthManager").d("Fetched fresh visitor data")
                    }
                } catch (e: Exception) {
                    Timber.tag("AuthManager").e(e, "Failed to fetch fresh visitor data")
                }
            }

            withContext(Dispatchers.Main) {
                syncToInnerTube(
                    cookie = cookie ?: "",
                    visitorData = vData ?: "",
                    dataSyncId = dSyncId ?: "",
                    useLoginForBrowse = useLoginForBrowse,
                )
            }

            if (!cookie.isNullOrBlank()) {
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
