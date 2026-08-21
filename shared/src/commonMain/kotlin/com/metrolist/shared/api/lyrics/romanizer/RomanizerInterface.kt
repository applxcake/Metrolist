package com.metrolist.shared.api.lyrics.romanizer

interface JapaneseRomanizer {
    fun romanize(text: String): String
}

interface MandarinRomanizer {
    fun romanize(text: String): String
}

object RomanizerRegistry {
    var japaneseRomanizer: JapaneseRomanizer? = null
    var mandarinRomanizer: MandarinRomanizer? = null
}
