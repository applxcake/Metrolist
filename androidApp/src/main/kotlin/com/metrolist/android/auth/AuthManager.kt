package com.metrolist.android.auth

import android.content.Context
import android.util.Log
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
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthManager
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val isLoggedIn: Flow<Boolean> =
            context.dataStore.data
                .map { prefs ->
                    val cookie = prefs[InnerTubeCookieKey] ?: ""
                    cookie.contains("SAPISID")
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
                .map { it[UseLoginForBrowse] ?: false }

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
            syncToInnerTube(cookie, visitorData, dataSyncId)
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
                Log.d("AuthManager", "Fetching account info...")
                val info = GlobalYouTubeRepository.instance.getAccountInfo()
                Log.d("AuthManager", "Account info received: name=${info?.name}, thumbnail=${info?.thumbnailUrl}")
                if (info != null) {
                    context.dataStore.edit { prefs ->
                        prefs[AccountNameKey] = info.name
                        prefs[AccountEmailKey] = info.email ?: ""
                        prefs[AccountChannelHandleKey] = info.channelHandle ?: ""
                        prefs[AccountThumbnailKey] = info.thumbnailUrl ?: ""
                        Log.d("AuthManager", "Saved account info to DataStore")
                    }
                } else {
                    Log.w("AuthManager", "getAccountInfo returned null")
                }
            } catch (e: Exception) {
                Log.e("AuthManager", "Failed to fetch account info", e)
            }
        }

        fun restoreSession() {
            CoroutineScope(Dispatchers.IO).launch {
                val prefs = context.dataStore.data.first()
                val cookie = prefs[InnerTubeCookieKey]
                val vData = prefs[VisitorDataKey]
                val dSyncId = prefs[DataSyncIdKey]
                Log.d("AuthManager", "restoreSession: cookie=${cookie?.take(20)}..., thumbnail=${prefs[AccountThumbnailKey]}")
                if (!cookie.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        syncToInnerTube(cookie, vData ?: "", dSyncId ?: "")
                    }
                    fetchAndSaveAccountInfo()
                }
            }
        }

        private fun syncToInnerTube(
            cookie: String,
            visitorData: String,
            dataSyncId: String,
        ) {
            val innerTube = GlobalInnerTube.instance
            val repository = GlobalYouTubeRepository.instance
            repository.setCookie(cookie)
            innerTube.visitorData = visitorData.takeIf { it.isNotEmpty() }
            innerTube.dataSyncId = dataSyncId.takeIf { it.isNotEmpty() }
        }

        private fun resetInnerTube() {
            val innerTube = GlobalInnerTube.instance
            val repository = GlobalYouTubeRepository.instance
            repository.setCookie(null)
            innerTube.visitorData = null
            innerTube.dataSyncId = null
        }
    }
