package com.metrolist.shared.api.lyrics

import com.metrolist.shared.network.readTextLimited
import io.ktor.client.statement.HttpStatement
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

internal suspend fun HttpStatement.readLyricsText(maxBytes: Int = 1024 * 1024): String? {
    val response = readTextLimited(maxBytes)
    if (response.status == HttpStatusCode.NotFound || response.status == HttpStatusCode.NoContent) return null
    check(response.status.isSuccess()) { "Lyrics request failed with HTTP ${response.status.value}" }
    return checkNotNull(response.body) { "Lyrics response exceeds size limit" }
}
