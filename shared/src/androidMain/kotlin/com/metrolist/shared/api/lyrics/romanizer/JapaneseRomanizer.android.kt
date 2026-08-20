package com.metrolist.shared.api.lyrics.romanizer

internal actual fun romanizeJapanese(text: String): String {
    return RomanizerRegistry.japaneseRomanizer?.romanize(text)
        ?: LyricsRomanizer.romanizeKana(text)
}
