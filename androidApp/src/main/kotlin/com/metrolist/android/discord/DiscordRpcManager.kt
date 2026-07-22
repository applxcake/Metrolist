package com.metrolist.android.discord

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong

data class DiscordUser(
    val id: String,
    val username: String,
    val name: String,
    val avatar: String?,
)

object DiscordRpcManager {
    private const val TAG = "DiscordSvc"
    private const val DISCORD_APP_ID = "1447278780795064401"
    private const val PRESENCE_REFRESH_INTERVAL_MS = 8_000L
    private const val MAX_IDENTIFY_PER_HOUR = 100
    private const val IDENTIFY_WINDOW_MS = 3_600_000L

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var _ready: Boolean = false

    @Volatile
    private var _authorized: Boolean = false

    @Volatile
    private var accessToken: String? = null

    @Volatile
    private var authorizeInProgress: Boolean = false

    @Volatile
    private var lastActivitySentAtMs: Long = 0L

    @Volatile
    private var lastActivity: ActivityPayload? = null

    @Volatile private var currentSongId: String? = null
    @Volatile private var currentIsPlaying: Boolean = false
    private val currentActivityId = AtomicLong(0L)
    @Volatile private var imageResolutionJob: Job? = null
    @Volatile private var currentActivityHadImages: Boolean = false
    @Volatile private var imageResolutionFailed: Boolean = false
    @Volatile private var needsPresenceResend: Boolean = false
    private var retryJob: Job? = null
    private var presenceRefreshJob: Job? = null
    @Volatile private var identifyAttemptsSinceReset: Int = 0
    @Volatile private var identifyResetAtMs: Long = 0L
    private val reconnectMutex = Mutex()

    private val _accessTokenFlow = MutableStateFlow<String?>(null)
    val accessTokenFlow: StateFlow<String?> = _accessTokenFlow

    private val _connectionStatus = MutableStateFlow(Status.Disconnected)
    val connectionStatus: StateFlow<Status> = _connectionStatus

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    private val _currentUser = MutableStateFlow<DiscordUser?>(null)
    val currentUser: StateFlow<DiscordUser?> = _currentUser

    private val _settingsChanged = MutableStateFlow(0)
    val settingsChanged: StateFlow<Int> = _settingsChanged

    fun notifySettingsChanged() {
        Timber.tag(TAG).d("notifySettingsChanged: incrementing (count=%d), invalidating dedup", _settingsChanged.value + 1)
        _settingsChanged.value++
        currentSongId = null
        currentIsPlaying = false
    }

    enum class Status { Disconnected, Authorizing, Connected }

    fun getAccessToken(): String? = accessToken

    fun isInitialized(): Boolean = initialized

    fun isAuthorized(): Boolean = _authorized

    fun isReady(): Boolean = _ready

    fun isShowingSong(songId: String, isPlaying: Boolean): Boolean {
        if (currentSongId != songId || currentIsPlaying != isPlaying) {
            return false
        }
        if (lastActivity == null) {
            return false
        }
        if (currentActivityHadImages && !imageResolutionFailed &&
            lastActivity?.largeImage == null && lastActivity?.smallImage == null &&
            (imageResolutionJob == null || imageResolutionJob?.isCompleted == true)
        ) {
            return false
        }
        return true
    }

    fun clearLastError() {
        _lastError.value = null
    }

    private var scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val appId: String = DISCORD_APP_ID

    private val auth: DiscordAuth = DiscordAuth()

    private var gateway: DiscordGateway = createGateway(scope)

    private fun createGateway(scope: CoroutineScope): DiscordGateway =
        DiscordGateway(
            appId = appId,
            tokenProvider = { "Bearer ${accessToken ?: ""}" },
            externalScope = scope,
        )

    private fun startEventCollection() {
        scope.launch {
            gateway.events.collect { event -> handleGatewayEvent(event) }
        }
    }

