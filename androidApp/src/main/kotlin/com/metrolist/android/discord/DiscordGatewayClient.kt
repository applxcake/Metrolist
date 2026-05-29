package com.metrolist.android.discord

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Base64
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readReason
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import timber.log.Timber

private const val TAG = "DiscordGateway"

private object GatewayOp {
    const val DISPATCH = 0
    const val HEARTBEAT = 1
    const val IDENTIFY = 2
    const val PRESENCE_UPDATE = 3
    const val RESUME = 6
    const val RECONNECT = 7
    const val INVALID_SESSION = 9
    const val HELLO = 10
    const val HEARTBEAT_ACK = 11
}

class DiscordGatewayClient(
    context: Context,
    private val tokenManager: DiscordTokenManager,
) {
    private val applicationContext = context.applicationContext
    private var webSocketSession: DefaultClientWebSocketSession? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var sessionId: String? = null
    private var lastSeq: Long = 0
    private var heartbeatInterval: Long = 0
    private var wsOpen = false
    private var isGatewayReady = false
    private var isDormant = false
    private var reconnectAttempts = 0
    private var lastHeartbeatAck = 0L
    private var currentActivity: GatewayActivity? = null
    private var resumeGatewayUrl: String? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val wsClient =
        HttpClient(Android) {
            install(WebSockets)
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            expectSuccess = false
        }

    private val restClient =
        HttpClient(Android) {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 10_000
                socketTimeoutMillis = 10_000
            }
            expectSuccess = false
        }

    private val resolvedImageCache =
        object : LinkedHashMap<String, String>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_CACHE_SIZE
        }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private fun takeWebSocketSession(): DefaultClientWebSocketSession? {
        val session = webSocketSession
        webSocketSession = null
        return session
    }

    private fun launchCloseWebSocket(reason: CloseReason) {
        val session = takeWebSocketSession()
        scope.launch {
            runCatching { session?.close(reason) }
        }
    }

    fun connect() {
        if (wsOpen || isDormant) {
            Timber.tag(TAG).d("connect() skipped: wsOpen=$wsOpen, isDormant=$isDormant")
            return
        }
        if (!tokenManager.hasToken()) {
            Timber.tag(TAG).w("No token available, skipping connect")
            return
        }

        Timber.tag(TAG).d("Connecting to Discord gateway...")
        reconnectJob?.cancel()
        reconnectJob =
            scope.launch {
                try {
                    val url = resumeGatewayUrl ?: "wss://gateway.discord.gg/?v=9&encoding=json"
                    val session =
                        wsClient.webSocketSession {
                            url(url)
                            header("User-Agent", "Discord-Android/314013;RNA")
                            header("Accept-Language", "en-US")
                            header("Cache-Control", "no-cache")
                            header("Pragma", "no-cache")
                        }

                    webSocketSession = session
                    wsOpen = true
                    isGatewayReady = false
                    Timber.tag(TAG).d("WebSocket opened")

                    try {
                        for (frame in session.incoming) {
                            when (frame) {
                                is Frame.Text -> {
                                    try {
                                        val payload = parsePayload(frame.readText())
                                        if (payload != null) {
                                            handlePayload(payload)
                                        }
                                    } catch (e: Exception) {
                                        Timber.tag(TAG).e(e, "Error parsing message")
                                    }
                                }

                                is Frame.Close -> {
                                    val reason = frame.readReason()
                                    Timber.tag(TAG).d(
                                        "WebSocket closing: %d %s",
                                        reason?.code?.toInt() ?: 1000,
                                        reason?.message ?: "",
                                    )
                                }

                                else -> {}
                            }
                        }
                        val reason = session.closeReason.await()
                        handleDisconnect(reason?.code?.toInt() ?: 1000)
                    } catch (e: Exception) {
                        val reason = runCatching { session.closeReason.await() }.getOrNull()
                        if (reason != null) {
                            handleDisconnect(reason.code.toInt())
                        } else {
                            Timber.tag(TAG).e(e, "WebSocket failure")
                            wsOpen = false
                            isGatewayReady = false
                            stopHeartbeat()
                            scheduleReconnect()
                        }
                    } finally {
                        if (webSocketSession === session) {
                            webSocketSession = null
                        }
                    }
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Failed to create WebSocket")
                    scheduleReconnect()
                }
            }
    }

    fun disconnect() {
        Timber.tag(TAG).d("Disconnecting from Discord gateway")
        isDormant = true
        stopHeartbeat()
        reconnectJob?.cancel()
        unregisterNetworkCallback()
        val session = takeWebSocketSession()
        wsOpen = false
        isGatewayReady = false
        sessionId = null
        lastSeq = 0
        currentActivity = null
        resumeGatewayUrl = null
        runBlocking(Dispatchers.IO) {
            runCatching { session?.close(CloseReason(CloseReason.Codes.NORMAL, "User disconnect")) }
        }
        restClient.close()
        wsClient.close()
        scope.cancel()
    }

    fun updatePresence(activity: GatewayActivity) {
        currentActivity = activity
        if (!wsOpen) {
            Timber.tag(TAG).d("WebSocket not open, connecting...")
            connect()
        } else if (!isGatewayReady) {
            Timber.tag(TAG).d("Gateway not ready yet, presence will be sent after READY")
        } else {
            scope.launch {
                val resolvedActivity = resolveActivityImages(activity)
                currentActivity = resolvedActivity
                sendPresenceUpdate()
            }
        }
    }

    fun clearPresence() {
        currentActivity = null
        if (isGatewayReady) {
            sendClearPresence()
        }
    }

    fun enterDormant() {
        Timber.tag(TAG).d("Entering dormant state")
        isDormant = true
        stopHeartbeat()
        reconnectJob?.cancel()
        launchCloseWebSocket(CloseReason(CloseReason.Codes.NORMAL, "Network lost"))
        wsOpen = false
        isGatewayReady = false
    }

    fun reconnect() {
        if (!isDormant) return
        Timber.tag(TAG).d("Reconnecting from dormant state")
        isDormant = false
        reconnectAttempts = 0
        connect()
    }

    fun registerNetworkCallback() {
        val connectivityManager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    Timber.tag(TAG).d("Network available")
                    if (isDormant) {
                        reconnect()
                    }
                }

                override fun onLost(network: Network) {
                    Timber.tag(TAG).d("Network lost")
                    enterDormant()
                }
            }
        val request =
            NetworkRequest
                .Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
        networkCallback?.let { callback ->
            connectivityManager.registerNetworkCallback(request, callback)
        }
    }

    private fun parsePayload(text: String): GatewayPayload? =
        try {
            json.decodeFromString(text)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to parse payload")
            null
        }

    private fun handlePayload(payload: GatewayPayload) {
        Timber.tag(TAG).d("RX op=${payload.op} t=${payload.t} s=${payload.s}")
        payload.s?.let { lastSeq = it }

        when (payload.op) {
            GatewayOp.HELLO -> handleHello(payload)
            GatewayOp.HEARTBEAT_ACK -> handleHeartbeatAck()
            GatewayOp.INVALID_SESSION -> handleInvalidSession(payload)
            GatewayOp.RECONNECT -> handleReconnect()
            GatewayOp.DISPATCH -> handleDispatch(payload)
            else -> Timber.tag(TAG).w("Unknown opcode: ${payload.op}")
        }
    }

    private fun handleHello(payload: GatewayPayload) {
        val data = payload.d?.jsonObject
        val interval = data?.get("heartbeat_interval")?.jsonPrimitive?.long ?: 41250L
        heartbeatInterval = interval

        Timber.tag(TAG).d("HELLO received, interval=${interval}ms")
        lastHeartbeatAck = System.currentTimeMillis()
        startHeartbeat()

        val existingSession = sessionId
        if (!existingSession.isNullOrEmpty() && lastSeq > 0) {
            Timber.tag(TAG).d("Resuming session")
            sendResume()
        } else {
            Timber.tag(TAG).d("Identifying new session")
            sendIdentify()
        }
    }

    private fun handleHeartbeatAck() {
        lastHeartbeatAck = System.currentTimeMillis()
    }

    private fun handleInvalidSession(payload: GatewayPayload) {
        val canResume =
            payload.d
                ?.jsonObject
                ?.get("resume")
                ?.jsonPrimitive
                ?.booleanOrNull == true
        if (canResume && !sessionId.isNullOrEmpty()) {
            Timber.tag(TAG).d("Invalid session, resuming")
            sendResume()
        } else {
            Timber.tag(TAG).d("Invalid session, re-identifying")
            sessionId = null
            lastSeq = 0
            sendIdentify()
        }
    }

    private fun handleReconnect() {
        Timber.tag(TAG).d("Server requested reconnect")
        stopHeartbeat()
        launchCloseWebSocket(CloseReason(CloseReason.Codes.NORMAL, "Server requested reconnect"))
        wsOpen = false
        isGatewayReady = false
        scheduleReconnect()
    }

    private fun handleDispatch(payload: GatewayPayload) {
        when (payload.t) {
            "READY" -> {
                val data = payload.d?.jsonObject
                sessionId = data?.get("session_id")?.jsonPrimitive?.content
                val resumeUrl = data?.get("resume_gateway_url")?.jsonPrimitive?.content
                resumeGatewayUrl = resumeUrl?.let { "$it/?v=9&encoding=json" }
                isGatewayReady = true
                reconnectAttempts = 0
                Timber.tag(TAG).d("READY, session_id=$sessionId, resume_url=$resumeGatewayUrl")
                currentActivity?.let { activity ->
                    scope.launch {
                        val resolved = resolveActivityImages(activity)
                        currentActivity = resolved
                        sendPresenceUpdate()
                    }
                }
            }

            "RESUMED" -> {
                isGatewayReady = true
                reconnectAttempts = 0
                Timber.tag(TAG).d("RESUMED")
                currentActivity?.let { activity ->
                    scope.launch {
                        val resolved = resolveActivityImages(activity)
                        currentActivity = resolved
                        sendPresenceUpdate()
                    }
                }
            }
        }
    }

    private fun handleDisconnect(code: Int) {
        wsOpen = false
        isGatewayReady = false
        stopHeartbeat()

        Timber.tag(TAG).d("Disconnect code: $code")
        when (code) {
            1000 -> {
            }

            4004 -> {
                Timber.tag(TAG).e("Authentication failed (4004), clearing token")
                scope.launch {
                    tokenManager.clearToken()
                }
                isDormant = true
            }

            1006 -> {
                enterDormant()
            }

            4000, 4001, 4002, 4005, 4008 -> {
                scheduleReconnect()
            }

            4003, 4007, 4009, 4010 -> {
                sessionId = null
                lastSeq = 0
                scheduleReconnect()
            }

            else -> {
                scheduleReconnect()
            }
        }
    }

    private fun sendIdentify() {
        val token = tokenManager.getToken() ?: return
        val payload =
            buildJsonObject {
                put("op", GatewayOp.IDENTIFY)
                put(
                    "d",
                    buildJsonObject {
                        put("token", token)
                        put("capabilities", 16381)
                        put("compress", false)
                        put("large_threshold", 100)
                        put(
                            "properties",
                            buildJsonObject {
                                put("os", "Android")
                                put("browser", "Discord Android")
                                put("device", "Generic Android Device")
                            },
                        )
                        put(
                            "client_state",
                            buildJsonObject {
                                put("guild_versions", buildJsonObject {})
                                put("highest_last_message_id", "0")
                                put("read_state_version", 0)
                                put("user_guild_settings_version", -1)
                                put("user_settings_version", -1)
                                put("private_channels_version", "0")
                                put("api_code_version", 0)
                            },
                        )
                        put(
                            "presence",
                            buildJsonObject {
                                put("status", "online")
                                put("since", 0)
                                put("activities", buildJsonArray {})
                                put("afk", false)
                            },
                        )
                        put(
                            "shard",
                            buildJsonArray {
                                add(0)
                                add(1)
                            },
                        )
                    },
                )
            }
        sendMessage(payload.toString())
        Timber.tag(TAG).d("Sent IDENTIFY")
    }

    private fun sendResume() {
        val token = tokenManager.getToken() ?: return
        val sid = sessionId ?: return
        val payload =
            buildJsonObject {
                put("op", GatewayOp.RESUME)
                put(
                    "d",
                    buildJsonObject {
                        put("token", token)
                        put("session_id", sid)
                        put("seq", lastSeq)
                    },
                )
            }
        sendMessage(payload.toString())
        Timber.tag(TAG).d("Sent RESUME")
    }

    private fun sendPresenceUpdate() {
        val activity = currentActivity ?: return
        val payload =
            buildJsonObject {
                put("op", GatewayOp.PRESENCE_UPDATE)
                put(
                    "d",
                    buildJsonObject {
                        put("since", JsonNull)
                        put(
                            "activities",
                            buildJsonArray {
                                add(buildActivityJsonObject(activity))
                            },
                        )
                        put("status", "online")
                        put("afk", false)
                    },
                )
            }
        sendMessage(payload.toString())
        Timber.tag(TAG).d("Sent presence update: ${activity.details}")
    }

    private fun sendClearPresence() {
        val payload =
            buildJsonObject {
                put("op", GatewayOp.PRESENCE_UPDATE)
                put(
                    "d",
                    buildJsonObject {
                        put("since", JsonNull)
                        put("activities", buildJsonArray {})
                        put("status", "online")
                        put("afk", false)
                    },
                )
            }
        sendMessage(payload.toString())
        Timber.tag(TAG).d("Cleared presence")
    }

    private fun sendHeartbeat() {
        val payload =
            buildJsonObject {
                put("op", GatewayOp.HEARTBEAT)
                put("d", lastSeq)
            }
        sendMessage(payload.toString())
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeatJob =
            scope.launch {
                var firstBeat = true
                while (isActive && wsOpen) {
                    val delayMs =
                        if (firstBeat) {
                            firstBeat = false
                            (heartbeatInterval * Math.random()).toLong()
                        } else {
                            heartbeatInterval
                        }
                    delay(delayMs)

                    val now = System.currentTimeMillis()
                    if (now - lastHeartbeatAck > heartbeatInterval * 2) {
                        Timber.tag(TAG).w("Heartbeat timeout, reconnecting")
                        val session = takeWebSocketSession()
                        scope.launch {
                            runCatching { session?.close(CloseReason(CloseReason.Codes.GOING_AWAY, "Heartbeat timeout")) }
                        }
                        break
                    }

                    sendHeartbeat()
                }
            }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnect() {
        if (isDormant) return
        if (reconnectAttempts >= 3) {
            Timber.tag(TAG).w("Max reconnect attempts reached, entering dormant")
            enterDormant()
            return
        }

        reconnectJob?.cancel()
        reconnectJob =
            scope.launch {
                val backoff = (2L shl reconnectAttempts) * 1000
                reconnectAttempts++
                Timber.tag(TAG).d("Reconnect attempt $reconnectAttempts in ${backoff}ms")
                delay(backoff)
                if (!isDormant) {
                    connect()
                }
            }
    }

    private fun sendMessage(jsonString: String) {
        val ws = webSocketSession
        if (ws == null) {
            Timber.tag(TAG).w("Cannot send: WebSocket is null")
            return
        }
        val safePreview =
            if (jsonString.contains("\"token\"")) {
                jsonString.replace(Regex("\"token\":\"[^\"]*\""), "\"token\":\"***\"")
            } else {
                jsonString
            }
        scope.launch {
            val success = runCatching { ws.send(Frame.Text(jsonString)) }.isSuccess
            Timber.tag(TAG).d("TX ($success): ${safePreview.take(120)}...")
        }
    }

    private fun buildActivityJsonObject(activity: GatewayActivity): JsonObject =
        buildJsonObject {
            put("name", activity.name)
            put("type", activity.type)
            activity.details?.let { put("details", it) }
            activity.state?.let { put("state", it) }
            if (activity.timestamps != null) {
                putJsonObject("timestamps") {
                    activity.timestamps.start?.let { put("start", it) }
                    activity.timestamps.end?.let { put("end", it) }
                }
            } else {
                put("timestamps", JsonNull)
            }
            activity.assets?.let { assets ->
                putJsonObject("assets") {
                    assets.largeImage?.let { put("large_image", it) }
                    assets.largeText?.let { put("large_text", it) }
                    assets.smallImage?.let { put("small_image", it) }
                    assets.smallText?.let { put("small_text", it) }
                }
            }
            activity.applicationId?.let { put("application_id", it) }
            put("instance", activity.instance)
        }

    private suspend fun resolveActivityImages(activity: GatewayActivity): GatewayActivity {
        val assets = activity.assets ?: return activity
        val largeImageUrl = assets.largeImage?.takeIf { it.startsWith("http") }
        val smallImageUrl = assets.smallImage?.takeIf { it.startsWith("http") }
        val imageUrls = listOfNotNull(largeImageUrl, smallImageUrl)
        if (imageUrls.isEmpty()) return activity

        val token = tokenManager.getToken() ?: return activity
        val appId = activity.applicationId ?: return activity

        val resolved = mutableMapOf<String, String>()
        val failed = mutableSetOf<String>()
        for (url in imageUrls) {
            resolvedImageCache[url]?.let {
                resolved[url] = it
                continue
            }
            val mpPath = fetchExternalAsset(token, appId, url)
            if (mpPath != null) {
                resolved[url] = mpPath
                resolvedImageCache[url] = mpPath
            } else {
                failed.add(url)
            }
        }

        if (resolved.isEmpty() && failed.isEmpty()) return activity

        val newAssets =
            assets.copy(
                largeImage = assets.largeImage?.let { url -> resolved[url] ?: "1447278780795064401" },
                smallImage = assets.smallImage?.let { url -> resolved[url] ?: "1447278780795064401" },
            )

        return activity.copy(assets = newAssets)
    }

    private suspend fun fetchExternalAsset(
        token: String,
        applicationId: String,
        imageUrl: String,
    ): String? {
        return try {
            val body =
                buildJsonObject {
                    putJsonArray("urls") {
                        add(imageUrl)
                    }
                }
            val superProps =
                Base64.encodeToString(
                    """{"os":"Android","browser":"Discord Android","device":"Generic Android Device"}""".toByteArray(Charsets.UTF_8),
                    Base64.NO_WRAP,
                )
            val response =
                restClient.post("https://discord.com/api/v9/applications/$applicationId/external-assets") {
                    header("Authorization", token)
                    header("User-Agent", "Discord-Android/314013;RNA")
                    header("Content-Type", "application/json")
                    header("X-Super-Properties", superProps)
                    setBody(body.toString())
                }
            if (!response.status.isSuccess()) {
                Timber.tag(TAG).w("External asset fetch failed: ${response.status.value} for $imageUrl")
                return null
            }
            val text = response.bodyAsText()
            Timber.tag(TAG).d("External asset response for $imageUrl: $text")
            val arr = json.parseToJsonElement(text).jsonArray
            val first = arr.firstOrNull()?.jsonObject
            val path = first?.get("external_asset_path")?.jsonPrimitive?.content
            if (path != null) {
                Timber.tag(TAG).d("Resolved external image: $imageUrl -> mp:$path")
                "mp:$path"
            } else {
                Timber.tag(TAG).w("No external_asset_path in response for $imageUrl")
                null
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to fetch external asset: $imageUrl")
            null
        }
    }

    private fun unregisterNetworkCallback() {
        try {
            val connectivityManager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            networkCallback?.let { connectivityManager.unregisterNetworkCallback(it) }
        } catch (_: Exception) {
        }
        networkCallback = null
    }

    companion object {
        private const val MAX_CACHE_SIZE = 20
    }
}
