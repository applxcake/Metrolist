package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities

class IosTokenProvider : TokenProvider {
    override val capabilities: TokenProviderCapabilities = TokenProviderCapabilities()

    override suspend fun getPoToken(
        videoId: String,
        visitorData: String,
        cookie: String?,
    ): PoTokenResult? = null

    override suspend fun prewarm(cookie: String?) {}

    override suspend fun close() {}

    override suspend fun invalidateAttestation() {}
}

@Suppress("FunctionName")
actual fun PlatformTokenProvider(): TokenProvider = IosTokenProvider()
