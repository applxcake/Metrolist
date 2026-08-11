package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.strategy.PoTokenProviderKind
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.prepareGet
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
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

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

    private suspend fun ensureServerRunning() {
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

    private suspend fun startServer() {
        val binarySpec =
            when {
                OsUtil.isWindows -> BinarySpec(
                    resourceRelativePath = "windows/bgutil-ytdlp-pot-provider-rs.exe",
                    assetName = "bgutil-pot-windows-x64.zip",
                    executableInArchive = "bgutil-ytdlp-pot-provider-rs.exe",
                    binaryFileName = "bgutil-ytdlp-pot-provider-rs.exe",
                )
                OsUtil.isMac -> BinarySpec(
                    resourceRelativePath = "macos/bgutil-ytdlp-pot-provider-rs",
                    assetName = if (System.getProperty("os.arch").lowercase().contains("aarch64") ||
                        System.getProperty("os.arch").lowercase().contains("arm64")
                    ) "bgutil-pot-darwin-arm64.zip" else "bgutil-pot-darwin-x64.zip",
                    executableInArchive = "bgutil-ytdlp-pot-provider-rs",
                    binaryFileName = "bgutil-ytdlp-pot-provider-rs",
                )
                else -> BinarySpec(
                    resourceRelativePath = "linux/bgutil-ytdlp-pot-provider-rs",
                    assetName = "bgutil-pot-linux-x64.zip",
                    executableInArchive = "bgutil-ytdlp-pot-provider-rs",
                    binaryFileName = "bgutil-ytdlp-pot-provider-rs",
                )
            }

        val path =
            bundledSidecarPath(binarySpec)
                ?: cachedSidecarPath(binarySpec)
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

    /**
     * Resolves a binary shipped under `compose.application.resources.dir` (packaged
     * builds) or under one of the source-tree resource folders (dev runs).
     * A bundled binary must look like an actual native executable (ELF/Mach-O/PE
     * magic); the placeholder text file that lives in source control is rejected so
     * the download fallback always runs unless a real binary has been dropped in.
     */
    private fun bundledSidecarPath(spec: BinarySpec): String? {
        val resourcesDir = System.getProperty("compose.application.resources.dir")
        val candidates =
            if (resourcesDir != null) {
                val dir = File(resourcesDir)
                listOf(
                    File(dir, spec.resourceRelativePath),
                    File(dir, spec.binaryFileName),
                )
            } else {
                listOf(
                    File("desktopApp/src/desktopMain/resources", spec.resourceRelativePath),
                    File("shared/src/desktopMain/resources", spec.resourceRelativePath),
                )
            }
        val candidate = candidates.firstOrNull { isLikelyNativeBinary(it) } ?: return null
        if (!candidate.canExecute()) {
            candidate.setExecutable(true)
            if (!candidate.canExecute()) return null
        }
        return candidate.absolutePath
    }

    private fun isLikelyNativeBinary(file: File): Boolean {
        if (!file.isFile || file.length() < 4) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                if (input.read(header) != 4) return false
                if (header[0] == 0x7F.toByte() && header[1] == 'E'.code.toByte() && header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte()) return true
                if (header[0] == 0xCF.toByte() && header[1] == 0xFA.toByte() && header[2] == 0xED.toByte() && header[3] == 0xFE.toByte()) return true
                if (header[0] == 0xFE.toByte() && header[1] == 0xED.toByte() && header[2] == 0xFA.toByte() && header[3] == 0xCE.toByte()) return true
                if (header[0] == 'M'.code.toByte() && header[1] == 'Z'.code.toByte()) return true
                false
            }
        }.getOrDefault(false)
    }

    /**
     * Returns the path to a sidecar binary in the user's cache directory. If no
     * binary is present yet, downloads and extracts the matching release asset
     * from the official upstream repository into
     * `$XDG_CACHE_HOME/metrolist/bgutil-pot-provider/`. The binary must be
     * present and executable regardless of whether the user is logged in, so the
     * download runs from the same code path as any token request.
     */
    private suspend fun cachedSidecarPath(spec: BinarySpec): String? {
        val cacheRoot = File(XdgUtils.getXdgCacheHome(), "metrolist/bgutil-pot-provider")
        val target = File(cacheRoot, spec.binaryFileName)
        if (target.isFile && target.canExecute()) return target.absolutePath
        if (target.isFile && target.setExecutable(true) && target.canExecute()) return target.absolutePath

        return try {
            cacheRoot.mkdirs()
            val archive = File(cacheRoot, spec.assetName)
            if (!archive.isFile || archive.length() == 0L) {
                downloadAsset(spec.assetName, archive)
            }
            if (!archive.isFile || archive.length() == 0L) {
                YtLogger.w(TAG, "Failed to download PO token sidecar archive ${spec.assetName}")
                return null
            }
            extractExecutable(archive, spec.executableInArchive, target)
            if (!target.isFile || !target.setExecutable(true) || !target.canExecute()) {
                YtLogger.w(TAG, "Downloaded PO token sidecar is not executable")
                null
            } else {
                target.absolutePath
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "Bootstrap of PO token sidecar failed: ${e.message}")
            null
        }
    }

    private suspend fun downloadAsset(
        assetName: String,
        destination: File,
    ) {
        val url =
            "https://github.com/nicholasgasior/yt-dlp-bgutil-pot-provider-rs/releases/latest/download/$assetName"
        YtLogger.d(TAG, "Downloading PO token sidecar from $url")
        val bytes =
            client
                .prepareGet(url)
                .execute { response -> response.body<ByteArray>() }
        if (bytes.isEmpty()) {
            YtLogger.w(TAG, "Empty response while downloading PO token sidecar archive")
            return
        }
        FileOutputStream(destination).use { out ->
            out.write(bytes)
        }
    }

    private fun extractExecutable(
        archive: File,
        executableInArchive: String,
        target: File,
    ) {
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = File(entry.name).name
                if (name == executableInArchive) {
                    FileOutputStream(target).use { out ->
                        zip.copyTo(out)
                    }
                    break
                }
                entry = zip.nextEntry
            }
        }
        archive.delete()
    }

    private data class BinarySpec(
        val resourceRelativePath: String,
        val assetName: String,
        val executableInArchive: String,
        val binaryFileName: String,
    )

    fun shutdown() {
        process?.destroyForcibly()
        process = null
        runCatching { client.close() }
    }
}
