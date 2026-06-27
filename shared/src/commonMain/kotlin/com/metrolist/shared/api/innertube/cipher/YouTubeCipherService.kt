package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * Service for deobfuscating YouTube player cipher challenges.
 *
 * This service handles:
 * - N-parameter challenges (throttling prevention)
 * - Signature cipher challenges (URL decryption)
 *
 * Uses yt-dlp EJS (meriyah + embedded solver) when available, with regex-based
 * [PlayerScriptParser] as fallback for individual streams that EJS does not fix.
 */
class YouTubeCipherService(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "YouTubeCipherService"
    }

    private val engine = QuickJsEngine()
    private val ejs = EjsChallengeSolver(engine)
    private val cache = mutableMapOf<String, CachedSolver>()
    private val playerCodeCache = mutableMapOf<String, String>()
    private val playerCodeDownloads = mutableMapOf<String, CompletableDeferred<String>>()
    private val cacheMutex = Mutex()

    private data class PlayerCodeResult(
        val code: String,
        val source: String,
    )

    data class CachedSolver(
        val playerUrl: String,
        /** Full player JS; used for EJS preprocessed-player cache and fallbacks. */
        val playerCode: String,
        val nSolver: suspend (String) -> String?,
        val sigSolver: suspend (String) -> String?,
    )

    /**
     * Initialize the cipher service.
     */
    suspend fun initialize() {
        engine.initialize()
    }

    suspend fun prewarmEjs() {
        ejs.ensureLoaded()
    }

    suspend fun preloadPlayerCode(playerUrl: String) {
        val startMs = Clock.System.now().toEpochMilliseconds()
        try {
            val playerCode = getOrDownloadPlayerCode(playerUrl, cached = null)
            YtLogger.d(
                TAG,
                "player JS preload done source=${playerCode.source} size=${playerCode.code.length} elapsed=${Clock.System.now().toEpochMilliseconds() - startMs}ms playerUrl=$playerUrl",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.d(TAG, "player JS preload failed elapsed=${Clock.System.now().toEpochMilliseconds() - startMs}ms playerUrl=$playerUrl: ${e.message}")
        }
    }

    /**
     * Process streaming data formats and deobfuscate cipher URLs.
     *
     * @param playerUrl The URL of the YouTube player JS
     * @param formats The streaming formats from the player response
     * @return List of formats with deobfuscated URLs
     */
    suspend fun processFormats(
        playerUrl: String,
        formats: List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>,
    ): List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format> =
        withContext(Dispatchers.Default) {
            val totalStartMs = Clock.System.now().toEpochMilliseconds()
            initialize()
            if (formats.isEmpty()) return@withContext formats

            val cached = cacheMutex.withLock { cache[playerUrl] }
            val cipherFormats = formats.count { !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() }
            val nFormats = formats.count { it.url?.let { url -> url.contains("&n=") || url.contains("?n=") } == true }
            YtLogger.d(
                TAG,
                "processFormats start formats=${formats.size} cipherFormats=$cipherFormats nFormats=$nFormats cachedSolver=${cached != null} playerUrl=$playerUrl",
            )

            val playerCodeStartMs = Clock.System.now().toEpochMilliseconds()
            val playerCodeResult = getOrDownloadPlayerCode(playerUrl, cached)
            val playerCode = playerCodeResult.code
            YtLogger.d(
                TAG,
                "player JS ready source=${playerCodeResult.source} size=${playerCode.length} elapsed=${Clock.System.now().toEpochMilliseconds() - playerCodeStartMs}ms playerUrl=$playerUrl",
            )

            val working = formats.toMutableList()

            // --- Signature ciphers (batch EJS, then parser fallback) ---
            data class SigTask(
                val index: Int,
                val params: Map<String, String>,
                val useSignatureCipherField: Boolean,
            )

            data class NTask(
                val index: Int,
                val url: String,
                val nValue: String,
            )

            val sigTasks = mutableListOf<SigTask>()
            for ((i, format) in working.withIndex()) {
                val sc = format.signatureCipher
                if (!sc.isNullOrBlank()) {
                    val p = parseCipherParams(sc)
                    if (p["s"] != null && p["url"] != null) {
                        sigTasks.add(SigTask(i, p, useSignatureCipherField = true))
                    }
                    continue
                }
                val c = format.cipher
                if (!c.isNullOrBlank()) {
                    val p = parseCipherParams(c)
                    if (p["s"] != null && p["url"] != null) {
                        sigTasks.add(SigTask(i, p, useSignatureCipherField = false))
                    }
                }
            }

            var solvedNFromSignaturePass = emptyMap<String, String>()
            if (sigTasks.isNotEmpty()) {
                val sigChallenges = sigTasks.mapNotNull { it.params["s"] }.distinct()
                val nChallengesFromCipherUrls = sigTasks.mapNotNull { it.params["url"]?.extractNParameter() }.distinct()
                val requestOrder = buildList {
                    add("sig" to sigChallenges)
                    if (nChallengesFromCipherUrls.isNotEmpty()) add("n" to nChallengesFromCipherUrls)
                }
                val sigStartMs = Clock.System.now().toEpochMilliseconds()
                val ejsSig =
                    ejs.solve(
                        playerUrl = playerUrl,
                        fullPlayerJs = playerCode,
                        requestOrder = requestOrder,
                    )
                solvedNFromSignaturePass = ejsSig.nByChallenge
                YtLogger.d(
                    TAG,
                    "signature EJS done tasks=${sigTasks.size} unique=${sigChallenges.size} solved=${ejsSig.sigByChallenge.size} nUnique=${nChallengesFromCipherUrls.size} nSolved=${ejsSig.nByChallenge.size} elapsed=${Clock.System.now().toEpochMilliseconds() - sigStartMs}ms playerUrl=$playerUrl",
                )

                for (task in sigTasks) {
                    val s = task.params["s"] ?: continue
                    val solved = ejsSig.sigByChallenge[s]
                    if (solved != null) {
                        val url = task.params["url"] ?: continue
                        val sp = task.params["sp"] ?: "signature"
                        val joiner = if ('?' in url) "&" else "?"
                        val newUrl = "$url$joiner$sp=$solved"
                        val fmt = working[task.index]
                        working[task.index] =
                            if (task.useSignatureCipherField) {
                                fmt.copy(url = newUrl, signatureCipher = null)
                            } else {
                                fmt.copy(url = newUrl, cipher = null)
                            }
                    }
                }

                val failedSig = sigTasks.filter { it.params["s"] != null && ejsSig.sigByChallenge[it.params["s"]] == null }
                if (failedSig.isNotEmpty()) {
                    val fallbackStartMs = Clock.System.now().toEpochMilliseconds()
                    val solver = getOrCreateSolver(playerUrl, playerCode)
                    for (task in failedSig) {
                        val fmt = working[task.index]
                        working[task.index] = processFormatWithSolver(solver, fmt)
                    }
                    YtLogger.d(
                        TAG,
                        "signature fallback done failed=${failedSig.size} elapsed=${Clock.System.now().toEpochMilliseconds() - fallbackStartMs}ms playerUrl=$playerUrl",
                    )
                }
            }

            // --- n-parameter (batch EJS, then parser fallback) ---
            val nTasks = mutableListOf<NTask>()
            for ((i, format) in working.withIndex()) {
                val url = format.url ?: continue
                val nValue = url.extractNParameter() ?: continue
                nTasks.add(NTask(i, url, nValue))
            }

            if (nTasks.isNotEmpty()) {
                val nChallenges = nTasks.map { it.nValue }.distinct()
                val solvedN = solvedNFromSignaturePass.toMutableMap()
                val missingNChallenges = nChallenges.filterNot { it in solvedN }
                if (missingNChallenges.isNotEmpty()) {
                    val nStartMs = Clock.System.now().toEpochMilliseconds()
                    val ejsN =
                        ejs.solve(
                            playerUrl = playerUrl,
                            fullPlayerJs = playerCode,
                            requestOrder = listOf("n" to missingNChallenges),
                        )
                    solvedN += ejsN.nByChallenge
                    YtLogger.d(
                        TAG,
                        "n EJS done tasks=${nTasks.size} unique=${nChallenges.size} missing=${missingNChallenges.size} solved=${ejsN.nByChallenge.size} reused=${solvedNFromSignaturePass.size} elapsed=${Clock.System.now().toEpochMilliseconds() - nStartMs}ms playerUrl=$playerUrl",
                    )
                } else {
                    YtLogger.d(
                        TAG,
                        "n EJS reused tasks=${nTasks.size} unique=${nChallenges.size} solved=${solvedNFromSignaturePass.size} playerUrl=$playerUrl",
                    )
                }

                for (task in nTasks) {
                    val solved = solvedN[task.nValue]
                    if (solved != null) {
                        val fmt = working[task.index]
                        val newUrl = task.url.replace("n=${task.nValue}", "n=$solved")
                        working[task.index] = fmt.copy(url = newUrl)
                    }
                }

                val failedN = nTasks.filter { solvedN[it.nValue] == null }
                if (failedN.isNotEmpty()) {
                    val fallbackStartMs = Clock.System.now().toEpochMilliseconds()
                    val solver = getOrCreateSolver(playerUrl, playerCode)
                    for (task in failedN) {
                        val fmt = working[task.index]
                        working[task.index] = processFormatWithSolver(solver, fmt)
                    }
                    YtLogger.d(
                        TAG,
                        "n fallback done failed=${failedN.size} elapsed=${Clock.System.now().toEpochMilliseconds() - fallbackStartMs}ms playerUrl=$playerUrl",
                    )
                }
            }

            // Logging (same as before)
            val processedFormats = working.toList()
            for ((i, format) in formats.withIndex()) {
                val processed = processedFormats[i]
                if (processed.width == null) {
                    val hadCipher =
                        !format.signatureCipher.isNullOrBlank() || !format.cipher.isNullOrBlank()
                    if (hadCipher && processed.url.isNullOrBlank()) {
                        YtLogger.w(
                            TAG,
                            "audio format cipher deobfuscation produced no url itag=${format.itag} playerUrl=$playerUrl",
                        )
                    }
                    if (!hadCipher && format.url.isNullOrBlank()) {
                        YtLogger.w(
                            TAG,
                            "audio format has no url and no cipher fields (DRM/SABR-only?) itag=${format.itag} mime=${format.mimeType}",
                        )
                    }
                }
            }

            YtLogger.d(
                TAG,
                "processFormats done formats=${formats.size} usableAudio=${processedFormats.count { !it.url.isNullOrBlank() }} elapsed=${Clock.System.now().toEpochMilliseconds() - totalStartMs}ms playerUrl=$playerUrl",
            )
            processedFormats
        }

    private suspend fun processFormatWithSolver(
        solver: CachedSolver,
        format: com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format,
    ): com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format {
        val signatureCipher = format.signatureCipher
        if (!signatureCipher.isNullOrBlank()) {
            val params = parseCipherParams(signatureCipher)
            val url = params["url"] ?: return format
            val signature = params["s"] ?: return format
            val solvedSig = solver.sigSolver(signature)
            if (solvedSig != null) {
                val sigParam = params["sp"] ?: "signature"
                val joiner = if ('?' in url) "&" else "?"
                return format.copy(url = "$url$joiner$sigParam=$solvedSig", signatureCipher = null)
            }
        }

        val cipher = format.cipher
        if (!cipher.isNullOrBlank()) {
            val params = parseCipherParams(cipher)
            val url = params["url"] ?: return format
            val signature = params["s"] ?: return format
            val solvedSig = solver.sigSolver(signature)
            if (solvedSig != null) {
                val sigParam = params["sp"] ?: "signature"
                val joiner = if ('?' in url) "&" else "?"
                return format.copy(url = "$url$joiner$sigParam=$solvedSig", cipher = null)
            }
        }

        val url = format.url
        if (!url.isNullOrBlank() && (url.contains("&n=") || url.contains("?n="))) {
            val processedUrl = processNParameterWithSolver(solver, url)
            if (processedUrl != null) {
                return format.copy(url = processedUrl)
            }
        }

        return format
    }

    private suspend fun processNParameterWithSolver(
        solver: CachedSolver,
        url: String,
    ): String? {
        val nMatch = Regex("[&?]n=([^&]+)").find(url) ?: return null
        val nValue = nMatch.groupValues[1]
        val solvedN = solver.nSolver(nValue) ?: return null
        return url.replace("n=$nValue", "n=$solvedN")
    }

    /**
     * Deobfuscate a signature cipher string.
     *
     * @param playerUrl The URL of the YouTube player JS
     * @param cipher The cipher string from the format
     * @return The deobfuscated URL or null if failed
     */
    suspend fun deobfuscateSignatureCipher(
        playerUrl: String,
        cipher: String,
    ): String? =
        withContext(Dispatchers.Default) {
            try {
                val params = parseCipherParams(cipher)
                val url = params["url"] ?: return@withContext null
                val signature = params["s"] ?: return@withContext null
                val solver = getOrCreateSolver(playerUrl)
                val solvedSig =
                    solver.sigSolver(signature).takeUnless { it.isNullOrBlank() }
                        ?: run {
                            val pc = solver.playerCode
                            val r =
                                ejs.solve(
                                    playerUrl,
                                    pc,
                                    listOf("sig" to listOf(signature)),
                                )
                            r.sigByChallenge[signature]
                        }
                if (solvedSig != null) {
                    val sigParam = params["sp"] ?: "signature"
                    val joiner = if ('?' in url) "&" else "?"
                    "$url$joiner$sigParam=$solvedSig"
                } else {
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }

    /**
     * Process the n-parameter in a URL to prevent throttling.
     *
     * @param playerUrl The URL of the YouTube player JS
     * @param url The URL with n parameter
     * @return The URL with processed n parameter or null if failed
     */
    suspend fun processNParameter(
        playerUrl: String,
        url: String,
    ): String? =
        withContext(Dispatchers.Default) {
            try {
                val nMatch = Regex("[&?]n=([^&]+)").find(url)
                val nValue = nMatch?.groupValues?.get(1) ?: return@withContext null
                val solver = getOrCreateSolver(playerUrl)
                val solvedN =
                    solver.nSolver(nValue).takeUnless { it.isNullOrBlank() }
                        ?: run {
                            val r =
                                ejs.solve(
                                    playerUrl,
                                    solver.playerCode,
                                    listOf("n" to listOf(nValue)),
                                )
                            r.nByChallenge[nValue]
                        }
                if (solvedN != null) {
                    url.replace("n=$nValue", "n=$solvedN")
                } else {
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }

    private suspend fun getOrCreateSolver(playerUrl: String): CachedSolver {
        cacheMutex.withLock {
            cache[playerUrl]?.let { return it }
        }
        val playerCode = downloadPlayerScript(playerUrl)
        return getOrCreateSolver(playerUrl, playerCode)
    }

    private suspend fun getOrCreateSolver(
        playerUrl: String,
        playerCode: String,
    ): CachedSolver {
        cacheMutex.withLock {
            cache[playerUrl]?.let { return it }
        }
        val solver = createSolver(playerUrl, playerCode)
        cacheMutex.withLock {
            cache[playerUrl] = solver
            playerCodeCache.remove(playerUrl)
        }
        return solver
    }

    private suspend fun getOrDownloadPlayerCode(
        playerUrl: String,
        cached: CachedSolver?,
    ): PlayerCodeResult {
        cached?.playerCode?.let { return PlayerCodeResult(it, "solver-cache") }

        var cachedCode: String? = null
        var download: CompletableDeferred<String>? = null
        var ownsDownload = false
        cacheMutex.withLock {
            cachedCode = playerCodeCache[playerUrl]
            if (cachedCode == null) {
                download = playerCodeDownloads[playerUrl]
                if (download == null) {
                    download = CompletableDeferred()
                    playerCodeDownloads[playerUrl] = download
                    ownsDownload = true
                }
            }
        }

        cachedCode?.let { return PlayerCodeResult(it, "preloaded") }

        val activeDownload = download ?: return PlayerCodeResult(downloadPlayerScript(playerUrl), "downloaded")
        if (!ownsDownload) {
            return PlayerCodeResult(activeDownload.await(), "in-flight")
        }

        try {
            val playerCode = downloadPlayerScript(playerUrl)
            cacheMutex.withLock {
                playerCodeCache[playerUrl] = playerCode
                if (playerCodeDownloads[playerUrl] === activeDownload) {
                    playerCodeDownloads.remove(playerUrl)
                }
            }
            activeDownload.complete(playerCode)
            return PlayerCodeResult(playerCode, "downloaded")
        } catch (e: CancellationException) {
            cacheMutex.withLock {
                if (playerCodeDownloads[playerUrl] === activeDownload) {
                    playerCodeDownloads.remove(playerUrl)
                }
            }
            activeDownload.completeExceptionally(e)
            throw e
        } catch (e: Exception) {
            cacheMutex.withLock {
                if (playerCodeDownloads[playerUrl] === activeDownload) {
                    playerCodeDownloads.remove(playerUrl)
                }
            }
            activeDownload.completeExceptionally(e)
            throw e
        }
    }

    /**
     * Download the YouTube player JavaScript file.
     */
    private suspend fun downloadPlayerScript(playerUrl: String): String = httpClient.get(playerUrl).bodyAsText()

    /**
     * Create a solver from the player JavaScript code using the parser (QuickJS _solveN / _solveSig).
     */
    private suspend fun createSolver(
        playerUrl: String,
        playerCode: String,
    ): CachedSolver {
        val parseResult = PlayerScriptParser.parse(playerCode)
        val solverScript = PlayerScriptParser.generateSolverScript(parseResult)

        engine.initialize()
        engine.setupYoutubeGlobals()
        if (solverScript.isNotBlank()) {
            engine.execute(solverScript)
        }

        val nSolver: suspend (String) -> String? = { input ->
            if (parseResult.nFunctionCode != null) {
                try {
                    val result = engine.callFunction("_solveN", input)
                    result?.toString()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
        }

        val sigSolver: suspend (String) -> String? = { input ->
            if (parseResult.sigFunctionCode != null) {
                try {
                    val result = engine.callFunction("_solveSig", input)
                    result?.toString()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
        }

        return CachedSolver(playerUrl, playerCode, nSolver, sigSolver)
    }

    /**
     * Parse cipher parameters from a cipher string.
     */
    private fun parseCipherParams(cipher: String): Map<String, String> {
        val params = mutableMapOf<String, String>()
        val pairs = cipher.split("&")

        for (pair in pairs) {
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) {
                params[parts[0]] = java.net.URLDecoder.decode(parts[1], "UTF-8")
            }
        }

        return params
    }

    private fun String.extractNParameter(): String? = Regex("[&?]n=([^&]+)").find(this)?.groupValues?.get(1)

    /**
     * Clean up resources.
     */
    suspend fun dispose() {
        engine.dispose()
        cacheMutex.withLock {
            cache.clear()
            playerCodeCache.clear()
            playerCodeDownloads.clear()
        }
    }
}
