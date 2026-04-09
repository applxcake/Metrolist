package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

interface ClientFallbackStrategy {
    fun resolveClients(hints: ContentHints): List<YouTubeClient>
}
