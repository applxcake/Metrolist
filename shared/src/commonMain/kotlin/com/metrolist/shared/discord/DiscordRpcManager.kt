@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.discord

import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.MetrolistClock
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

@Serializable
data class DiscordUser(
    val id: String,
    val username: String,
    val name: String,
    val avatar: String?,
)

data class DiscordErrorInfo(
    val type: String,
    val message: String,
)

object DiscordRpcManager {
    private const val TAG = "DiscordSvc"
    private const val DISCORD_APP_ID = "1447278780795064401"

    @Volatile private var initialized: Boolean = false

    @Volatile private var shuttingDown: Boolean = false

    @Volatile private var ready: Boolean = false

    @Volatile private var authorized: Boolean = false

    @Volatile private var accessToken: String? = null

    @Volatile private var lastActivity: ActivityPayload? = null

    @Volatile private var pendingPresence: PresenceAttempt? = null

    @Volatile private var currentSongId: String? = null

    @Volatile private var currentIsPlaying: Boolean = false

    @Volatile private var imageResolutionJob: Job? = null

    @Volatile private var currentActivityHadImages: Boolean = false

    @Volatile private var needsPresenceResend: Boolean = false

    @Volatile private var pendingActivity: PendingActivity? = null

    @Volatile private var presenceGeneration = 0L
    private val reconnectMutex = Mutex()

    @Volatile private var lastFailedToken: String? = null

    private val _accessTokenFlow = MutableStateFlow<String?>(null)
    val accessTokenFlow: StateFlow<String?> = _accessTokenFlow

    private val _connectionStatus = MutableStateFlow(Status.Disconnected)
    val connectionStatus: StateFlow<Status> = _connectionStatus

    private val _lastError = MutableStateFlow<DiscordErrorInfo?>(null)
    val lastError: StateFlow<DiscordErrorInfo?> = _lastError

    private val _currentUser = MutableStateFlow<DiscordUser?>(null)
    val currentUser: StateFlow<DiscordUser?> = _currentUser

    private val _settingsChanged = MutableStateFlow(0)
    val settingsChanged: StateFlow<Int> = _settingsChanged

    private var scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var httpClient: HttpClient? = null
    private var gateway: DiscordGateway? = null

    val auth: DiscordAuth by lazy { DiscordAuth(httpClient!!) }

    enum class Status { Disconnected, Authorizing, Connected }

    enum class RefreshResult { Success, RateLimited, NotReady, Error }

    private data class PendingActivity(
        val activity: DiscordActivity,
        val songId: String?,
        val isPlaying: Boolean,
        val status: PresenceStatus,
    )

    private data class PresenceAttempt(
        val generation: Long,
        val activity: ActivityPayload?,
    )

    fun notifySettingsChanged() {
        _settingsChanged.value++
        currentSongId = null
        currentIsPlaying = false
    }

    fun isReady(): Boolean = ready && !shuttingDown

    fun isInitialized(): Boolean = initialized

    fun isAuthorized(): Boolean = authorized

    fun getAccessToken(): String? = accessToken

    fun init(httpClient: HttpClient) {
        if (initialized && scope.isActive) return
        if (!scope.isActive) scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        this.httpClient = httpClient
        this.gateway = DiscordGateway(DISCORD_APP_ID, { "Bearer ${accessToken ?: ""}" }, scope, httpClient)

        shuttingDown = false
        initialized = true
        _connectionStatus.value = Status.Disconnected
        startEventCollection()

        scope.launch {
            val saved = DiscordTokenStore.retrieve()
            if (!saved.isNullOrEmpty()) {
                reconnectWithToken(saved)
            }
        }
    }

    private fun startEventCollection() {
        scope.launch {
            gateway?.events?.collect { event -> handleGatewayEvent(event) }
        }
    }

    fun isShowingSong(
        songId: String,
        isPlaying: Boolean,
    ): Boolean {
        if (currentSongId != songId || currentIsPlaying != isPlaying) return false
        if (lastActivity == null) return false
        return true
    }

