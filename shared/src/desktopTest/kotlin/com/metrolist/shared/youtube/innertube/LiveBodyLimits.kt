package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.bodyAsTextLimited
import io.ktor.client.statement.HttpResponse
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

private const val LIVE_JSON_LIMIT = 16 * 1024 * 1024

private val liveJson =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

internal suspend inline fun <reified T> HttpResponse.bodyLimitedForLive(): T = liveJson.decodeFromString(bodyAsTextLimited(LIVE_JSON_LIMIT))

internal suspend fun HttpResponse.bodyAsTextLimitedForLive(): String = bodyAsTextLimited(LIVE_JSON_LIMIT)
