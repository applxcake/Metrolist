package com.metrolist.shared.api.lyrics.romanizer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JapaneseRomanizerTest {
    @Test
    fun mixedJapaneseUsesWholeStringTransliterationAndKeepsKanaBehavior() {
        val registered = RomanizerRegistry.japaneseRomanizer
        RomanizerRegistry.japaneseRomanizer = null
        try {
            for (text in listOf("君の名前", "東京タワー")) {
                val result = romanizeJapanese(text)
                assertTrue(result.isNotBlank())
                assertFalse(result.any { it in '\u3040'..'\u30ff' || it in '\u3400'..'\u9fff' })
            }
            val kana = "かなカタカナ"
            assertEquals(LyricsRomanizer.romanizeKana(kana), romanizeJapanese(kana))
            assertEquals(" ", romanizeJapanese(" "))
        } finally {
            RomanizerRegistry.japaneseRomanizer = registered
        }
    }
}
