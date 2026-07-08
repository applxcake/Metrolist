package com.metrolist.shared.youtube.playback

interface TokenProvider {
    /**
     * @param identifier PO token binding value. Most clients use the videoId; some web clients need visitorData.
     * @param cookie Optional raw `Cookie` header value (e.g. from InnerTube). Lets the WebView see the same session as InnerTube for PO extraction.
     */
    suspend fun getPoToken(
        identifier: String,
        cookie: String? = null,
    ): String?

    suspend fun prewarm(cookie: String? = null) {}
}
