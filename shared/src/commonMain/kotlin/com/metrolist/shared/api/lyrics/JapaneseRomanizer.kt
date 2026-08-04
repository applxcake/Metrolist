package com.metrolist.shared.api.lyrics

import com.atilika.kuromoji.ipadic.Tokenizer

private val japaneseTokenizer by lazy { Tokenizer() }

internal fun romanizeJapanese(text: String): String {
    if (text.isBlank()) return text

    val tokens = japaneseTokenizer.tokenize(text)
    val builder = StringBuilder()

    var prevPos1 = ""

    for (token in tokens) {
        val reading = token.pronunciation?.takeIf { it.isNotBlank() && it != "*" }
            ?: token.reading?.takeIf { it.isNotBlank() && it != "*" }

        val rawRom = if (!reading.isNullOrBlank()) {
            LyricsRomanizer.romanizeKana(reading)
        } else {
            LyricsRomanizer.romanizeKana(token.surface)
        }

        if (rawRom.isBlank()) continue

        val pos1 = token.partOfSpeechLevel1.orEmpty()
        val pos2 = token.partOfSpeechLevel2.orEmpty()

        val isAuxiliary = pos1 == "助動詞"
        val isDependent = pos2 == "非自立"
        val isSuffix = pos2 == "接尾"
        val isParticle = pos1 == "助詞"

        val shouldAttachToPrev = builder.isNotEmpty() && (
            isAuxiliary ||
            isDependent ||
            isSuffix ||
            (isParticle && prevPos1 == "助詞")
        )

        if (builder.isNotEmpty() && !shouldAttachToPrev && !builder.endsWith(" ")) {
            builder.append(" ")
        }

        builder.append(rawRom)
        prevPos1 = pos1
    }

    return builder
        .toString()
        .replace(Regex(" {2,}"), " ")
        .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
        .replace(Regex("([，。！？,.!?;:])(?=[a-zA-Z0-9])"), "$1 ")
        .trim()
}
