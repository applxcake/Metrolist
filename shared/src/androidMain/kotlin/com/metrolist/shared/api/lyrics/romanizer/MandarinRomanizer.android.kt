package com.metrolist.shared.api.lyrics.romanizer

internal actual fun romanizeMandarin(text: String): String = RomanizerRegistry.mandarinRomanizer?.romanize(text) ?: text
