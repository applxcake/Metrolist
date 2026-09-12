package com.metrolist.shared.api.lyrics.romanizer

import platform.Foundation.NSString
import platform.Foundation.NSStringTransformStripDiacritics
import platform.Foundation.NSStringTransformToLatin
import platform.Foundation.stringByApplyingTransform

internal actual fun romanizeJapanese(text: String): String {
    val registered = RomanizerRegistry.japaneseRomanizer?.romanize(text)
    if (registered != null) return registered

    val kanaRomanized = LyricsRomanizer.romanizeKana(text)
    if (text.none { it in '\u3400'..'\u9fff' || it in '\uf900'..'\ufaff' || it.isHighSurrogate() }) return kanaRomanized

    return runCatching {
        val ns = text as Any as NSString
        val latin = ns.stringByApplyingTransform(NSStringTransformToLatin, reverse = false) ?: return@runCatching text
        val stripped = (latin as Any as NSString).stringByApplyingTransform(NSStringTransformStripDiacritics, reverse = false) ?: latin
        stripped
            .replace(Regex(" {2,}"), " ")
            .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
            .replace(Regex("([，。！？,.!?;:])(?=[a-zA-Z0-9])"), "$1 ")
            .trim()
    }.getOrDefault(text)
}
