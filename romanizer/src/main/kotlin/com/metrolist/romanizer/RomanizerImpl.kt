package com.metrolist.romanizer

import com.atilika.kuromoji.ipadic.Tokenizer
import com.github.houbb.pinyin.util.PinyinHelper
import com.metrolist.shared.api.lyrics.romanizer.JapaneseRomanizer
import com.metrolist.shared.api.lyrics.romanizer.LyricsRomanizer
import com.metrolist.shared.api.lyrics.romanizer.MandarinRomanizer
import com.metrolist.shared.api.lyrics.romanizer.RomanizerRegistry

class JapaneseRomanizerImpl : JapaneseRomanizer {
    private val tokenizer by lazy {
        runCatching { Tokenizer() }.getOrNull()
    }

    override fun romanize(text: String): String {
        if (text.isBlank()) return text
        val tok = tokenizer ?: return LyricsRomanizer.romanizeKana(text)
        return runCatching {
            val tokens = tok.tokenize(text)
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

            romanizedTokens
                .joinToString(" ")
                .replace(Regex(" {2,}"), " ")
                .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
                .replace(Regex("([，。！？,.!?;:])(?=[a-zA-Z0-9])"), "$1 ")
                .trim()
        }.getOrElse {
            LyricsRomanizer.romanizeKana(text)
        }
    }
}

class MandarinRomanizerImpl : MandarinRomanizer {
    override fun romanize(text: String): String =
        PinyinHelper
            .toPinyin(text)
            .replace(Regex(" {2,}"), " ")
            .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
            .replace(Regex("([，。！？,.!?;:])\\s+"), "$1")
}

object RomanizerInitializer {
    fun init() {
        RomanizerRegistry.japaneseRomanizer = JapaneseRomanizerImpl()
        RomanizerRegistry.mandarinRomanizer = MandarinRomanizerImpl()
    }
}
