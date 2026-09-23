package com.metrolist.shared.api.lyrics.romanizer

internal actual suspend fun prepareJapaneseRomanizer(): Boolean = true

internal actual fun romanizeJapanese(text: String): String = if (text.any(::isKanji)) text else LyricsRomanizer.romanizeKana(text)

private fun isKanji(character: Char): Boolean = character in '\u3400'..'\u9fff' || character in '\uf900'..'\ufaff'
