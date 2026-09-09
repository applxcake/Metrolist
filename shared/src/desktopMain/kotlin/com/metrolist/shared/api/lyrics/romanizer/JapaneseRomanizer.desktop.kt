package com.metrolist.shared.api.lyrics.romanizer

internal actual fun romanizeJapanese(text: String): String = LyricsRomanizer.romanizeKana(text)
