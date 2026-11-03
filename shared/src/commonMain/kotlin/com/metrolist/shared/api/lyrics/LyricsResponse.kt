package com.metrolist.shared.api.lyrics

import com.metrolist.shared.network.ExpectedHttpFailureStatusCodes
import com.metrolist.shared.network.readTextLimited
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpStatement
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

internal fun HttpRequestBuilder.expectMissingLyrics() {
    attributes.put(ExpectedHttpFailureStatusCodes, setOf(HttpStatusCode.NotFound.value))
}

internal class LyricsHttpStatusException(
    statusCode: Int,
) : IllegalStateException("Lyrics request failed with HTTP $statusCode")

internal suspend fun HttpStatement.readLyricsText(maxBytes: Int = 1024 * 1024): String? {
    val response = readTextLimited(maxBytes)
    if (response.status == HttpStatusCode.NotFound || response.status == HttpStatusCode.NoContent) return null
    if (!response.status.isSuccess()) throw LyricsHttpStatusException(response.status.value)
    return checkNotNull(response.body) { "Lyrics response exceeds size limit" }
}
