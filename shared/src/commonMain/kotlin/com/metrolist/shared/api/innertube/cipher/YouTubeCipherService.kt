package com.metrolist.shared.api.innertube.cipher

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
 * Based on yt-dlp's JavaScript challenge solver architecture.
 */
class YouTubeCipherService(
    private val httpClient: HttpClient
) {
    private val engine = QuickJsEngine()
    private val cache = mutableMapOf<String, CachedSolver>()
    private val cacheMutex = Mutex()
    
    data class CachedSolver(
        val playerUrl: String,
        val nSolver: (String) -> String?,
        val sigSolver: (String) -> String?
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
        formats: List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>
    ): List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format> = withContext(Dispatchers.Default) {
        val processedFormats = mutableListOf<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>()
        
        for (format in formats) {
            val processed = processFormat(playerUrl, format)
            processedFormats.add(processed)
        }
        
        processedFormats
    }
    
    /**
     * Process a single format and deobfuscate its URL if needed.
     */
    private suspend fun processFormat(
        playerUrl: String,
        format: com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
    ): com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format {
        // Check if this format needs signature cipher deobfuscation
        val signatureCipher = format.signatureCipher
        if (!signatureCipher.isNullOrBlank()) {
            val deobfuscatedUrl = deobfuscateSignatureCipher(playerUrl, signatureCipher)
            if (deobfuscatedUrl != null) {
                return format.copy(url = deobfuscatedUrl, signatureCipher = null)
            }
        }
        
        // Check if this format has a cipher field
        val cipher = format.cipher
        if (!cipher.isNullOrBlank()) {
            val deobfuscatedUrl = deobfuscateSignatureCipher(playerUrl, cipher)
            if (deobfuscatedUrl != null) {
                return format.copy(url = deobfuscatedUrl, cipher = null)
            }
        }
        
        // Check if URL needs n-parameter processing
        val url = format.url
        if (!url.isNullOrBlank() && url.contains("&n=")) {
            val processedUrl = processNParameter(playerUrl, url)
            if (processedUrl != null) {
                return format.copy(url = processedUrl)
            }
        }
        
        return format
    }
    
    /**
     * Deobfuscate a signature cipher string.
     * 
     * @param playerUrl The URL of the YouTube player JS
     * @param cipher The cipher string from the format
     * @return The deobfuscated URL or null if failed
     */
    suspend fun deobfuscateSignatureCipher(playerUrl: String, cipher: String): String? = withContext(Dispatchers.Default) {
        try {
            // Parse the cipher string (format: url=...&s=...&sp=...)
            val params = parseCipherParams(cipher)
            val url = params["url"] ?: return@withContext null
            val signature = params["s"] ?: return@withContext null
            
            // Get or create the solver
            val solver = getOrCreateSolver(playerUrl)
            
            // Solve the signature
            val solvedSig = solver.sigSolver(signature)
            
            if (solvedSig != null) {
                // Replace the signature in the URL
                val sigParam = params["sp"] ?: "signature"
                "${url}&${sigParam}=${solvedSig}"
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
    suspend fun processNParameter(playerUrl: String, url: String): String? = withContext(Dispatchers.Default) {
        try {
            // Extract the n parameter value
            val nMatch = Regex("[&?]n=([^&]+)").find(url)
            val nValue = nMatch?.groupValues?.get(1) ?: return@withContext null
            
            // Get or create the solver
            val solver = getOrCreateSolver(playerUrl)
            
            // Solve the n parameter
            val solvedN = solver.nSolver(nValue)
            
            if (solvedN != null) {
                // Replace the n parameter in the URL
                url.replace("n=${nValue}", "n=${solvedN}")
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Get or create a cached solver for the given player URL.
     */
    private suspend fun getOrCreateSolver(playerUrl: String): CachedSolver {
        cacheMutex.withLock {
            cache[playerUrl]?.let { return it }
        }
        
        // Download and parse the player JS
        val playerCode = downloadPlayerScript(playerUrl)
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
        return httpClient.get(playerUrl).bodyAsText()
    }
    
    /**
     * Create a solver from the player JavaScript code using the parser.
     */
    private suspend fun createSolver(playerUrl: String, playerCode: String): CachedSolver {
        // Parse the player code to extract functions
        val parseResult = PlayerScriptParser.parse(playerCode)
        
        // Generate solver script
        val solverScript = PlayerScriptParser.generateSolverScript(parseResult)
        
        // Load everything into QuickJS
        engine.setupYoutubeGlobals()
        if (solverScript.isNotBlank()) {
            engine.evaluate(solverScript)
        }
        
        // Create solver functions
        val nSolver: (String) -> String? = { input ->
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
        
        val sigSolver: (String) -> String? = { input ->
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
        
        return CachedSolver(playerUrl, nSolver, sigSolver)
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
            val processedFormats = mutableListOf<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>()

            for (format in formats) {
                val processed = processFormat(playerUrl, format)
                processedFormats.add(processed)
            }

            processedFormats
        }

    /**
     * Process a single format and deobfuscate its URL if needed.
     */
    private suspend fun processFormat(
        playerUrl: String,
        format: com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format,
    ): com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format {
        // Check if this format needs signature cipher deobfuscation
        val signatureCipher = format.signatureCipher
        if (!signatureCipher.isNullOrBlank()) {
            val deobfuscatedUrl = deobfuscateSignatureCipher(playerUrl, signatureCipher)
            if (deobfuscatedUrl != null) {
                return format.copy(url = deobfuscatedUrl, signatureCipher = null)
            }
        }

        // Check if this format has a cipher field
        val cipher = format.cipher
        if (!cipher.isNullOrBlank()) {
            val deobfuscatedUrl = deobfuscateSignatureCipher(playerUrl, cipher)
            if (deobfuscatedUrl != null) {
                return format.copy(url = deobfuscatedUrl, cipher = null)
            }
        }

        // Check if URL needs n-parameter processing
        val url = format.url
        if (!url.isNullOrBlank() && url.contains("&n=")) {
            val processedUrl = processNParameter(playerUrl, url)
            if (processedUrl != null) {
                return format.copy(url = processedUrl)
            }
        }

        return format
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
                // Parse the cipher string (format: url=...&s=...&sp=...)
                val params = parseCipherParams(cipher)
                val url = params["url"] ?: return@withContext null
                val signature = params["s"] ?: return@withContext null

                // Get or create the solver
                val solver = getOrCreateSolver(playerUrl)

                // Solve the signature
                val solvedSig = solver.sigSolver(signature)

                if (solvedSig != null) {
                    // Replace the signature in the URL
                    val sigParam = params["sp"] ?: "signature"
                    "$url&$sigParam=$solvedSig"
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
                // Extract the n parameter value
                val nMatch = Regex("[&?]n=([^&]+)").find(url)
                val nValue = nMatch?.groupValues?.get(1) ?: return@withContext null

                // Get or create the solver
                val solver = getOrCreateSolver(playerUrl)

                // Solve the n parameter
                val solvedN = solver.nSolver(nValue)

                if (solvedN != null) {
                    // Replace the n parameter in the URL
                    url.replace("n=$nValue", "n=$solvedN")
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
        }

    /**
     * Get or create a cached solver for the given player URL.
     */
    private suspend fun getOrCreateSolver(playerUrl: String): CachedSolver {
        cacheMutex.withLock {
            cache[playerUrl]?.let { return it }
        }

        // Download and parse the player JS
        val playerCode = downloadPlayerScript(playerUrl)
        val solver = createSolver(playerUrl, playerCode)

        cacheMutex.withLock {
            cache[playerUrl] = solver
        }

        return solver
    }

    /**
     * Download the YouTube player JavaScript file.
     */
    private suspend fun downloadPlayerScript(playerUrl: String): String = httpClient.get(playerUrl).bodyAsText()

    /**
     * Create a solver from the player JavaScript code.
     *
     * This is a simplified implementation. A full implementation would:
     * 1. Parse the player JS using AST manipulation
     * 2. Extract the n-parameter and signature functions
     * 3. Create executable functions from them
     */
    private suspend fun createSolver(
        playerUrl: String,
        playerCode: String,
    ): CachedSolver {
        // Load the player code into QuickJS
        engine.loadPlayerScript(playerCode)

        // For a real implementation, we would parse the player code and extract
        // the specific functions. For now, we create placeholder solvers that
        // attempt to find and execute the functions.

        val nSolver: (String) -> String? = { input ->
            try {
                // Try to find and call the n-parameter function
                val result = engine.callFunction("_solveN", input)
                result?.toString()
            } catch (e: Exception) {
                // Fallback: try to extract function names from player code
                val nFunctionName = extractNFunctionName(playerCode)
                if (nFunctionName != null) {
                    try {
                        val result = engine.callFunction(nFunctionName, input)
                        result?.toString()
                    } catch (e2: Exception) {
                        null
                    }
                } else {
                    null
                }
            }
        }

        val sigSolver: (String) -> String? = { input ->
            try {
                // Try to find and call the signature function
                val result = engine.callFunction("_solveSig", input)
                result?.toString()
            } catch (e: Exception) {
                // Fallback: try to extract function names from player code
                val sigFunctionName = extractSigFunctionName(playerCode)
                if (sigFunctionName != null) {
                    try {
                        val result = engine.callFunction(sigFunctionName, input)
                        result?.toString()
                    } catch (e2: Exception) {
                        null
                    }
                } else {
                    null
                }
            }
        }

        return CachedSolver(playerUrl, nSolver, sigSolver)
    }

    /**
     * Extract the n-parameter function name from player code.
     * This is a heuristic approach - a real implementation would use AST parsing.
     */
    private fun extractNFunctionName(playerCode: String): String? {
        // Look for patterns like: var nFunctionName = function(...) { ... }
        val patterns =
            listOf(
                Regex("""var\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*function\([^)]*\)\s*\{[^}]*n\s*[=:]"""),
                Regex("""function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*\([^)]*\)\s*\{[^}]*n\s*[=:]"""),
            )

        for (pattern in patterns) {
            pattern
                .find(playerCode)
                ?.groupValues
                ?.get(1)
                ?.let { return it }
        }

        return null
    }

    /**
     * Extract the signature function name from player code.
     * This is a heuristic approach - a real implementation would use AST parsing.
     */
    private fun extractSigFunctionName(playerCode: String): String? {
        // Look for patterns related to signature transformation
        val patterns =
            listOf(
                Regex("""var\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*function\([^)]*\)\s*\{[^}]*signature"""),
                Regex("""function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*\([^)]*\)\s*\{[^}]*signature"""),
            )

        for (pattern in patterns) {
            pattern
                .find(playerCode)
                ?.groupValues
                ?.get(1)
                ?.let { return it }
        }

        return null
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
    }
}
