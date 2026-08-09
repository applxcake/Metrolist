package com.metrolist.shared.youtube.extraction.models

import com.metrolist.shared.api.innertube.models.response.PlayerResponse

data class ClientResult(
    val clientName: String,
    val profileId: String,
    val userAgent: String,
    val response: PlayerResponse,
    val usedPoToken: Boolean = false,
    val streamingDataPoToken: String? = null,
    val clientId: Int = 0,
    val clientVersion: String = "",
    val useSabr: Boolean = false,
)
