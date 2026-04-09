package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.youtube.extraction.models.PlayerConfig

interface YtConfigParser {
    suspend fun fetchConfig(videoId: String): PlayerConfig
}
