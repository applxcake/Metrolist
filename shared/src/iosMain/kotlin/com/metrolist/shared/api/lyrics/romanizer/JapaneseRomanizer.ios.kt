package com.metrolist.shared.api.lyrics.romanizer

internal actual suspend fun prepareJapaneseRomanizer(): Boolean = true

internal actual fun romanizeJapanese(text: String): String = if (containsJapaneseKanji(text)) text else LyricsRomanizer.romanizeKana(text)