    fun init(context: Context) {
        DiscordTokenStore.init(context.applicationContext)
        DiscordTokenStore.setCleanShutdown(false)
        if (initialized && scope.isActive) {
            Timber.tag(TAG).i("init: already initialized and active, skipping")
            return
        }
        if (!scope.isActive) {
            Timber.tag(TAG).i("init: recreating scope after previous destroy")
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            gateway = createGateway(scope)
        }
        initialized = true
        _connectionStatus.value = Status.Disconnected
        startEventCollection()
        Timber.tag(TAG).i("init: token store initialized, scheduling auto-rehydrate")

        scope.launch {
            val saved = DiscordTokenStore.retrieveSuspend()
            if (!saved.isNullOrEmpty()) {
                Timber.tag(TAG).i("init: found persisted token, reconnecting")
                reconnectWithToken(saved)
            } else {
                Timber.tag(TAG).i("init: no persisted token, waiting for explicit authorize")
            }
        }
    }

    fun authorize(activity: Activity, onComplete: (Boolean) -> Unit) {
        if (authorizeInProgress) {
            Timber.tag(TAG).w("authorize: already in progress, ignoring double-tap")
            scope.launch(Dispatchers.Main) { onComplete(false) }
            return
        }
        authorizeInProgress = true

        fun completeWith(success: Boolean) {
            scope.launch(Dispatchers.Main) { onComplete(success) }
        }

        if (_ready && _authorized) {
            Timber.tag(TAG).d("authorize: short-circuit — already ready and authorized")
            authorizeInProgress = false
            scope.launch(Dispatchers.Main) { onComplete(true) }
            return
        }
        if (_authorized) {
            Timber.tag(TAG).d("authorize: short-circuit — authorized but not ready, reconnecting")
            authorizeInProgress = false
            reconnectWithToken(accessToken ?: "")
            scope.launch(Dispatchers.Main) { onComplete(true) }
            return
        }

        _connectionStatus.value = Status.Authorizing
        _lastError.value = null

        scope.launch {
            try {
                val result = auth.authorize(activity)
                DiscordTokenStore.storeFull(
                    result.accessToken,
                    result.refreshToken,
                    result.expiresInSec,
                )
                accessToken = result.accessToken
                _accessTokenFlow.value = result.accessToken
                _authorized = true

                try {
                    reconnectMutex.withLock {
                        runCatching { gateway.close(4000, "re-authorizing") }
                        gateway.connect()
                        gateway.identify("Bearer ${result.accessToken}")
                    }
                    completeWith(true)
                } catch (e: Throwable) {
                    Timber.tag(TAG).e(e, "authorize: gateway connect/identify failed")
                    _lastError.value = "discord_error_auth_failed"
                    _connectionStatus.value = Status.Disconnected
                    _ready = false
                    _authorized = false
                    completeWith(false)
                }
            } catch (e: DiscordAuthException.UserCancelled) {
                Timber.tag(TAG).i("authorize: user cancelled")
                _lastError.value = "discord_error_auth_failed"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } catch (e: DiscordAuthException.StateMismatch) {
                Timber.tag(TAG).w(e, "authorize: state mismatch")
                _lastError.value = "discord_error_invalid_scope"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } catch (e: DiscordAuthException.NetworkFailure) {
                Timber.tag(TAG).e(e, "authorize: network failure")
                _lastError.value = "discord_error_auth_failed"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } catch (e: DiscordAuthException.NoHandler) {
                Timber.tag(TAG).w(e, "authorize: no browser available")
                _lastError.value = "discord_error_no_browser"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } catch (e: DiscordAuthException.InvalidGrant) {
                Timber.tag(TAG).w(e, "authorize: invalid grant")
                _lastError.value = "discord_error_token_refresh_failed"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } catch (e: Throwable) {
                Timber.tag(TAG).e(e, "authorize: unexpected failure")
                _lastError.value = "discord_error_auth_failed"
                _connectionStatus.value = Status.Disconnected
                completeWith(false)
            } finally {
                authorizeInProgress = false
            }
        }
    }

    fun cancelAuthorize() {
        Timber.tag(TAG).i("cancelAuthorize: cancelling active authorization")
        auth.cancel()
    }

