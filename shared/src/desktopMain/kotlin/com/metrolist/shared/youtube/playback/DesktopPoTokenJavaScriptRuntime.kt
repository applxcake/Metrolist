package com.metrolist.shared.youtube.playback

interface DesktopPoTokenJavaScriptRuntime {
    val available: Boolean

    suspend fun evaluate(script: String): String

    suspend fun reset()
}

const val PAGE_BOUND_PO_TOKEN_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