    fun setError(
        type: String,
        message: String? = null,
    ) {
        _lastError.value = DiscordErrorInfo(type, message ?: type)
    }

    fun clearLastError() {
        _lastError.value = null
    }

    fun storeAndConnect(
        accessToken: String,
        refreshToken: String,
        expiresInSec: Long,
    ) {
        DiscordTokenStore.storeFull(accessToken, refreshToken, expiresInSec)
        this.accessToken = accessToken
        _accessTokenFlow.value = accessToken

        scope.launch {
            reconnectMutex.withLock {
                performConnection(accessToken)
            }
        }
    }

    private suspend fun performConnection(token: String) {
        _connectionStatus.value = Status.Authorizing
        ready = false
        authorized = false
        try {
            gateway?.close(4000, "re-authorizing")
            gateway?.connect()
            gateway?.identify("Bearer $token")
            authorized = true
        } catch (e: Throwable) {
            Logger.e(TAG, "Failed to connect", e)
            _connectionStatus.value = Status.Disconnected
            ready = false
            setError("discord_error_connection_failed", e.message)
        }
    }

    suspend fun fetchCurrentUser(token: String): DiscordUser? {
        val client = httpClient ?: return null
        return try {
            val response =
                client.get("https://discord.com/api/v10/users/@me") {
                    header("Authorization", "Bearer $token")
                }
            if (response.status.value in 200..299) {
                val json = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                val id = json["id"]?.jsonPrimitive?.content ?: ""
                val username = json["username"]?.jsonPrimitive?.content ?: ""
                val name = json["global_name"]?.jsonPrimitive?.content ?: username
                val avatarHash = json["avatar"]?.jsonPrimitive?.contentOrNull
                val avatar = if (!avatarHash.isNullOrEmpty()) "https://cdn.discordapp.com/avatars/$id/$avatarHash.png" else null
                DiscordUser(id, username, name, avatar)
            } else {
                null
            }
        } catch (e: Throwable) {
            Logger.e(TAG, "fetchCurrentUser failed", e)
            null
        }
    }

    fun setActivity(
        activity: DiscordActivity,
        songId: String? = null,
        isPlaying: Boolean = true,
        status: PresenceStatus = PresenceStatus.Online,
    ) {
        if (shuttingDown) return
        if (!isPlaying) {
            clear()
            return
        }
        val samePending =
            pendingActivity?.let { it.songId == songId && it.status == status && sameDiscordActivity(it.activity, activity) } == true
        pendingActivity = PendingActivity(activity, songId, isPlaying, status)
        if (!ready) return

        currentActivityHadImages = !activity.largeImage.isNullOrEmpty() || !activity.smallImage.isNullOrEmpty()

        val buttons =
            buildList {
                if (!activity.button1Label.isNullOrEmpty() && !activity.button1Url.isNullOrEmpty()) {
                    add(activity.button1Label to activity.button1Url)
                }
                if (!activity.button2Label.isNullOrEmpty() && !activity.button2Url.isNullOrEmpty()) {
                    add(activity.button2Label to activity.button2Url)
                }
            }

        if (!samePending) imageResolutionJob?.cancel()
        val activityUrl = songId?.let { "${DiscordDefaults.YOUTUBE_WATCH_URL}$it" }

        val largeImageUrl = activity.largeImage
        val smallImageUrl = activity.smallImage
        val largeCached = largeImageUrl?.let { DiscordExternalAssets.peekCache(it) }
        val smallCached = smallImageUrl?.let { DiscordExternalAssets.peekCache(it) }
        val allCached = (largeImageUrl == null || largeCached != null) && (smallImageUrl == null || smallCached != null)

        if (allCached && (largeImageUrl != null || smallImageUrl != null)) {
            sendPresence(activity, status, activityUrl, largeCached, smallCached, buttons)
            return
        }

        // Send text-only first
        sendPresence(activity, status, activityUrl, null, null, buttons)

        // Resolve images in background
        if (!currentActivityHadImages || accessToken == null || (samePending && imageResolutionJob?.isActive == true)) return

        imageResolutionJob =
            scope.launch {
                val client = httpClient ?: return@launch
                val token = accessToken ?: return@launch
                val resolved =
                    DiscordExternalAssets.resolveAll(
                        listOfNotNull(largeImageUrl, smallImageUrl),
                        DISCORD_APP_ID,
                        "Bearer $token",
                        client,
                    )

                val newLarge = largeImageUrl?.let { resolved[it] } ?: largeCached
                val newSmall = smallImageUrl?.let { resolved[it] } ?: smallCached

                if (newLarge != null || newSmall != null) {
                    if (!samePendingActivity(activity, songId, status)) return@launch
                    // Wait a bit to avoid rate limits if we just sent text-only
                    delay(2000)
                    if (!samePendingActivity(activity, songId, status)) return@launch
                    sendPresence(activity, status, activityUrl, newLarge, newSmall, buttons)
                }
            }
    }

