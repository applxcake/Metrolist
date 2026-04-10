package com.metrolist.shared.youtube.extraction.models

import com.metrolist.shared.api.innertube.models.response.PlayerResponse

data class ClientResult(
    val clientName: String,
    val userAgent: String,
    val response: PlayerResponse,
    val usedPoToken: Boolean = false,
)
