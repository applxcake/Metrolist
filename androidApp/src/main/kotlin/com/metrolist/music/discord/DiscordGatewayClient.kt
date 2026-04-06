package com.metrolist.music.discord

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit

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
    private val tokenManager: DiscordTokenManager
) {
    private val applicationContext = context.applicationContext
    private var webSocket: WebSocket? = null
    private var wsClient: OkHttpClient? = null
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

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val restClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val resolvedImageCache = object : LinkedHashMap<String, String>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            return size > MAX_CACHE_SIZE
        }
    }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val webSocketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.d(TAG, "WebSocket opened")
            wsOpen = true
            isGatewayReady = false
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            scope.launch {
                try {
                    val payload = parsePayload(text)
                    if (payload != null) {
                        handlePayload(payload)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing message", e)
                }
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closing: $code $reason")
            handleDisconnect(code)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closed: $code $reason")
            handleDisconnect(code)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "WebSocket failure", t)
            wsOpen = false
            isGatewayReady = false
            stopHeartbeat()
            scheduleReconnect()
        }
    }

    fun connect() {
        if (wsOpen || isDormant) {
            Log.d(TAG, "connect() skipped: wsOpen=$wsOpen, isDormant=$isDormant")
            return
        }
        if (!tokenManager.hasToken()) {
            Log.w(TAG, "No token available, skipping connect")
            return
        }

        Log.d(TAG, "Connecting to Discord gateway...")
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            try {
                wsClient?.dispatcher?.executorService?.shutdown()
                val client = OkHttpClient.Builder()
                    .readTimeout(0, TimeUnit.MILLISECONDS)
                    .build()
                wsClient = client

                val url = resumeGatewayUrl ?: "wss://gateway.discord.gg/?v=9&encoding=json"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Discord-Android/314013;RNA")
                    .header("Accept-Language", "en-US")
                    .header("Cache-Control", "no-cache")
                    .header("Pragma", "no-cache")
                    .build()

                webSocket = client.newWebSocket(request, webSocketListener)
                Log.d(TAG, "WebSocket creation initiated")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create WebSocket", e)
                scheduleReconnect()
            }
        }
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting from Discord gateway")
        isDormant = true
        stopHeartbeat()
        reconnectJob?.cancel()
        scope.cancel()
        unregisterNetworkCallback()
        webSocket?.close(1000, "User disconnect")
        webSocket = null
        wsClient?.dispatcher?.executorService?.shutdownNow()
        wsClient = null
        wsOpen = false
        isGatewayReady = false
        sessionId = null
        lastSeq = 0
        currentActivity = null
        resumeGatewayUrl = null
    }

    fun updatePresence(activity: GatewayActivity) {
        currentActivity = activity
        if (!wsOpen) {
            Log.d(TAG, "WebSocket not open, connecting...")
            connect()
        } else if (!isGatewayReady) {
            Log.d(TAG, "Gateway not ready yet, presence will be sent after READY")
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
        Log.d(TAG, "Entering dormant state")
        isDormant = true
        stopHeartbeat()
        reconnectJob?.cancel()
        webSocket?.close(1000, "Network lost")
        webSocket = null
        wsOpen = false
        isGatewayReady = false
    }

    fun reconnect() {
        if (!isDormant) return
        Log.d(TAG, "Reconnecting from dormant state")
        isDormant = false
        reconnectAttempts = 0
        connect()
    }

    fun registerNetworkCallback() {
        val connectivityManager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.d(TAG, "Network available")
                if (isDormant) {
                    reconnect()
                }
            }

            override fun onLost(network: Network) {
                Log.d(TAG, "Network lost")
                enterDormant()
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        networkCallback?.let { callback ->
            connectivityManager.registerNetworkCallback(request, callback)
        }
    }

    private fun parsePayload(text: String): GatewayPayload? {
        return try {
            json.decodeFromString(text)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse payload", e)
            null
        }
    }

    private fun handlePayload(payload: GatewayPayload) {
        Log.d(TAG, "RX op=${payload.op} t=${payload.t} s=${payload.s}")
        payload.s?.let { lastSeq = it }

        when (payload.op) {
            GatewayOp.HELLO -> handleHello(payload)
            GatewayOp.HEARTBEAT_ACK -> handleHeartbeatAck()
            GatewayOp.INVALID_SESSION -> handleInvalidSession(payload)
            GatewayOp.RECONNECT -> handleReconnect()
            GatewayOp.DISPATCH -> handleDispatch(payload)
            else -> Log.w(TAG, "Unknown opcode: ${payload.op}")
        }
    }

    private fun handleHello(payload: GatewayPayload) {
        val data = payload.d?.jsonObject
        val interval = data?.get("heartbeat_interval")?.jsonPrimitive?.long ?: 41250L
        heartbeatInterval = interval

        Log.d(TAG, "HELLO received, interval=${interval}ms")
        lastHeartbeatAck = System.currentTimeMillis()
        startHeartbeat()

        val existingSession = sessionId
        if (!existingSession.isNullOrEmpty() && lastSeq > 0) {
            Log.d(TAG, "Resuming session")
            sendResume()
        } else {
            Log.d(TAG, "Identifying new session")
            sendIdentify()
        }
    }

    private fun handleHeartbeatAck() {
        lastHeartbeatAck = System.currentTimeMillis()
    }

    private fun handleInvalidSession(payload: GatewayPayload) {
        val canResume = payload.d?.jsonObject?.get("resume")?.jsonPrimitive?.booleanOrNull == true
        if (canResume && !sessionId.isNullOrEmpty()) {
            Log.d(TAG, "Invalid session, resuming")
            sendResume()
        } else {
            Log.d(TAG, "Invalid session, re-identifying")
            sessionId = null
            lastSeq = 0
            sendIdentify()
        }
    }

    private fun handleReconnect() {
        Log.d(TAG, "Server requested reconnect")
        stopHeartbeat()
        webSocket?.close(1000, "Server requested reconnect")
        webSocket = null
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
                Log.d(TAG, "READY, session_id=$sessionId, resume_url=$resumeGatewayUrl")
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
                Log.d(TAG, "RESUMED")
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

        Log.d(TAG, "Disconnect code: $code")
        when (code) {
            1000 -> {
            }
            4004 -> {
                Log.e(TAG, "Authentication failed (4004), clearing token")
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
        val payload = buildJsonObject {
            put("op", GatewayOp.IDENTIFY)
            put("d", buildJsonObject {
                put("token", token)
                put("capabilities", 16381)
                put("compress", false)
                put("large_threshold", 100)
                put("properties", buildJsonObject {
                    put("os", "Android")
                    put("browser", "Discord Android")
                    put("device", "Generic Android Device")
                })
                put("client_state", buildJsonObject {
                    put("guild_versions", buildJsonObject {})
                    put("highest_last_message_id", "0")
                    put("read_state_version", 0)
                    put("user_guild_settings_version", -1)
                    put("user_settings_version", -1)
                    put("private_channels_version", "0")
                    put("api_code_version", 0)
                })
                put("presence", buildJsonObject {
                    put("status", "online")
                    put("since", 0)
                    put("activities", buildJsonArray {})
                    put("afk", false)
                })
                put("shard", buildJsonArray {
                    add(0)
                    add(1)
                })
            })
        }
        sendMessage(payload.toString())
        Log.d(TAG, "Sent IDENTIFY")
    }

    private fun sendResume() {
        val token = tokenManager.getToken() ?: return
        val sid = sessionId ?: return
        val payload = buildJsonObject {
            put("op", GatewayOp.RESUME)
            put("d", buildJsonObject {
                put("token", token)
                put("session_id", sid)
                put("seq", lastSeq)
            })
        }
        sendMessage(payload.toString())
        Log.d(TAG, "Sent RESUME")
    }

    private fun sendPresenceUpdate() {
        val activity = currentActivity ?: return
        val payload = buildJsonObject {
            put("op", GatewayOp.PRESENCE_UPDATE)
            put("d", buildJsonObject {
                put("since", JsonNull)
                put("activities", buildJsonArray {
                    add(buildActivityJsonObject(activity))
                })
                put("status", "online")
                put("afk", false)
            })
        }
        sendMessage(payload.toString())
        Log.d(TAG, "Sent presence update: ${activity.details}")
    }

    private fun sendClearPresence() {
        val payload = buildJsonObject {
            put("op", GatewayOp.PRESENCE_UPDATE)
            put("d", buildJsonObject {
                put("since", JsonNull)
                put("activities", buildJsonArray {})
                put("status", "online")
                put("afk", false)
            })
        }
        sendMessage(payload.toString())
        Log.d(TAG, "Cleared presence")
    }

    private fun sendHeartbeat() {
        val payload = buildJsonObject {
            put("op", GatewayOp.HEARTBEAT)
            put("d", lastSeq)
        }
        sendMessage(payload.toString())
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeatJob = scope.launch {
            var firstBeat = true
            while (isActive && wsOpen) {
                val delayMs = if (firstBeat) {
                    firstBeat = false
                    (heartbeatInterval * Math.random()).toLong()
                } else {
                    heartbeatInterval
                }
                delay(delayMs)

                val now = System.currentTimeMillis()
                if (now - lastHeartbeatAck > heartbeatInterval * 2) {
                    Log.w(TAG, "Heartbeat timeout, reconnecting")
                    webSocket?.close(1001, "Heartbeat timeout")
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
            Log.w(TAG, "Max reconnect attempts reached, entering dormant")
            enterDormant()
            return
        }

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val backoff = (2L shl reconnectAttempts) * 1000
            reconnectAttempts++
            Log.d(TAG, "Reconnect attempt $reconnectAttempts in ${backoff}ms")
            delay(backoff)
            if (!isDormant) {
                connect()
            }
        }
    }

    private fun sendMessage(jsonString: String) {
        val ws = webSocket
        if (ws == null) {
            Log.w(TAG, "Cannot send: WebSocket is null")
            return
        }
        val success = ws.send(jsonString)
        val safePreview = if (jsonString.contains("\"token\"")) {
            jsonString.replace(Regex("\"token\":\"[^\"]*\""), "\"token\":\"***\"")
        } else {
            jsonString
        }
        Log.d(TAG, "TX ($success): ${safePreview.take(120)}...")
    }

    private fun buildActivityJsonObject(activity: GatewayActivity): JsonObject {
        return buildJsonObject {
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
                put("timestamps", kotlinx.serialization.json.JsonNull)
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
            resolvedImageCache[url]?.let { resolved[url] = it; continue }
            val mpPath = fetchExternalAsset(token, appId, url)
            if (mpPath != null) {
                resolved[url] = mpPath
                resolvedImageCache[url] = mpPath
            } else {
                failed.add(url)
            }
        }

        if (resolved.isEmpty() && failed.isEmpty()) return activity

        val newAssets = assets.copy(
            largeImage = assets.largeImage?.let { url -> resolved[url] ?: "1447278780795064401" },
            smallImage = assets.smallImage?.let { url -> resolved[url] ?: "1447278780795064401" },
        )

        return activity.copy(assets = newAssets)
    }

    private suspend fun fetchExternalAsset(token: String, applicationId: String, imageUrl: String): String? {
        return try {
            val body = buildJsonObject {
                putJsonArray("urls") {
                    add(imageUrl)
                }
            }
            val superProps = Base64.encodeToString(
                """{"os":"Android","browser":"Discord Android","device":"Generic Android Device"}""".toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            val request = Request.Builder()
                .url("https://discord.com/api/v9/applications/$applicationId/external-assets")
                .header("Authorization", token)
                .header("User-Agent", "Discord-Android/314013;RNA")
                .header("Content-Type", "application/json")
                .header("X-Super-Properties", superProps)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            restClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "External asset fetch failed: ${response.code} for $imageUrl")
                    return null
                }
                val text = response.body?.string() ?: return null
                Log.d(TAG, "External asset response for $imageUrl: $text")
                val arr = json.parseToJsonElement(text).jsonArray
                val first = arr.firstOrNull()?.jsonObject
                val path = first?.get("external_asset_path")?.jsonPrimitive?.content
                if (path != null) {
                    Log.d(TAG, "Resolved external image: $imageUrl -> mp:$path")
                    "mp:$path"
                } else {
                    Log.w(TAG, "No external_asset_path in response for $imageUrl")
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch external asset: $imageUrl", e)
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