    private fun samePendingActivity(
        activity: DiscordActivity,
        songId: String?,
        status: PresenceStatus,
    ): Boolean = pendingActivity?.let { it.songId == songId && it.status == status && sameDiscordActivity(it.activity, activity) } == true

    private fun sendPresence(
        activity: DiscordActivity,
        status: PresenceStatus,
        url: String?,
        largeImage: String?,
        smallImage: String?,
        buttons: List<Pair<String, String>>,
    ) {
        if (shuttingDown || pendingActivity == null) return
        val payload =
            DiscordPresence.buildActivity(
                name = activity.name ?: "",
                type = activityTypeFromInt(activity.activityType),
                applicationId = DISCORD_APP_ID,
                url = url,
                details = activity.details,
                state = activity.state,
                largeImage = largeImage,
                largeText = activity.largeText,
                smallImage = smallImage,
                smallText = activity.smallText,
                startMs = activity.startTimestamp.takeIf { it > 0 },
                endMs = activity.endTimestamp?.takeIf { it > 0 },
                buttons = buttons,
            )
        val pendingClear = pendingPresence?.activity == null && pendingPresence != null
        if (!pendingClear && !shouldSendDiscordPresence(lastActivity, pendingPresence?.activity, payload, needsPresenceResend)) return
        val generation = ++presenceGeneration
        val attempt = PresenceAttempt(generation, payload)
        pendingPresence = attempt
        val json = DiscordPresence.buildPresenceUpdate(status, activities = listOf(payload))
        Logger.i(TAG, "presence attempt generation=$generation images=${largeImage != null || smallImage != null}")
        gateway?.send(
            json,
            onSuccess = success@{
                if (pendingPresence != attempt || generation != presenceGeneration || pendingActivity == null) return@success
                lastActivity = payload
                currentSongId = pendingActivity?.songId
                currentIsPlaying = pendingActivity?.isPlaying == true
                needsPresenceResend = false
                pendingPresence = null
                Logger.i(TAG, "presence submitted generation=$generation")
            },
            onFailure = failure@{
                if (pendingPresence != attempt || generation != presenceGeneration) return@failure
                pendingPresence = null
                needsPresenceResend = true
                Logger.w(TAG, "presence failed generation=$generation")
            },
        )
    }

    private fun activityTypeFromInt(type: Int): ActivityType =
        when (type) {
            0 -> ActivityType.Playing
            1 -> ActivityType.Streaming
            2 -> ActivityType.Listening
            3 -> ActivityType.Watching
            5 -> ActivityType.Competing
            else -> ActivityType.Listening
        }

