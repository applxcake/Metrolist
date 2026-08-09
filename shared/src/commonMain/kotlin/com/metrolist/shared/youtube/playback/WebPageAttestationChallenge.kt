package com.metrolist.shared.youtube.playback

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

internal fun extractWebPageAttestationChallenge(webPage: String): String? {
    val rawChallengeData = extractYtAtN(webPage) ?: extractYtAtR(webPage) ?: return null
    val challenge =
        runCatching { Json.parseToJsonElement(rawChallengeData).jsonObject["bgChallenge"] }
            .getOrNull()
            ?: return null
    return Json.encodeToString(
        JsonObject.serializer(),
        JsonObject(mapOf("bgChallenge" to challenge)),
    )
}

private fun extractYtAtN(webPage: String): String? {
    for (call in Regex("window\\s*\\.\\s*ytAtN").findAll(webPage)) {
        extractYtAtNCall(webPage, call.range.last + 1)?.let { return it }
    }
    return null
}

private fun extractYtAtNCall(
    webPage: String,
    callEnd: Int,
): String? {
    val openParenthesis = webPage.indexOf('(', callEnd)
    if (openParenthesis < 0) return null
    var position = openParenthesis + 1
    var leadingQuote: Char? = null
    var leadingEscaped = false
    while (position < webPage.length) {
        val char = webPage[position]
        if (leadingQuote != null) {
            if (leadingEscaped) {
                leadingEscaped = false
            } else if (char == '\\') {
                leadingEscaped = true
            } else if (char == leadingQuote) {
                leadingQuote = null
            }
        } else {
            when (char) {
                '\'', '"' -> leadingQuote = char
                '{' -> break
                ')' -> return null
            }
        }
        position++
    }
    if (position >= webPage.length || webPage[position] != '{') return null
    val start = position
    var depth = 0
    var quote: Char? = null
    var escaped = false
    while (position < webPage.length) {
        val char = webPage[position++]
        if (quote != null) {
            if (escaped) {
                escaped = false
            } else if (char == '\\') {
                escaped = true
            } else if (char == quote) {
                quote = null
            }
            continue
        }
        when (char) {
            '\'', '"' -> {
                quote = char
            }

            '{' -> {
                depth++
            }

            '}' -> {
                depth--
                if (depth == 0) {
                    return extractYtAtNRawChallenge(webPage.substring(start, position))
                }
            }
        }
    }
    return null
}

private fun extractYtAtNRawChallenge(wrapper: String): String? {
    val key = Regex("(?:[\\\"']R[\\\"']|\\bR)\\s*:").find(wrapper) ?: return null
    var position = key.range.last + 1
    while (position < wrapper.length && wrapper[position].isWhitespace()) position++
    return decodeJavaScriptString(wrapper, position)
}

private fun extractYtAtR(webPage: String): String? {
    val assignment = Regex("window\\s*\\.\\s*ytAtR").find(webPage) ?: return null
    val equals = webPage.indexOf('=', assignment.range.last + 1)
    if (equals < 0) return null
    var position = equals + 1
    while (position < webPage.length && webPage[position].isWhitespace()) position++
    return decodeJavaScriptString(webPage, position)
}

private fun decodeJavaScriptString(
    source: String,
    start: Int,
): String? {
    var position = start
    if (position >= source.length || source[position] !in charArrayOf('\'', '"')) return null
    val quote = source[position++]
    val decoded = StringBuilder()
    while (position < source.length) {
        val char = source[position++]
        if (char == quote) break
        if (char != '\\') {
            decoded.append(char)
            continue
        }
        if (position >= source.length) return null
        when (val escaped = source[position++]) {
            '\'', '"', '\\', '/' -> {
                decoded.append(escaped)
            }

            'b' -> {
                decoded.append('\b')
            }

            'f' -> {
                decoded.append('\u000c')
            }

            'n' -> {
                decoded.append('\n')
            }

            'r' -> {
                decoded.append('\r')
            }

            't' -> {
                decoded.append('\t')
            }

            'u', 'x' -> {
                val digits = if (escaped == 'u') 4 else 2
                if (position + digits > source.length) return null
                val codePoint = source.substring(position, position + digits).toIntOrNull(16) ?: return null
                decoded.append(codePoint.toChar())
                position += digits
            }

            '\n' -> {
                continue
            }

            else -> {
                decoded.append(escaped)
            }
        }
    }
    return decoded.toString()
}
