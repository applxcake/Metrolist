package com.metrolist.shared.auth

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.innertubex.utils.parseCookieString
import com.metrolist.innertubex.utils.sanitizeCookieString
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.playlist.LibraryDeletionTracker
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.utils.clearWebCookies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private val supportedAuthCookieNames =
    listOf(
        "SAPISID",
        "__Secure-3PAPISID",
        "__Secure-1PAPISID",
    )

internal fun supportedYouTubeAuthCredential(cookie: String): String? {
    val parsed = parseCookieString(cookie)
    return supportedAuthCookieNames.firstNotNullOfOrNull { name -> parsed[name]?.takeIf(String::isNotEmpty) }
}

fun hasSupportedYouTubeAuthCookie(cookie: String): Boolean = supportedYouTubeAuthCredential(cookie) != null

class AuthManager {
    val cookieMap: Map<String, String>
        get() = parseCookieString(Settings.shared.innerTubeCookie)

    val isLoggedIn: Boolean
        get() {
            return hasSupportedYouTubeAuthCookie(Settings.shared.innerTubeCookie)
        }

    val accountName: String get() = Settings.shared.accountName
    val accountEmail: String get() = Settings.shared.accountEmail
    val accountChannelHandle: String get() = Settings.shared.accountChannelHandle
    val accountThumbnail: String get() = Settings.shared.accountThumbnail
    val innerTubeCookie: String get() = Settings.shared.innerTubeCookie
    val visitorData: String get() = Settings.shared.visitorData
    val dataSyncId: String get() = Settings.shared.dataSyncId
    val authUser: String get() = Settings.shared.innerTubeAuthUser

    fun saveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        accountInfo: AccountInfo,
        authUser: String = Settings.shared.innerTubeAuthUser,
    ) {
        YouTubeSessionState.dismissExpiredSessionNotice()
        LibraryDeletionTracker.clear()
        val sanitizedCookie = sanitizeCookieString(cookie)
        val sanitizedAuthUser = sanitizeAuthUser(authUser)
        syncToInnerTube(sanitizedCookie, visitorData, dataSyncId, sanitizedAuthUser, useLoginForBrowse = true)
        Settings.shared.innerTubeCookie = sanitizedCookie
        Settings.shared.visitorData = visitorData
        Settings.shared.dataSyncId = dataSyncId
        Settings.shared.innerTubeAuthUser = sanitizedAuthUser
        Settings.shared.accountName = accountInfo.name
        Settings.shared.accountEmail = accountInfo.email ?: ""
        Settings.shared.accountChannelHandle = accountInfo.channelHandle ?: ""
        Settings.shared.accountThumbnail = accountInfo.thumbnailUrl ?: ""
        Settings.shared.useLoginForBrowse = true
        SongLikeState.activateCurrentAccount()
    }

    suspend fun fetchAccounts(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
    ): List<AccountsListResponse.Account> =
        candidateRepository(cookie, visitorData, dataSyncId, authUser)
            .getAccountsList(publishExpiredSessionNotice = false)

    suspend fun validateAndSaveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
    ): Boolean =
        validateAndSaveCredentials(cookie, visitorData, dataSyncId, authUser) {
            candidateRepository(cookie, visitorData, dataSyncId, authUser)
                .getAccountInfo(publishExpiredSessionNotice = false)
        }

    internal suspend fun validateAndSaveCredentials(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
        fetchAccountInfo: suspend () -> AccountInfo?,
    ): Boolean {
        currentCoroutineContext().ensureActive()
        val accountInfo = fetchAccountInfo() ?: return false
        currentCoroutineContext().ensureActive()
        saveCredentials(cookie, visitorData, dataSyncId, accountInfo, authUser)
        GlobalYouTubeRepository.instance.lastAccountInfo = accountInfo
        return true
    }

    fun setUseLoginForBrowse(enabled: Boolean) {
        Settings.shared.useLoginForBrowse = enabled
        GlobalInnerTube.instance.useLoginForBrowse = enabled
    }

    fun clearAllCredentials(): Result<Unit> {
        val cookieClearResult = runCatching { clearWebCookies() }
        invalidateYouTubeSession(GlobalInnerTube.instance)
        GlobalYouTubeRepository.instance.lastAccountInfo = null
        return cookieClearResult
    }

    suspend fun fetchAndSaveAccountInfo() = fetchAndSaveAccountInfo { GlobalYouTubeRepository.instance.getAccountInfo() }

    internal suspend fun fetchAndSaveAccountInfo(fetch: suspend () -> AccountInfo?): Boolean {
        val expectedCookie = Settings.shared.innerTubeCookie
        val expectedDataSyncId = Settings.shared.dataSyncId
        val expectedAuthUser = Settings.shared.innerTubeAuthUser
        return try {
            val info = fetch()
            if (info == null ||
                expectedCookie != Settings.shared.innerTubeCookie ||
                expectedDataSyncId != Settings.shared.dataSyncId ||
                expectedAuthUser != Settings.shared.innerTubeAuthUser
            ) {
                false
            } else {
                Settings.shared.accountName = info.name
                Settings.shared.accountEmail = info.email ?: ""
                Settings.shared.accountChannelHandle = info.channelHandle ?: ""
                Settings.shared.accountThumbnail = info.thumbnailUrl ?: ""
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun restorePersistedSession() {
        syncToInnerTube(
            cookie = Settings.shared.innerTubeCookie,
            visitorData = Settings.shared.visitorData,
            dataSyncId = Settings.shared.dataSyncId,
            authUser = Settings.shared.innerTubeAuthUser,
            useLoginForBrowse = Settings.shared.useLoginForBrowse,
        )
    }

    suspend fun restoreSession() {
        restorePersistedSession()
        withContext(Dispatchers.Default) {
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
                SongLikeState.refreshLikesFromRemoteAsync()
            }
        }
    }

    private fun candidateRepository(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
    ): YouTubeRepository = YouTubeRepository(candidateInnerTube(cookie, visitorData, dataSyncId, authUser))

    // Inherit the resolved content locale: account_menu rejects raw system tags (e.g. "en-US-u-mu-celsius") with HTTP 400.
    internal fun candidateInnerTube(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
    ): InnerTube =
        GlobalInnerTube.instance.createIsolatedSession(includeAccount = false).apply {
            replaceSession(
                cookie = sanitizeCookieString(cookie),
                visitorData = visitorData,
                dataSyncId = dataSyncId,
                authUser = sanitizeAuthUser(authUser),
                useLoginForBrowse = true,
            )
        }

    private fun syncToInnerTube(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
        useLoginForBrowse: Boolean,
    ) {
        val innerTube = GlobalInnerTube.instance
        innerTube.replaceSession(
            cookie = cookie,
            visitorData = visitorData.takeIf { it.isNotEmpty() },
            dataSyncId = dataSyncId.takeIf { it.isNotEmpty() },
            authUser = authUser,
            useLoginForBrowse = useLoginForBrowse,
        )
    }

    private fun sanitizeAuthUser(authUser: String): String = authUser.filter { it.isDigit() }.ifBlank { "0" }
}
