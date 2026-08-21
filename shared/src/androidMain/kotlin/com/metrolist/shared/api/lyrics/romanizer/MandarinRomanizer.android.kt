package com.metrolist.shared.api.lyrics.romanizer

internal actual fun romanizeMandarin(text: String): String {
    return RomanizerRegistry.mandarinRomanizer?.romanize(text) ?: text
}
