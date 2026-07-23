package com.metrolist.shared.youtube.playback

interface TokenProvider {
    /**
     * @param videoId Binding value for the GVS streaming token.
     * @param visitorData Binding value for the player request token.
     * @param cookie Optional raw `Cookie` header value (e.g. from InnerTube). Lets the WebView see the same session as InnerTube for PO extraction.
     */
    suspend fun getPoToken(
        videoId: String,
        visitorData: String,
        cookie: String? = null,
    ): PoTokenResult?

    suspend fun prewarm(cookie: String? = null) {}

    suspend fun close() {}
}

data class PoTokenResult(
    val playerRequestToken: String,
    val streamingDataToken: String,
    val visitorData: String,
)
