package com.metrolist.shared.network

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable

suspend fun HttpResponse.bodyAsTextLimited(maxBytes: Int): String? {
    require(maxBytes > 0)
    val channel = bodyAsChannel()
    try {
        if (headers[HttpHeaders.ContentLength]?.toLongOrNull()?.let { it > maxBytes } == true) return null
        val bytes = ByteArray(maxBytes + 1)
        var size = 0
        while (size < bytes.size) {
            val read = channel.readAvailable(bytes, size, bytes.size - size)
            if (read == -1) break
            if (read == 0) continue
            size += read
        }
        if (size > maxBytes) return null
        return bytes.decodeToString(0, size)
    } finally {
        channel.cancel(null)
    }
}

internal data class TextResponse(
    val status: HttpStatusCode,
    val headers: Headers,
    val body: String?,
)

// Reading within execute is essential: Ktor's ordinary get/post eagerly buffer the entire body.
internal suspend fun HttpStatement.readTextLimited(maxBytes: Int): TextResponse =
    execute { response -> TextResponse(response.status, response.headers, response.bodyAsTextLimited(maxBytes)) }
