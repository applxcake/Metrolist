package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.strategy.PoTokenProviderKind

data class TokenProviderCapabilities(
    val providers: Set<PoTokenProviderKind> = emptySet(),
    val usesWebView: Boolean = false,
)

interface TokenProvider {
    /**
     * Describes the attestation platforms this provider can actually mint for.
     * Web BotGuard tokens cannot be substituted for Android DroidGuard or iOS attestation.
     */
    val capabilities: TokenProviderCapabilities
        get() = TokenProviderCapabilities()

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

    suspend fun invalidateAttestation() {}

    suspend fun close() {}
}

data class PoTokenResult(
    val playerRequestToken: String,
    val streamingDataToken: String,
    val visitorData: String,
)
