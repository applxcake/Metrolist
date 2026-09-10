package com.metrolist.shared.api.lyrics.romanizer

import com.atilika.kuromoji.ipadic.Tokenizer

private val japaneseTokenizer by lazy { Tokenizer() }

internal actual fun romanizeJapanese(text: String): String {
    if (text.isBlank()) return text

    val tokens = japaneseTokenizer.tokenize(text)
    val romanizedTokens =
        tokens.mapNotNull { token ->
            val reading =
                token.pronunciation?.takeIf { it.isNotBlank() && it != "*" }
                    ?: token.reading?.takeIf { it.isNotBlank() && it != "*" }

            val rom =
                if (!reading.isNullOrBlank()) {
                    LyricsRomanizer.romanizeKana(reading)
                } else {
                    LyricsRomanizer.romanizeKana(token.surface)
                }

            rom.takeIf { it.isNotBlank() }
        }

    return romanizedTokens
        .joinToString(" ")
        .replace(Regex(" {2,}"), " ")
        .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
        .replace(Regex("([，。！？,.!?;:])(?=[a-zA-Z0-9])"), "$1 ")
        .trim()
}
