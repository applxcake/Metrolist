package com.metrolist.shared.api.lyrics.romanizer

internal expect fun romanizeJapanese(text: String): String

internal fun romanizeJapaneseFallback(text: String): String {
    // This is the implementation that used to be here, but we'll move it to actuals
    // to allow optional bundling on Android.
    return text
}
