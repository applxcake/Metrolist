package com.metrolist.shared.api.lyrics

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsRomanizerTest {
    @Test
    fun romanizesChineseAsToneMarkedPinyin() =
        runBlocking {
            val result =
                LyricsRomanizer.romanize(
                    fullText = "你好世界",
                    line = "你好世界",
                    enabledLanguages = setOf("Chinese"),
                    cyrillicByLine = false,
                )

            assertEquals("nǐ hǎo shì jiè", result)
        }

    @Test
    fun preservesPunctuationAroundPinyin() =
        runBlocking {
            val result =
                LyricsRomanizer.romanize(
                    fullText = "你好，世界！",
                    line = "你好，世界！",
                    enabledLanguages = setOf("Chinese"),
                    cyrillicByLine = false,
                )

            assertEquals("nǐ hǎo，shì jiè！", result)
        }

    @Test
    fun romanizesJapaneseKanjiAndKanaWithKuromoji() =
        runBlocking {
            val result =
                LyricsRomanizer.romanize(
                    fullText = "君のことが好き",
                    line = "君のことが好き",
                    enabledLanguages = setOf("Japanese"),
                    cyrillicByLine = false,
                )

            assertEquals("kimi no koto ga suki", result)
        }

    @Test
    fun romanizesJapaneseKanaOnlyWithKuromoji() =
        runBlocking {
            val result =
                LyricsRomanizer.romanize(
                    fullText = "こんにちは",
                    line = "こんにちは",
                    enabledLanguages = setOf("Japanese"),
                    cyrillicByLine = false,
                )

            assertEquals("konnichiwa", result)
        }
}
