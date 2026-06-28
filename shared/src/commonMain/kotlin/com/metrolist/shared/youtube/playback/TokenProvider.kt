package com.metrolist.shared.youtube.playback

interface TokenProvider {
    /**
     * @param cookie Optional raw `Cookie` header value (e.g. from InnerTube). Lets the WebView see the same session as InnerTube for PO extraction.
     */
    suspend fun getPoToken(
        videoId: String,
        cookie: String? = null,
    ): String?

    suspend fun prewarm(cookie: String? = null) {}
}
