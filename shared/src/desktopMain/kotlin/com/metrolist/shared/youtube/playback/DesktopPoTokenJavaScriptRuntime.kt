package com.metrolist.shared.youtube.playback

interface DesktopPoTokenJavaScriptRuntime {
    /** Whether JavaScript can run here; implementations may initialize on first evaluation. */
    val available: Boolean

    suspend fun evaluate(script: String): String

    suspend fun reset()
}

val PAGE_BOUND_PO_TOKEN_USER_AGENT: String
    get() {
        val os = System.getProperty("os.name").lowercase()
        val platform =
            when {
                os.contains("win") -> "Windows NT 10.0; Win64; x64"
                os.contains("mac") -> "Macintosh; Intel Mac OS X 14_5"
                else -> "X11; Linux x86_64"
            }
        return "Mozilla/5.0 ($platform) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"
    }
