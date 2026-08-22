package com.metrolist.shared.api.lyrics.romanizer

internal actual fun romanizeJapanese(text: String): String =
    RomanizerRegistry.japaneseRomanizer?.romanize(text)
        ?: LyricsRomanizer.romanizeKana(text)