    fun clear() {
        if (shuttingDown) return
        if (pendingPresence?.activity == null && pendingPresence != null) return
        presenceGeneration++
        pendingActivity = null
        imageResolutionJob?.cancel()
        imageResolutionJob = null
        val priorAttempt = pendingPresence
        if (lastActivity == null && priorAttempt?.activity == null) return
        val generation = presenceGeneration
        val attempt = PresenceAttempt(generation, null)
        pendingPresence = attempt
        if (!ready) {
            pendingPresence = null
            currentSongId = null
            currentIsPlaying = false
            lastActivity = null
            needsPresenceResend = false
            return
        }
        val json = DiscordPresence.buildPresenceUpdate(PresenceStatus.Online, activities = emptyList())
        Logger.i(TAG, "presence clear attempt")
        gateway?.send(
            json,
            onSuccess = success@{
                if (pendingPresence != attempt || generation != presenceGeneration || pendingActivity != null) return@success
                currentSongId = null
                currentIsPlaying = false
                lastActivity = null
                needsPresenceResend = false
                pendingPresence = null
                Logger.i(TAG, "presence clear submitted")
            },
            onFailure = failure@{
                if (pendingPresence != attempt || generation != presenceGeneration) return@failure
                pendingPresence = null
                needsPresenceResend = true
                Logger.w(TAG, "presence clear failed")
            },
        )
    }

    fun reconnectWithToken(token: String) {
        if (!initialized || shuttingDown) return
        accessToken = token
        _accessTokenFlow.value = token
        scope.launch {
            reconnectMutex.withLock {
                val expiresAt = DiscordTokenStore.getExpiresAt()
                val nowSec = MetrolistClock.nowMs() / 1000
                if (expiresAt > 0 && (expiresAt - nowSec) < 3600) {
                    try {
                        val refreshToken = DiscordTokenStore.getRefreshToken()
                        if (refreshToken != null) {
                            val auth = DiscordAuth(httpClient!!)
                            val res = auth.refresh(refreshToken)
                            DiscordTokenStore.storeFull(res.accessToken, res.refreshToken, res.expiresInSec)
                            accessToken = res.accessToken
                            _accessTokenFlow.value = res.accessToken
                        }
                    } catch (e: Throwable) {
                        Logger.e(TAG, "Token refresh failed", e)
                        _connectionStatus.value = Status.Disconnected
                        setError("discord_error_token_refresh_failed", e.message)
                        return@withLock
                    }
                }

                gateway?.resetForFreshIdentify()
                performConnection(accessToken ?: token)
            }
        }
    }

    private suspend fun refreshAndReconnect() {
        val refreshToken = DiscordTokenStore.getRefreshToken() ?: return
        try {
            val authClient = httpClient ?: return
            val authService = DiscordAuth(authClient)
            val res = authService.refresh(refreshToken)
            DiscordTokenStore.storeFull(res.accessToken, res.refreshToken, res.expiresInSec)
            reconnectWithToken(res.accessToken)
        } catch (e: Throwable) {
            Logger.e(TAG, "Token refresh failed", e)
            _connectionStatus.value = Status.Disconnected
            setError("discord_error_token_refresh_failed", e.message)
        }
    }

    fun refreshPresence(
        activity: DiscordActivity,
        songId: String? = null,
        isPlaying: Boolean = true,
    ): RefreshResult {
        if (!ready) return RefreshResult.NotReady
        setActivity(activity, songId, isPlaying)
        return RefreshResult.Success
    }

