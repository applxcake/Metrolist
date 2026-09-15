package com.metrolist.shared.api.lyrics.romanizer

import kotlinx.atomicfu.atomic

interface JapaneseRomanizer {
    fun romanize(text: String): String
}

interface MandarinRomanizer {
    fun romanize(text: String): String
}

object RomanizerRegistry {
    private val japanese = atomic<JapaneseRomanizer?>(null)
    private val mandarin = atomic<MandarinRomanizer?>(null)

    var japaneseRomanizer: JapaneseRomanizer?
        get() = japanese.value
        set(value) {
            japanese.value = value
        }

    var mandarinRomanizer: MandarinRomanizer?
        get() = mandarin.value
        set(value) {
            mandarin.value = value
        }
}
