package com.metrolist.shared.api.innertube.cipher

/**
 * Parser for extracting cipher functions from YouTube player JavaScript.
 *
 * This parser implements the extraction logic similar to yt-dlp's approach:
 * - Extracts n-parameter transformation functions
 * - Extracts signature decipher functions
 * - Handles minified/obfuscated player code
 *
 * Note: A full implementation would use AST parsing (like meriyah in yt-dlp).
 * This is a simplified implementation using regex patterns and heuristics.
 */
object PlayerScriptParser {
    /**
     * Result of parsing a player script.
     */
    data class ParseResult(
        val nFunctionCode: String?,
        val sigFunctionCode: String?,
        val helperFunctions: Map<String, String>,
    )

    /**
     * Extract the n-parameter function from the player code.
     *
     * The n-parameter function transforms the 'n' value in URLs to prevent throttling.
     * Pattern: yt-dlp looks for functions that manipulate strings in specific ways.
     */
    fun extractNFunction(playerCode: String): String? {
        // Try to find the n-parameter function using various patterns

        // Pattern 1: Look for the specific string manipulation pattern
        // This is often where the n-function is identified
        val nFunctionPattern =
            Regex(
                """(?:var\s+)?([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*function\s*\(\s*a\s*\)\s*\{[^}]*a\s*=\s*a\.split\s*\(\s*""\s*\)[^}]*return\s+a\.join\s*\(\s*""\s*\)""",
                RegexOption.DOT_MATCHES_ALL,
            )

        val match = nFunctionPattern.find(playerCode)
        if (match != null) {
            val functionName = match.groupValues[1]
            return extractFunctionByName(playerCode, functionName)
        }

        // Pattern 2: Look for functions that reference the n parameter
        val altPattern =
            Regex(
                """function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*\([^)]*\)\s*\{[^{}]*n[^{}]*\}""",
                RegexOption.DOT_MATCHES_ALL,
            )

        altPattern.findAll(playerCode).forEach { m ->
            val funcName = m.groupValues[1]
            val func = extractFunctionByName(playerCode, funcName)
            if (func != null && func.contains("split") && func.contains("join")) {
                return func
            }
        }

        return null
    }

    /**
     * Extract the signature function from the player code.
     *
     * The signature function deciphers the 's' parameter to produce valid URLs.
     * Pattern: yt-dlp looks for functions that manipulate the signature string.
     */
    fun extractSigFunction(playerCode: String): String? {
        // Pattern 1: Look for signature manipulation with common operations
        val sigPattern =
            Regex(
                """(?:var\s+)?([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*function\s*\(\s*a\s*\)\s*\{[^}]*a\s*=\s*a\.split\s*\(\s*""\s*\)[^}]*return\s+a\.join\s*\(\s*""\s*\)""",
                RegexOption.DOT_MATCHES_ALL,
            )

        val match = sigPattern.find(playerCode)
        if (match != null) {
            val functionName = match.groupValues[1]
            return extractFunctionByName(playerCode, functionName)
        }

        // Pattern 2: Look for functions that might handle signature transformations
        val altPattern =
            Regex(
                """function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*\(\s*a\s*\)\s*\{[^{}]*a\s*[=.][^{}]*reverse[^{}]*\}""",
                RegexOption.DOT_MATCHES_ALL,
            )

        altPattern.findAll(playerCode).forEach { m ->
            val funcName = m.groupValues[1]
            val func = extractFunctionByName(playerCode, funcName)
            if (func != null && (func.contains("reverse") || func.contains("slice") || func.contains("splice"))) {
                return func
            }
        }

        return null
    }