    fun fetchCurrentUser(token: String): DiscordUser? {
        return try {
            val url = URL("https://discord.com/api/v10/users/@me")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept", "application/json")

            val responseCode = conn.responseCode
            val responseBody = if (responseCode in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                conn.errorStream?.bufferedReader()?.readText() ?: ""
            }
            conn.disconnect()

            if (responseCode !in 200..299) {
                Timber.tag(TAG).w("fetchCurrentUser: HTTP $responseCode body=$responseBody")
                return null
            }

            val json = JSONObject(responseBody)
            val id = json.getString("id")
            val username = json.getString("username")
            val name = json.optString("global_name", username)
            val avatarHash = json.optString("avatar")
            val avatar = if (avatarHash.isNotEmpty() && avatarHash != "null") {
                "https://cdn.discordapp.com/avatars/$id/$avatarHash.png"
            } else null

            DiscordUser(id, username, name, avatar)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "fetchCurrentUser: exception")
            null
        }
    }

    fun setActivity(
        activity: DiscordActivity,
        songId: String? = null,
        isPlaying: Boolean = true,
        status: PresenceStatus = PresenceStatus.Online,
    ) {
        if (!_ready) {
            Timber.tag(TAG).w("setActivity: skipping — not ready (name=%s)", activity.name)
            return
        }

        val stateChanged = songId != currentSongId || isPlaying != currentIsPlaying ||
            (activity.largeImage != null && activity.largeImage != lastActivity?.largeImage) ||
            (activity.smallImage != null && activity.smallImage != lastActivity?.smallImage)

        val forceSend = needsPresenceResend
        if (forceSend) {
            needsPresenceResend = false
            Timber.tag(TAG).d("setActivity: force sending (presence resend after reconnect)")
        }

        val now = System.currentTimeMillis()
        if (!stateChanged && !forceSend &&
            lastActivitySentAtMs > 0L && (now - lastActivitySentAtMs) < 2_000L
        ) {
            Timber.tag(TAG).v("setActivity: debounced (<2s since last, stateChanged=%s)", stateChanged)
            return
        }
        lastActivitySentAtMs = now

        currentSongId = songId
        currentIsPlaying = isPlaying
        currentActivityId.incrementAndGet()
        currentActivityHadImages = !activity.largeImage.isNullOrEmpty() || !activity.smallImage.isNullOrEmpty()
        imageResolutionFailed = false

        val buttons = buildList {
            if (!activity.button1Label.isNullOrEmpty() && !activity.button1Url.isNullOrEmpty()) {
                add(activity.button1Label to activity.button1Url)
            }
            if (!activity.button2Label.isNullOrEmpty() && !activity.button2Url.isNullOrEmpty()) {
                add(activity.button2Label to activity.button2Url)
            }
        }

        imageResolutionJob?.cancel()

        val activityUrl = songId?.let { "${DiscordDefaults.YOUTUBE_WATCH_URL}$it" }

        val largeImageUrl = activity.largeImage
        val smallImageUrl = activity.smallImage
        val anyImages = !largeImageUrl.isNullOrEmpty() || !smallImageUrl.isNullOrEmpty()
        val largeCached = if (anyImages && accessToken != null) largeImageUrl?.let { DiscordExternalAssets.peekCache(it) } else null
        val smallCached = if (anyImages && accessToken != null) smallImageUrl?.let { DiscordExternalAssets.peekCache(it) } else null
        val allCached = (largeImageUrl == null || largeCached != null) && (smallImageUrl == null || smallCached != null)

        if (allCached && anyImages) {
            Timber.tag(TAG).d("setActivity: allCached — largeCached=%s, smallCached=%s, largeUrl=%s, smallUrl=%s",
                largeCached?.take(40), smallCached?.take(40),
                largeImageUrl?.take(60), smallImageUrl?.take(60))

            val payloadWithImages = DiscordPresence.buildActivity(
                name = activity.name.orEmpty(),
                type = activityTypeToEnum(activity.activityType),
                url = activityUrl,
                details = activity.details,
                state = activity.state,
                largeImage = largeCached,
                largeText = activity.largeText,
                smallImage = smallCached,
                smallText = activity.smallText,
                startMs = activity.startTimestamp.takeIf { it > 0L },
                endMs = activity.endTimestamp?.takeIf { it > 0L },
                buttons = buttons,
            )
            try {
                val presenceJson = DiscordPresence.buildPresenceUpdate(
                    status = status,
                    activities = listOf(payloadWithImages),
                )
                Timber.tag(TAG).i("setActivity: sending with cached images (type=%d, name=%s, songId=%s, isPlaying=%s)",
                    activity.activityType, activity.name, songId, isPlaying)
                gateway.presenceUpdate(presenceJson)
                lastActivity = payloadWithImages
                gateway.updateLastSetPresence(presenceJson)
                startPresenceRefresh()
            } catch (e: IllegalStateException) {
                Timber.tag(TAG).w(e, "setActivity: gateway not open")
                needsPresenceResend = true
                schedulePresenceRetry()
            } catch (e: Throwable) {
                Timber.tag(TAG).e(e, "setActivity: send failed")
                needsPresenceResend = true
                schedulePresenceRetry()
            }
            return
        }


        val payloadNoImages = DiscordPresence.buildActivity(
            name = activity.name.orEmpty(),
            type = activityTypeToEnum(activity.activityType),
            url = activityUrl,
            details = activity.details,
            state = activity.state,
            startMs = activity.startTimestamp.takeIf { it > 0L },
            endMs = activity.endTimestamp?.takeIf { it > 0L },
            buttons = buttons,
        )

        try {
            val presenceJson = DiscordPresence.buildPresenceUpdate(
                status = status,
                activities = listOf(payloadNoImages),
            )
            Timber.tag(TAG).i("setActivity: sending text-only (type=%d, name=%s, songId=%s, isPlaying=%s, buttons=%d)",
                activity.activityType, activity.name, songId, isPlaying, buttons.size)
            gateway.presenceUpdate(presenceJson)
            lastActivity = payloadNoImages
            gateway.updateLastSetPresence(presenceJson)
            startPresenceRefresh()
        } catch (e: IllegalStateException) {
            Timber.tag(TAG).w(e, "setActivity: gateway not open")
            needsPresenceResend = true
            schedulePresenceRetry()
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "setActivity: send failed")
            needsPresenceResend = true
            schedulePresenceRetry()
        }

        val currentToken = accessToken ?: return
        if (largeImageUrl.isNullOrEmpty() && smallImageUrl.isNullOrEmpty()) return

        Timber.tag(TAG).d(
            "setActivity: resolving images — large=%s, small=%s",
            largeImageUrl?.take(80),
            smallImageUrl?.take(80),
        )

        val activityIdAtLaunch = currentActivityId.get()

        imageResolutionJob = scope.launch {
            val tokenHeader = "Bearer $currentToken"
            val maxRetries = 3
            var largeResolved: String? = null
            var smallResolved: String? = null

            val imageUrls = listOfNotNull(largeImageUrl, smallImageUrl)
            for (attempt in 1..maxRetries) {
                val resolved = DiscordExternalAssets.resolveAll(
                    imageUrls.filter { url ->
                        (url == largeImageUrl && largeResolved == null) ||
                            (url == smallImageUrl && smallResolved == null)
                    },
                    appId,
                    tokenHeader,
                )
                if (!largeImageUrl.isNullOrEmpty() && largeResolved == null) {
                    largeResolved = resolved[largeImageUrl]
                }
                if (!smallImageUrl.isNullOrEmpty() && smallResolved == null) {
                    smallResolved = resolved[smallImageUrl]
                }

                if (largeResolved != null || smallResolved != null) break
                if (attempt < maxRetries) {
                    Timber.tag(TAG).d("setActivity: image resolution attempt %d failed, retrying", attempt)
                    kotlinx.coroutines.delay(1000L * attempt)
                }
            }

            if (largeResolved == null && smallResolved == null) {
                Timber.tag(TAG).i("setActivity: image resolution returned null, keeping text-only presence")
                imageResolutionFailed = true
                return@launch
            }

            if (activityIdAtLaunch != currentActivityId.get()) {
                Timber.tag(TAG).i(
                    "setActivity: stale image resolution (launched activityId=%d, current=%d), skipping re-send",
                    activityIdAtLaunch, currentActivityId.get(),
                )
                return@launch
            }

            val payloadWithImages = DiscordPresence.buildActivity(
                name = activity.name.orEmpty(),
                type = activityTypeToEnum(activity.activityType),
                url = activityUrl,
                details = activity.details,
                state = activity.state,
                largeImage = largeResolved,
                largeText = activity.largeText,
                smallImage = smallResolved,
                smallText = activity.smallText,
                startMs = activity.startTimestamp.takeIf { it > 0L },
                endMs = activity.endTimestamp?.takeIf { it > 0L },
                buttons = buttons,
            )

            val timeSinceLastSend = System.currentTimeMillis() - lastActivitySentAtMs
            if (timeSinceLastSend < 5_000L) {
                kotlinx.coroutines.delay(5_000L - timeSinceLastSend)
            }

            try {
                val presenceJson = DiscordPresence.buildPresenceUpdate(
                    status = status,
                    activities = listOf(payloadWithImages),
                )
                Timber.tag(TAG).i("setActivity: re-sending with images for songId=%s — large=%s, small=%s",
                    songId, largeResolved?.take(40), smallResolved?.take(40))
                gateway.presenceUpdate(presenceJson)
                lastActivity = payloadWithImages
                gateway.updateLastSetPresence(presenceJson)
                startPresenceRefresh()
            } catch (e: IllegalStateException) {
                Timber.tag(TAG).w(e, "setActivity: image re-send gateway not open")
                needsPresenceResend = true
                schedulePresenceRetry()
            } catch (e: Throwable) {
                Timber.tag(TAG).e(e, "setActivity: image re-send failed")
                needsPresenceResend = true
                schedulePresenceRetry()
            }
        }
    }

    fun clear() {
        retryJob?.cancel()
        retryJob = null
        stopPresenceRefresh()
        if (lastActivity == null && currentSongId == null) {
            Timber.tag(TAG).d("clear: already cleared, skipping")
            return
        }
        lastActivity = null
        currentSongId = null
        currentIsPlaying = false
        currentActivityHadImages = false
        imageResolutionFailed = false
        currentActivityId.incrementAndGet()
        imageResolutionJob?.cancel()
        runCatching {
            gateway.presenceUpdate(
                DiscordPresence.buildPresenceUpdate(
                    status = PresenceStatus.Online,
                    activities = emptyList(),
                ),
            )
            Timber.tag(TAG).i("clear: sent empty presence")
        }.onFailure {
            Timber.tag(TAG).w(it, "clear: failed to send (gateway may be down)")
        }
    }

    fun reconnectWithToken(token: String) {
        if (!initialized) {
            Timber.tag(TAG).w("reconnectWithToken: not initialized, ignoring")
            _connectionStatus.value = Status.Disconnected
            return
        }

        scope.launch {
            reconnectMutex.withLock {
                accessToken = token
                _accessTokenFlow.value = token
                DiscordTokenStore.storeAccessToken(token)
                _connectionStatus.value = Status.Authorizing
                _ready = false
                _authorized = false
                needsPresenceResend = true
                try {
                    val refreshToken = DiscordTokenStore.getRefreshToken()
                    val expiresAt = DiscordTokenStore.getExpiresAt()
                    val nowSec = System.currentTimeMillis() / 1000L
                    val needsRefresh = !refreshToken.isNullOrEmpty() &&
                        expiresAt > 0L &&
                        (expiresAt - nowSec) < 3600L

                    Timber.tag(TAG).i(
                        "reconnectWithToken: hasRefreshToken=%s, expiresAt=%d, now=%d, needsRefresh=%s",
                        !refreshToken.isNullOrEmpty(),
                        expiresAt,
                        nowSec,
                        needsRefresh,
                    )

                    if (needsRefresh) {
                        Timber.tag(TAG).i("reconnectWithToken: proactive token refresh")
                        val refreshed = try {
                            auth.refresh(refreshToken)
                        } catch (e: DiscordAuthException.InvalidGrant) {
                            Timber.tag(TAG).w(e, "reconnectWithToken: refresh invalid_grant, logging out")
                            _lastError.value = "discord_error_token_refresh_failed"
                            logout()
                            return@withLock
                        } catch (e: Throwable) {
                            Timber.tag(TAG).w(e, "reconnectWithToken: refresh failed, continuing with old token")
                            null
                        }
                        if (refreshed != null) {
                            Timber.tag(TAG).i(
                                "reconnectWithToken: refresh succeeded (new token length=%d, expiresIn=%d)",
                                refreshed.accessToken.length,
                                refreshed.expiresInSec,
                            )
                            accessToken = refreshed.accessToken
                            _accessTokenFlow.value = refreshed.accessToken
                            DiscordTokenStore.storeFull(
                                refreshed.accessToken,
                                refreshed.refreshToken,
                                refreshed.expiresInSec,
                            )
                        }
                    }

                    runCatching { gateway.close(4000, "reconnecting") }
                    gateway.resetForFreshIdentify()
                    if (!checkIdentifyRateLimit()) {
                        Timber.tag(TAG).w("reconnectWithToken: identify rate limited, backing off")
                        _lastError.value = "discord_error_connection_failed"
                        _connectionStatus.value = Status.Disconnected
                        return@withLock
                    }
                    gateway.connect()
                    val currentActivity = lastActivity
                    val initialPresence = if (currentActivity != null) {
                        DiscordPresence.buildPresenceUpdate(
                            status = PresenceStatus.Online,
                            activities = listOf(currentActivity),
                        )
                    } else if (!DiscordTokenStore.isCleanShutdown()) {
                        Timber.tag(TAG).i("reconnectWithToken: previous session died, clearing stale RPC")
                        DiscordPresence.buildPresenceUpdate(
                            status = PresenceStatus.Online,
                            activities = emptyList(),
                        )
                    } else {
                        null
                    }
                    DiscordTokenStore.setCleanShutdown(true)
                    gateway.identify("Bearer ${accessToken ?: token}", initialPresence)
                } catch (e: Throwable) {
                    Timber.tag(TAG).w(e, "reconnectWithToken: connect/identify failed")
                    _lastError.value = "discord_error_connection_failed"
                    _connectionStatus.value = Status.Disconnected
                }
            }
        }
    }

    private suspend fun refreshAndReconnect() {
        val refreshToken = DiscordTokenStore.getRefreshToken()
        if (refreshToken.isNullOrEmpty()) {
            Timber.tag(TAG).w("refreshAndReconnect: no refresh token available, logging out")
            _lastError.value = "discord_error_token_refresh_failed"
            logout()
            return
        }

        val refreshed = try {
            auth.refresh(refreshToken)
        } catch (e: DiscordAuthException.InvalidGrant) {
            Timber.tag(TAG).w(e, "refreshAndReconnect: refresh token rejected, logging out")
            _lastError.value = "discord_error_token_refresh_failed"
            logout()
            return
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "refreshAndReconnect: token refresh failed")
            _lastError.value = "discord_error_token_refresh_failed"
            return
        }

        Timber.tag(TAG).i(
            "refreshAndReconnect: refresh succeeded (token length=%d, expiresIn=%d), reconnecting",
            refreshed.accessToken.length,
            refreshed.expiresInSec,
        )
        DiscordTokenStore.storeFull(
            refreshed.accessToken,
            refreshed.refreshToken,
            refreshed.expiresInSec,
        )
        reconnectWithToken(refreshed.accessToken)
    }

    fun disconnect() {
        Timber.tag(TAG).i("disconnect: closing gateway, clearing ready/authorized")
        retryJob?.cancel()
        retryJob = null
        stopPresenceRefresh()
        currentActivityId.incrementAndGet()
        imageResolutionJob?.cancel()
        runCatching { gateway.close(1000, "user disconnect") }
        _connectionStatus.value = Status.Disconnected
        _ready = false
        _authorized = false
        currentSongId = null
        currentIsPlaying = false
        currentActivityHadImages = false
    }

    fun destroy() {
        Timber.tag(TAG).i("destroy: cancelling scope and tearing down (initialized=%s)", initialized)
        retryJob?.cancel()
        retryJob = null
        stopPresenceRefresh()
        currentActivityId.incrementAndGet()
        imageResolutionJob?.cancel()
        DiscordTokenStore.setCleanShutdown(true)
        runCatching { gateway.close(1000, "destroy") }
        runCatching { gateway.closeHttp() }
        scope.cancel()
        _ready = false
        _authorized = false
        initialized = false
        _connectionStatus.value = Status.Disconnected
        lastActivity = null
        currentSongId = null
        currentIsPlaying = false
        currentActivityHadImages = false
    }

    fun logout() {
        Timber.tag(TAG).i("logout: clearing tokens and disconnecting")
        disconnect()
        accessToken = null
        _accessTokenFlow.value = null
        _currentUser.value = null
        DiscordTokenStore.clear()
        DiscordSuperProperties.reset()
        _lastError.value = null
        lastActivity = null
        currentActivityHadImages = false
    }

    private fun resendLastActivity() {
        val activity = lastActivity
        if (activity == null) {
            Timber.tag(TAG).v("resendLastActivity: no activity to re-send")
            return
        }
        if (!_ready) {
            needsPresenceResend = true
            return
        }
        val presenceJson = DiscordPresence.buildPresenceUpdate(
            status = PresenceStatus.Online,
            activities = listOf(activity),
        )
        runCatching {
            gateway.presenceUpdate(presenceJson)
            gateway.updateLastSetPresence(presenceJson)
            Timber.tag(TAG).i("resendLastActivity: re-sent (name=%s)", activity.name)
            startPresenceRefresh()
        }.onFailure {
            Timber.tag(TAG).w(it, "resendLastActivity: send failed")
            needsPresenceResend = true
        }
    }

    private fun schedulePresenceRetry(delayMs: Long = 2_000L) {
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMs)
            if (!isActive || !_ready) {
                Timber.tag(TAG).d("schedulePresenceRetry: skipped (isActive=%s, _ready=%s)", isActive, _ready)
                return@launch
            }
            Timber.tag(TAG).i("schedulePresenceRetry: attempting re-send after %dms", delayMs)
            resendLastActivity()
        }
    }

    private fun checkIdentifyRateLimit(): Boolean {
        val now = System.currentTimeMillis()
        if (now - identifyResetAtMs > IDENTIFY_WINDOW_MS) {
            identifyAttemptsSinceReset = 0
            identifyResetAtMs = now
            Timber.tag(TAG).i("checkIdentifyRateLimit: window reset, attempts=%d", identifyAttemptsSinceReset)
        }
        if (identifyAttemptsSinceReset >= MAX_IDENTIFY_PER_HOUR) {
            Timber.tag(TAG).w("checkIdentifyRateLimit: exceeded %d per hour, blocking", MAX_IDENTIFY_PER_HOUR)
            return false
        }
        identifyAttemptsSinceReset++
        Timber.tag(TAG).i("checkIdentifyRateLimit: attempt %d / %d", identifyAttemptsSinceReset, MAX_IDENTIFY_PER_HOUR)
        return true
    }

    private fun startPresenceRefresh() {
        presenceRefreshJob?.cancel()
        Timber.tag(TAG).d("startPresenceRefresh: starting 8s refresh cycle")
        presenceRefreshJob = scope.launch {
            while (isActive) {
                delay(PRESENCE_REFRESH_INTERVAL_MS)
                if (!isActive || !_ready) continue
                resendLastActivity()
            }
        }
    }

    private fun stopPresenceRefresh() {
        if (presenceRefreshJob != null) {
            Timber.tag(TAG).d("stopPresenceRefresh: stopping 8s refresh cycle")
            presenceRefreshJob?.cancel()
            presenceRefreshJob = null
        }
    }

    private fun handleGatewayEvent(event: GatewayEvent) {
        when (event) {
            is GatewayEvent.Ready -> {
                Timber.tag(TAG).i("gateway: READY (sessionId prefix=%s)", event.sessionId.take(8))
                _ready = true
                _authorized = true
                _connectionStatus.value = Status.Connected
                _lastError.value = null
                needsPresenceResend = true
                resendLastActivity()
                val token = accessToken ?: return
                scope.launch {
                    val user = fetchCurrentUser(token)
                    _currentUser.value = user
                    if (user != null) {
                        Timber.tag(TAG).i("gateway READY: fetched user %s", user.username)
                    }
                }
            }
            is GatewayEvent.Resumed -> {
                Timber.tag(TAG).i("gateway: RESUMED")
                _ready = true
                _authorized = true
                _connectionStatus.value = Status.Connected
                _lastError.value = null
                needsPresenceResend = true
                resendLastActivity()
            }
            is GatewayEvent.Disconnected -> {
                Timber.tag(TAG).i("gateway: Disconnected (code=%d, remote=%s, reason=%s)",
                    event.code, event.remote, event.reason)
                _ready = false
                _authorized = false
                _connectionStatus.value = Status.Disconnected
                needsPresenceResend = true
                currentSongId = null
                currentIsPlaying = false
                imageResolutionJob?.cancel()
                imageResolutionJob = null
                if (event.code in setOf(4001, 4004) && event.reason.contains("max reconnect", ignoreCase = true)) {
                    _lastError.value = when (event.code) {
                        4004 -> "discord_error_token_refresh_failed"
                        4001 -> "discord_error_invalid_scope"
                        else -> _lastError.value
                    }
                }
            }
            is GatewayEvent.InvalidSession -> {
                Timber.tag(TAG).w("gateway: InvalidSession (resumable=%s), closing WS to trigger reconnect", event.resumable)
                imageResolutionJob?.cancel()
                imageResolutionJob = null
            }
            is GatewayEvent.RefreshToken -> {
                Timber.tag(TAG).w("gateway: RefreshToken requested, refreshing and reconnecting")
                scope.launch { refreshAndReconnect() }
            }
            is GatewayEvent.Hello -> Unit
            is GatewayEvent.HeartbeatAck -> Unit
            is GatewayEvent.TextDispatch -> {
                Timber.tag(TAG).v("gateway: TextDispatch op=%d t=%s", event.op, event.t)
            }
        }
    }

    enum class RefreshResult { Success, RateLimited, NotReady, Error }

    @Volatile
    private var lastRefreshAtMs: Long = 0L

    fun refreshPresence(
        activity: DiscordActivity,
        songId: String? = null,
        isPlaying: Boolean = true,
    ): RefreshResult {
        if (!_ready) {
            Timber.tag(TAG).w("refreshPresence: not ready")
            return RefreshResult.NotReady
        }
        val now = System.currentTimeMillis()
        if (now - lastRefreshAtMs < 2_000L) {
            Timber.tag(TAG).w("refreshPresence: rate limited (%dms since last)", now - lastRefreshAtMs)
            return RefreshResult.RateLimited
        }
        lastRefreshAtMs = now

        // Build and send directly, bypassing setActivity's debounce and silent error handling
        val buttons = buildList {
            if (!activity.button1Label.isNullOrEmpty() && !activity.button1Url.isNullOrEmpty()) {
                add(activity.button1Label to activity.button1Url)
            }
            if (!activity.button2Label.isNullOrEmpty() && !activity.button2Url.isNullOrEmpty()) {
                add(activity.button2Label to activity.button2Url)
            }
        }
        val activityUrl = songId?.let { "${DiscordDefaults.YOUTUBE_WATCH_URL}$it" }

        return try {
            val largeImageUrl = activity.largeImage
            val smallImageUrl = activity.smallImage
            val anyImages = !largeImageUrl.isNullOrEmpty() || !smallImageUrl.isNullOrEmpty()
            val largeCached = if (anyImages) largeImageUrl?.let { DiscordExternalAssets.peekCache(it) } else null
            val smallCached = if (anyImages) smallImageUrl?.let { DiscordExternalAssets.peekCache(it) } else null

            val payload = if (largeCached != null || smallCached != null || !anyImages) {
                DiscordPresence.buildActivity(
                    name = activity.name.orEmpty(),
                    type = activityTypeToEnum(activity.activityType),
                    url = activityUrl,
                    details = activity.details,
                    state = activity.state,
                    largeImage = largeCached ?: largeImageUrl,
                    largeText = activity.largeText,
                    smallImage = smallCached ?: smallImageUrl,
                    smallText = activity.smallText,
                    startMs = activity.startTimestamp.takeIf { it > 0L },
                    endMs = activity.endTimestamp?.takeIf { it > 0L },
                    buttons = buttons,
                )
            } else {
                DiscordPresence.buildActivity(
                    name = activity.name.orEmpty(),
                    type = activityTypeToEnum(activity.activityType),
                    url = activityUrl,
                    details = activity.details,
                    state = activity.state,
                    startMs = activity.startTimestamp.takeIf { it > 0L },
                    endMs = activity.endTimestamp?.takeIf { it > 0L },
                    buttons = buttons,
                )
            }

            val presenceJson = DiscordPresence.buildPresenceUpdate(
                status = PresenceStatus.Online,
                activities = listOf(payload),
            )
            gateway.presenceUpdate(presenceJson)
            lastActivity = payload
            currentSongId = songId
            currentIsPlaying = isPlaying
            Timber.tag(TAG).i("refreshPresence: sent (large=%s, small=%s)", largeCached?.take(40), smallCached?.take(40))
            RefreshResult.Success
        } catch (e: IllegalStateException) {
            Timber.tag(TAG).w(e, "refreshPresence: gateway not open")
            RefreshResult.Error
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "refreshPresence: failed")
            RefreshResult.Error
        }
    }

    private fun activityTypeToEnum(code: Int): ActivityType = when (code) {
        0 -> ActivityType.Playing
        1 -> ActivityType.Streaming
        2 -> ActivityType.Listening
        3 -> ActivityType.Watching
        4 -> ActivityType.Custom
        5 -> ActivityType.Competing
        else -> ActivityType.Listening
    }
}
