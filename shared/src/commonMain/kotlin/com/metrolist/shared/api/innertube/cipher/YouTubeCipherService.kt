package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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
    private val cacheMutex = Mutex()
    private val playerScriptCache = mutableMapOf<String, String>()
    private val playerScriptCacheMutex = Mutex()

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
            initialize()
            if (formats.isEmpty()) return@withContext formats

            val cached = cacheMutex.withLock { cache[playerUrl] }
            val playerCode =
                cached?.playerCode ?: httpClient.get(playerUrl).bodyAsText()

            val working = formats.toMutableList()

            // --- Signature ciphers (batch EJS, then parser fallback) ---
            data class SigTask(
                val index: Int,
                val params: Map<String, String>,
                val useSignatureCipherField: Boolean,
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

            if (sigTasks.isNotEmpty()) {
                val sigChallenges = sigTasks.map { it.params["s"]!! }.distinct()
                val requestOrder = listOf("sig" to sigChallenges)
                val ejsSig =
                    ejs.solve(
                        playerUrl = playerUrl,
                        fullPlayerJs = playerCode,
                        requestOrder = requestOrder,
                    )

                for (task in sigTasks) {
                    val s = task.params["s"]!!
                    val solved = ejsSig.sigByChallenge[s]
                    if (solved != null) {
                        val url = task.params["url"]!!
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

                val failedSig = sigTasks.filter { ejsSig.sigByChallenge[it.params["s"]!!] == null }
                if (failedSig.isNotEmpty()) {
                    val solver = getOrCreateSolver(playerUrl, playerCode)
                    for (task in failedSig) {
                        val fmt = working[task.index]
                        working[task.index] = processFormatWithSolver(solver, fmt)
                    }
                }
            }

            // --- n-parameter (batch EJS, then parser fallback) ---
            data class NTask(val index: Int, val url: String, val nValue: String)

            val nTasks = mutableListOf<NTask>()
            for ((i, format) in working.withIndex()) {
                val url = format.url ?: continue
                val nMatch = Regex("[&?]n=([^&]+)").find(url) ?: continue
                nTasks.add(NTask(i, url, nMatch.groupValues[1]))
            }

            if (nTasks.isNotEmpty()) {
                val nChallenges = nTasks.map { it.nValue }.distinct()
                val ejsN =
                    ejs.solve(
                        playerUrl = playerUrl,
                        fullPlayerJs = playerCode,
                        requestOrder = listOf("n" to nChallenges),
                    )

                for (task in nTasks) {
                    val solved = ejsN.nByChallenge[task.nValue]
                    if (solved != null) {
                        val fmt = working[task.index]
                        val newUrl = task.url.replace("n=${task.nValue}", "n=$solved")
                        working[task.index] = fmt.copy(url = newUrl)
                    }
                }

                val failedN = nTasks.filter { ejsN.nByChallenge[it.nValue] == null }
                if (failedN.isNotEmpty()) {
                    val solver = getOrCreateSolver(playerUrl, playerCode)
                    for (task in failedN) {
                        val fmt = working[task.index]
                        working[task.index] = processFormatWithSolver(solver, fmt)
                    }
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
        }
        return solver
    }

    /**
     * Download the YouTube player JavaScript file.
     */
    private suspend fun downloadPlayerScript(playerUrl: String): String {
        playerScriptCacheMutex.withLock {
            playerScriptCache[playerUrl]?.let { return it }
        }
        val script = httpClient.get(playerUrl).bodyAsText()
        playerScriptCacheMutex.withLock {
            playerScriptCache[playerUrl] = script
        }
        return script
    }

    /**
     * Create a solver from the player JavaScript code using the parser (QuickJS _solveN / _solveSig).
     */
    private suspend fun createSolver(
        playerUrl: String,
        playerCode: String,
    ): CachedSolver {
        val parseResult = PlayerScriptParser.parse(playerCode)
        val solverScript = PlayerScriptParser.generateSolverScript(parseResult)

        ejs.ensureLoaded()
        engine.setupYoutubeGlobals()
        if (solverScript.isNotBlank()) {
            engine.evaluate(solverScript)
        }

        val nSolver: suspend (String) -> String? = { input ->
            if (parseResult.nFunctionCode != null) {
                try {
                    val result = engine.callFunction("_solveN", input)
                    result?.toString()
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

    /**
     * Clean up resources.
     */
    suspend fun dispose() {
        engine.dispose()
        cacheMutex.withLock {
            cache.clear()
        }
        playerScriptCacheMutex.withLock {
            playerScriptCache.clear()
        }
    }
}
