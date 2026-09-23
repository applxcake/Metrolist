package com.metrolist.shared.api.lyrics.romanizer

import kotlin.test.Test
import kotlin.test.assertEquals

class JapaneseRomanizerTest {
    @Test
    fun offlineFallbackKeepsKanjiUnchangedInsteadOfApplyingChineseReadings() {
        assertEquals("君", romanizeJapanese("君"))
        assertEquals("君の名前", romanizeJapanese("君の名前"))
        assertEquals("𠮷の", romanizeJapanese("𠮷の"))

        val kana = "かなカタカナ"
        assertEquals(LyricsRomanizer.romanizeKana(kana), romanizeJapanese(kana))
        assertEquals(" ", romanizeJapanese(" "))
    }
}