    /**
     * Extract helper functions that are called by the main functions.
     *
     * YouTube player code often has helper functions that perform common operations
     * like string reversal, array slicing, etc.
     */
    fun extractHelperFunctions(playerCode: String): Map<String, String> {
        val helpers = mutableMapOf<String, String>()

        // Common helper function patterns
        val helperPatterns =
            listOf(
                // Reverse function
                Regex("""var\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*\{\s*[^}]*reverse[^}]*\}""", RegexOption.DOT_MATCHES_ALL),
                // Slice function
                Regex("""var\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*\{\s*[^}]*slice[^}]*\}""", RegexOption.DOT_MATCHES_ALL),
                // Splice function
                Regex("""var\s+([a-zA-Z_$][a-zA-Z0-9_$]*)\s*=\s*\{\s*[^}]*splice[^}]*\}""", RegexOption.DOT_MATCHES_ALL),
            )

        for (pattern in helperPatterns) {
            pattern.findAll(playerCode).forEach { match ->
                val startIdx = match.range.first
                val endIdx = findFunctionEnd(playerCode, startIdx)
                if (endIdx > startIdx) {
                    val fullFunc = playerCode.substring(startIdx, endIdx)
                    val funcName = match.groupValues[1]
                    helpers[funcName] = fullFunc
                }
            }
        }

        return helpers
    }

    /**
     * Parse the complete player script and extract all necessary functions.
     */
    fun parse(playerCode: String): ParseResult =
        ParseResult(
            nFunctionCode = extractNFunction(playerCode),
            sigFunctionCode = extractSigFunction(playerCode),
            helperFunctions = extractHelperFunctions(playerCode),
        )

    /**
     * Extract a function by its name from the player code.
     */
    private fun extractFunctionByName(
        playerCode: String,
        functionName: String,
    ): String? {
        // Pattern for function declarations
        val patterns =
            listOf(
                // var name = function(...) { ... }
                Regex("""var\s+${Regex.escape(functionName)}\s*=\s*function\s*\([^)]*\)\s*\{""", RegexOption.DOT_MATCHES_ALL),
                // function name(...) { ... }
                Regex("""function\s+${Regex.escape(functionName)}\s*\([^)]*\)\s*\{""", RegexOption.DOT_MATCHES_ALL),
                // name = function(...) { ... }
                Regex("""${Regex.escape(functionName)}\s*=\s*function\s*\([^)]*\)\s*\{""", RegexOption.DOT_MATCHES_ALL),
            )

        for (pattern in patterns) {
            val match = pattern.find(playerCode)
            if (match != null) {
                val startIdx = match.range.first
                val endIdx = findFunctionEnd(playerCode, startIdx)
                if (endIdx > startIdx) {
                    return playerCode.substring(startIdx, endIdx)
                }
            }
        }

        return null
    }

    /**
     * Find the end of a function starting at the given position.
     * Handles nested braces correctly.
     */
    private fun findFunctionEnd(
        code: String,
        startIdx: Int,
    ): Int {
        var braceCount = 0
        var inString = false
        var stringChar: Char? = null

        for (i in startIdx until code.length) {
            val char = code[i]

            when {
                // Handle string literals
                !inString && (char == '"' || char == '\'' || char == '`') -> {
                    inString = true
                    stringChar = char
                }

                inString && char == stringChar && code.getOrNull(i - 1) != '\\' -> {
                    inString = false
                    stringChar = null
                }

                // Handle braces when not in string
                !inString && char == '{' -> {
                    braceCount++
                }

                !inString && char == '}' -> {
                    braceCount--
                    if (braceCount == 0) {
                        return i + 1
                    }
                }
            }
        }

        return code.length
    }

    /**
     * Generate JavaScript code that wraps the extracted functions
     * into a callable format for QuickJS.
     */
    fun generateSolverScript(parseResult: ParseResult): String {
        val sb = StringBuilder()

        // Add helper functions
        parseResult.helperFunctions.forEach { (_, code) ->
            sb.appendLine(code)
        }

        // Add n-parameter function
        parseResult.nFunctionCode?.let { code ->
            sb.appendLine(code)
            // Create a wrapper function
            sb.appendLine(
                """
                function _solveN(input) {
                    try {
                        return nFunction(input);
                    } catch(e) {
                        return input;
                    }
                }
                """.trimIndent(),
            )
        }

        // Add signature function
        parseResult.sigFunctionCode?.let { code ->
            sb.appendLine(code)
            // Create a wrapper function
            sb.appendLine(
                """
                function _solveSig(input) {
                    try {
                        return sigFunction(input);
                    } catch(e) {
                        return input;
                    }
                }
                """.trimIndent(),
            )
        }

        return sb.toString()
    }
}
