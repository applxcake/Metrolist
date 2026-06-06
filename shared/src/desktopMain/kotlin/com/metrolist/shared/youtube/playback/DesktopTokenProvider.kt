package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

class DesktopTokenProvider : TokenProvider {
    companion object {
        private const val TAG = "DesktopTokenProvider"
    }

    private var process: Process? = null
    private val client =
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    override suspend fun getPoToken(
        videoId: String,
        cookie: String?,
    ): String? =
        withContext(Dispatchers.IO) {
            val startTime =
                kotlin.time.Clock.System
                    .now()
                    .toEpochMilliseconds()
            ensureServerRunning()
            try {
                val response: JsonObject =
                    client
                        .get("http://127.0.0.1:4416/token") {
                            parameter("video_id", videoId)
                        }.body()
                val token =
                    response["po_token"]?.jsonPrimitive?.content
                        ?: response["poToken"]?.jsonPrimitive?.content
                        ?: response["token"]?.jsonPrimitive?.content
                YtLogger.d(
                    TAG,
                    "getPoToken videoId=$videoId tokenAvailable=${!token.isNullOrBlank()} elapsed=${kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds() - startTime}ms",
                )
                token
            } catch (e: Exception) {
                YtLogger.e(TAG, "getPoToken failed videoId=$videoId", e)
                null
            }
        }

    private fun ensureServerRunning() {
        if (isServerRunning()) return
        YtLogger.d(TAG, "PO token sidecar not running, attempting start")
        startServer()
    }

    private fun isServerRunning(): Boolean =
        try {
            java.net.Socket("127.0.0.1", 4416).use { it.isConnected }
        } catch (_: Exception) {
            false
        }

    private fun startServer() {
        val binaryName =
            when {
                OsUtil.isWindows -> "bgutil-ytdlp-pot-provider-rs.exe"
                else -> "bgutil-ytdlp-pot-provider-rs"
            }

        val searchPaths = mutableListOf<String>()
        System.getProperty("compose.application.resources.dir")?.let {
            searchPaths.add(
                java.io
                    .File(it)
                    .resolve(binaryName)
                    .absolutePath,
            )
        }
        searchPaths.add(java.io.File(System.getProperty("user.dir"), binaryName).absolutePath)
        searchPaths.add(binaryName) // PATH lookup

        for (path in searchPaths) {
            try {
                val pb =
                    ProcessBuilder(path, "server", "--port", "4416")
                        .redirectErrorStream(true)
                val p = pb.start()
                process = p
                // Give the server a moment to start
                Thread.sleep(800)
                if (isServerRunning()) {
                    YtLogger.d(TAG, "PO token sidecar started from path=$path")
                    return
                } else {
                    p.destroyForcibly()
                }
            } catch (_: Exception) {
                // try next path
            }
        }
        YtLogger.w(TAG, "Failed to start PO token sidecar from all candidate paths")
    }

    fun shutdown() {
        process?.destroyForcibly()
        process = null
    }
}
