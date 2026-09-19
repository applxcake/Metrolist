package meow.nyx.spotlib

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import com.google.protobuf.WireFormat
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.net.URI
import java.text.Normalizer

private const val CANVAS_ENDPOINT = "https://spclient.wg.spotify.com/canvaz-cache/v0/canvases"

internal suspend fun SpotifyClient.fetchCanvasUrl(
    title: String,
    artist: String,
): String? {
    val trackId = searchTrackId(title, artist) ?: return null
    ensureAuth()
    val token = session.accessToken ?: return null
    val response =
        api.post(CANVAS_ENDPOINT) {
            header(HttpHeaders.Accept, "application/protobuf")
            header(HttpHeaders.ContentType, "application/x-www-form-urlencoded")
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody(canvasRequest("spotify:track:$trackId"))
        }
    if (response.status.value == 401) throw SpotifySessionExpiredException("Canvas session expired")
    if (response.status.value !in 200..299) throw SpotifyException("Canvas: HTTP ${response.status.value}")
    return canvasUrl(response.body<ByteArray>())
}

private suspend fun SpotifyClient.searchTrackId(
    title: String,
    artist: String,
): String? {
    val response =
        query(
            "searchSuggestions",
            Queries.SEARCH_SUGGESTIONS_HASH,
            buildJsonObject {
                put("query", "track:$title artist:$artist")
                put("limit", 5)
                put("numberOfTopResults", 5)
                put("offset", 0)
                put("includeAuthors", false)
                put("includeAlbumPreReleases", false)
                put("includeEpisodeContentRatingsV2", false)
            },
        )
    return canvasSearchTracks(response)
        .firstOrNull { canvasTrackMatches(title, artist, it) }
        ?.trackId()
}

internal fun canvasSearchTracks(response: JsonObject): List<JsonObject> =
    response["data"]
        ?.jsonObject
        ?.get("searchV2")
        ?.jsonObject
        ?.get("topResultsV2")
        ?.jsonObject
        ?.get("itemsV2")
        ?.jsonArray
        ?.mapNotNull { wrapper ->
            wrapper.jsonObject["item"]
                ?.jsonObject
                ?.takeIf { it["__typename"]?.jsonPrimitive?.content == "TrackResponseWrapper" }
                ?.get("data") as? JsonObject
        }.orEmpty()

internal fun canvasTrackMatches(
    title: String,
    artist: String,
    candidate: JsonObject,
): Boolean {
    val requestedArtist = normalizeCanvasText(artist)
    val artists = candidate.canvasArtists()
    return requestedArtist.isNotEmpty() &&
        normalizeCanvasText(title) == normalizeCanvasText(candidate["name"]?.jsonPrimitive?.content.orEmpty()) &&
        (
            requestedArtist == normalizeCanvasText(artists.firstOrNull().orEmpty()) ||
                requestedArtist == normalizeCanvasText(artists.joinToString(", "))
        )
}

private fun JsonObject.canvasArtists(): List<String> =
    (this["artists"] as? JsonArray)
        ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
        ?: this["artists"]
            ?.jsonObject
            ?.get("items")
            ?.jsonArray
            ?.mapNotNull {
                it.jsonObject["profile"]
                    ?.jsonObject
                    ?.get("name")
                    ?.jsonPrimitive
                    ?.content
            }.orEmpty()

private fun JsonObject.trackId(): String? =
    this["id"]?.jsonPrimitive?.content
        ?: this["uri"]?.jsonPrimitive?.content?.substringAfterLast(':')

private fun normalizeCanvasText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD).filter(Char::isLetterOrDigit).lowercase()

internal fun canvasRequest(trackUri: String): ByteArray {
    val track =
        ByteArrayOutputStream()
            .also { output ->
                CodedOutputStream.newInstance(output).apply {
                    writeString(1, trackUri)
                    flush()
                }
            }.toByteArray()
    return ByteArrayOutputStream()
        .also { output ->
            CodedOutputStream.newInstance(output).apply {
                writeByteArray(1, track)
                flush()
            }
        }.toByteArray()
}

internal fun canvasUrl(bytes: ByteArray): String? = runCatching { canvasUrl(CodedInputStream.newInstance(bytes)) }.getOrNull()

private fun canvasUrl(input: CodedInputStream): String? {
    while (true) {
        val tag = input.readTag()
        if (tag == 0) return null
        if (WireFormat.getTagFieldNumber(tag) == 1 && WireFormat.getTagWireType(tag) == WireFormat.WIRETYPE_LENGTH_DELIMITED) {
            return canvasUrlFromEntry(CodedInputStream.newInstance(input.readByteArray()))
        }
        if (!input.skipField(tag)) return null
    }
}

private fun canvasUrlFromEntry(input: CodedInputStream): String? {
    while (true) {
        val tag = input.readTag()
        if (tag == 0) return null
        if (WireFormat.getTagFieldNumber(tag) == 2 && WireFormat.getTagWireType(tag) == WireFormat.WIRETYPE_LENGTH_DELIMITED) {
            return input.readString().takeIf(::isCanvasUrl)
        }
        if (!input.skipField(tag)) return null
    }
}

private fun isCanvasUrl(url: String): Boolean =
    runCatching { URI(url) }
        .getOrNull()
        ?.let { it.scheme == "https" && it.userInfo.isNullOrBlank() && it.host?.endsWith(".scdn.co") == true }
        ?: false
