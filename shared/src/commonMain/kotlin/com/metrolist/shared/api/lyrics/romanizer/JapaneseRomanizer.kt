package com.metrolist.shared.api.lyrics.romanizer

internal expect fun romanizeJapanese(text: String): String

internal expect suspend fun prepareJapaneseRomanizer(): Boolean
