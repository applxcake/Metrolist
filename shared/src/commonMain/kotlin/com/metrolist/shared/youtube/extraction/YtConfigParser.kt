package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.youtube.extraction.models.PlayerConfig

interface YtConfigParser {
    /**
     * @param useLoginCookies When true and a login cookie is configured, sends it on the watch-page request.
     * Anonymous fetch is faster for typical SFW playback; retry with cookies when cipher/age-gate needs the signed-in HTML.
     */
    suspend fun fetchConfig(
        videoId: String,
        useLoginCookies: Boolean = false,
    ): PlayerConfig

    /** Fetches the per-video embed configuration needed by WEB_EMBEDDED_PLAYER. */
    suspend fun fetchEmbeddedConfig(
        videoId: String,
        useLoginCookies: Boolean = false,
    ): PlayerConfig = fetchConfig(videoId, useLoginCookies)
}
