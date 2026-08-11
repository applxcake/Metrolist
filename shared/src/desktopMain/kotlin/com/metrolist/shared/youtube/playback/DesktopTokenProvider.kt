package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.strategy.PoTokenProviderKind
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest

@Serializable
private data class PotRequestBody(
    val content_binding: String,
)

@Serializable
private data class PotResponse(
    val poToken: String,
    val contentBinding: String,
)

class DesktopTokenProvider : TokenProvider {
    override val capabilities =
        TokenProviderCapabilities(
            providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
            usesWebView = false,
        )

    companion object {
        private const val TAG = "DesktopTokenProvider"
    }

    private val mutex = Mutex()
    private var process: Process? = null
    private val client =
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    override suspend fun getPoToken(
        videoId: String,
        visitorData: String,
        cookie: String?,
    ): PoTokenResult? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val startTime =
                    kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds()
                ensureServerRunning()
                try {
                    val playerToken = requestToken(visitorData)
                    val streamingToken = requestToken(videoId)
                    if (playerToken.contentBinding != visitorData || streamingToken.contentBinding != videoId) {
                        YtLogger.w(TAG, "getPoToken rejected mismatched content binding")
                        return@withLock null
                    }
                    YtLogger.d(
                        TAG,
                        "getPoToken target=visitor+video elapsed=${kotlin.time.Clock.System
                            .now()
                            .toEpochMilliseconds() - startTime}ms",
                    )
                    PoTokenResult(
                        playerRequestToken = playerToken.poToken,
                        streamingDataToken = streamingToken.poToken,
                        visitorData = visitorData,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    YtLogger.e(TAG, "getPoToken failed target=visitor+video", e)
                    null
                }
            }
        }

    private suspend fun requestToken(contentBinding: String): PotResponse =
        client
            .post("http://127.0.0.1:4416/get_pot") {
                contentType(ContentType.Application.Json)
                setBody(PotRequestBody(contentBinding))
            }.body()

    override suspend fun prewarm(cookie: String?) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val startTime = System.currentTimeMillis()
                ensureServerRunning()
                if (isServerRunning()) {
                    try {
                        requestToken("prewarm")
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // Playback will report a concrete token error if the best-effort prewarm did not recover.
                    }
                }
                YtLogger.d(
                    TAG,
                    "PO token sidecar prewarmed elapsed=${System.currentTimeMillis() - startTime}ms",
                )
            }
        }
    }

    override suspend fun close() {
        withContext(Dispatchers.IO) {
            mutex.withLock { shutdown() }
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
                OsUtil.isWindows -> "windows/bgutil-ytdlp-pot-provider-rs.exe"
                OsUtil.isMac -> "macos/bgutil-ytdlp-pot-provider-rs"
                else -> "linux/bgutil-ytdlp-pot-provider-rs"
            }

        val path = trustedSidecarPath(binaryName)
        if (path == null) {
            YtLogger.w(TAG, "Bundled PO token sidecar is unavailable or not executable")
            return
        }

        try {
            val pb =
                ProcessBuilder(
                    path,
                    "server",
                    "--port",
                    "4416",
                ).redirectErrorStream(true)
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
                YtLogger.d(TAG, "PO token sidecar started")
                return
            } else {
                p.destroyForcibly()
            }
        } catch (e: Exception) {
            YtLogger.w(TAG, "Failed to start bundled PO token sidecar: ${e.message}")
            return
        }
        YtLogger.w(TAG, "Bundled PO token sidecar exited before it could accept connections")
    }

    private fun trustedSidecarPath(binaryName: String): String? {
        val resourcesDir = System.getProperty("compose.application.resources.dir")
        val candidate =
            if (resourcesDir != null) {
                val dir = java.io.File(resourcesDir)
                // sidecar binaries are in platform-specific subfolders (e.g. windows/bgutil...)
                java.io.File(dir, binaryName).takeIf { it.exists() }
                    ?: java.io.File(dir, binaryName.substringAfterLast('/')).takeIf { it.exists() }
            } else {
                // Dev mode fallback
                java.io.File("desktopApp/src/desktopMain/resources", binaryName).takeIf { it.exists() }
                    ?: java.io.File("shared/src/desktopMain/resources", binaryName).takeIf { it.exists() }
            }

        if (candidate == null || !candidate.isFile) return null

        // Skip execute/sha256 checks in dev mode if they are annoying,
        // but for now let's keep them if the property was set.
        if (!candidate.canExecute()) {
            candidate.setExecutable(true)
        }

        if (resourcesDir != null) {
            val resourcesRoot = java.io.File(resourcesDir).canonicalFile
            if (!candidate.toPath().toAbsolutePath().startsWith(resourcesRoot.toPath().toAbsolutePath())) return null
            if (!candidate.canExecute()) return null
            if (!hasExpectedSha256(candidate)) return null
        }
        return candidate.absolutePath
    }

    private fun hasExpectedSha256(candidate: java.io.File): Boolean {
        val expected =
            java.io
                .File("${candidate.absolutePath}.sha256")
                .takeIf { it.isFile }
                ?.readText()
                ?.trim()
        if (expected.isNullOrBlank()) return false
        val actual =
            MessageDigest
                .getInstance("SHA-256")
                .digest(candidate.readBytes())
                .joinToString("") { "%02x".format(it) }
        return actual.equals(expected, ignoreCase = true)
    }

    fun shutdown() {
        process?.destroyForcibly()
        process = null
        runCatching { client.close() }
    }
}
