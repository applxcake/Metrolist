package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
private data class PotRequestBody(val video_id: String)

class DesktopTokenProvider : TokenProvider {
    companion object {
        private const val TAG = "DesktopTokenProvider"
    }

    private var process: Process? = null
    private val client =
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    override suspend fun getPoToken(
        identifier: String,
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
                        .post("http://127.0.0.1:4416/get_pot") {
                            contentType(ContentType.Application.Json)
                            setBody(PotRequestBody(identifier))
                        }.body()
                val token =
                    response["poToken"]?.jsonPrimitive?.content
                        ?: response["po_token"]?.jsonPrimitive?.content
                        ?: response["token"]?.jsonPrimitive?.content
                YtLogger.d(
                    TAG,
                    "getPoToken target=${identifier.poTokenTargetLabel()} tokenAvailable=${!token.isNullOrBlank()} elapsed=${kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds() - startTime}ms",
                )
                token
            } catch (e: Exception) {
                YtLogger.e(TAG, "getPoToken failed target=${identifier.poTokenTargetLabel()}", e)
                null
            }
        }

    private fun String.poTokenTargetLabel(): String =
        if (matches(Regex("^[A-Za-z0-9_-]{11}$"))) "video" else "visitorData"

    override suspend fun prewarm(cookie: String?) {
        withContext(Dispatchers.IO) {
            ensureServerRunning()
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

        val userDir = System.getProperty("user.dir")
        if (userDir != null) {
            searchPaths.add(java.io.File(userDir, binaryName).absolutePath)

            val externalDirSuffix =
                when {
                    OsUtil.isWindows -> "external/windows"
                    OsUtil.isMac -> "external/macos"
                    else -> "external/linux"
                }
            searchPaths.add(java.io.File(userDir, externalDirSuffix).resolve(binaryName).absolutePath)
            searchPaths.add(java.io.File(userDir, "external").resolve(binaryName).absolutePath)
        }

        searchPaths.add(binaryName) // PATH lookup

        for (path in searchPaths) {
            try {
                val pb =
                    ProcessBuilder(
                        path, "server", "--port", "4416",
                    )
                        .redirectErrorStream(true)
                val p = pb.start()
                process = p
                val deadlineMs = 5_000L
                val pollIntervalMs = 100L
                val startMs = System.currentTimeMillis()
                var started = false
                while (System.currentTimeMillis() - startMs < deadlineMs) {
                    Thread.sleep(pollIntervalMs)
                    if (isServerRunning()) {
                        started = true
                        break
                    }
                }
                if (started) {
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