    private fun handleGatewayEvent(event: GatewayEvent) {
        if (shuttingDown) return
        when (event) {
            is GatewayEvent.Ready, is GatewayEvent.Resumed -> {
                gateway?.markReady()
                ready = true
                authorized = true
                _connectionStatus.value = Status.Connected
                lastFailedToken = null
                pendingActivity?.let { setActivity(it.activity, it.songId, it.isPlaying, it.status) }
                scope.launch {
                    val user = fetchCurrentUser(accessToken ?: "")
                    _currentUser.value = user
                }
            }

            is GatewayEvent.Disconnected -> {
                Logger.w(TAG, "Gateway disconnected (code=${event.code})")
                ready = false
                needsPresenceResend = pendingActivity != null
                _connectionStatus.value = Status.Disconnected
                if (event.code == 4004) {
                    lastFailedToken = accessToken
                }
            }

            is GatewayEvent.RefreshToken -> {
                scope.launch {
                    val token = accessToken
                    if (token != null && token != lastFailedToken) {
                        reconnectWithToken(token)
                    } else if (token != null) {
                        Logger.w(TAG, "Gateway loop detected for 4004, attempting refresh")
                        refreshAndReconnect()
                    }
                }
            }

            else -> {}
        }
    }

    fun disconnect() {
        gateway?.close()
    }

    suspend fun destroy() {
        if (!initialized || shuttingDown) return
        val shouldClear = ready
        shuttingDown = true
        ready = false
        authorized = false
        val activeGateway = gateway
        presenceGeneration++
        pendingActivity = null
        imageResolutionJob?.cancel()
        imageResolutionJob = null
        try {
            flushDiscordPresenceBeforeClose(shouldClear) { clearPresence ->
                val finalFrame =
                    if (clearPresence) {
                        DiscordPresence.buildPresenceUpdate(PresenceStatus.Online, activities = emptyList())
                    } else {
                        null
                    }
                activeGateway?.closeAndAwait(finalFrameJson = finalFrame)
            }
        } finally {
            initialized = false
            currentSongId = null
            currentIsPlaying = false
            pendingPresence = null
            lastActivity = null
            needsPresenceResend = false
            gateway = null
            _connectionStatus.value = Status.Disconnected
            scope.cancel()
        }
    }

    suspend fun reloadAfterRestore(httpClient: HttpClient) {
        destroy()
        accessToken = null
        _accessTokenFlow.value = null
        _currentUser.value = null
        _lastError.value = null
        lastFailedToken = null
        init(httpClient)
    }

    fun logout() {
        gateway?.close()
        accessToken = null
        _accessTokenFlow.value = null
        _currentUser.value = null
        DiscordTokenStore.clear()
        _connectionStatus.value = Status.Disconnected
        ready = false
        authorized = false
        pendingActivity = null
        pendingPresence = null
        lastActivity = null
    }
}

internal suspend fun flushDiscordPresenceBeforeClose(
    shouldClear: Boolean,
    timeoutMs: Long = 750L,
    shutdownGateway: suspend (clearPresence: Boolean) -> Unit,
) {
    require(timeoutMs > 0L)
    withTimeoutOrNull(timeoutMs.milliseconds) { shutdownGateway(shouldClear) }
}

internal fun shouldSendDiscordPresence(
    lastActivity: ActivityPayload?,
    pendingActivity: ActivityPayload?,
    nextActivity: ActivityPayload,
    needsResend: Boolean,
): Boolean =
    needsResend ||
        (!sameDiscordPresence(lastActivity, nextActivity) && !sameDiscordPresence(pendingActivity, nextActivity))

private fun sameDiscordActivity(
    first: DiscordActivity?,
    second: DiscordActivity,
): Boolean =
    first != null &&
        first.copy(startTimestamp = 0L, endTimestamp = null) == second.copy(startTimestamp = 0L, endTimestamp = null)

private fun sameDiscordPresence(
    first: ActivityPayload?,
    second: ActivityPayload,
): Boolean =
    first != null &&
        first.copy(startMs = null, endMs = null) == second.copy(startMs = null, endMs = null) &&
        timestampsClose(first.startMs, second.startMs) && timestampsClose(first.endMs, second.endMs)

private fun timestampsClose(
    first: Long?,
    second: Long?,
): Boolean = first == null || second == null || kotlin.math.abs(first - second) < PRESENCE_TIMESTAMP_TOLERANCE_MS

private const val PRESENCE_TIMESTAMP_TOLERANCE_MS = 250L
