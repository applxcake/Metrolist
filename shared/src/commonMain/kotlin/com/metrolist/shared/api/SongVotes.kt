package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.asObject
import com.metrolist.shared.api.YouTubeResponseParser.findAllObjects
import com.metrolist.shared.api.YouTubeResponseParser.primitiveText
import com.metrolist.shared.state.SongLikeState
import io.ktor.client.statement.HttpResponse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

internal fun parseSongVotes(response: JsonObject): Map<String, SongVote> =
    buildMap {
        fun record(
            button: JsonObject,
            rowId: String? = null,
        ) {
            val target = button["target"].asObject()
            val id = if (target == null) rowId else target["videoId"].primitiveText()
            if (id == null) return
            val status = button["likeStatus"].primitiveText() ?: return
            val vote = SongVote.entries.firstOrNull { it.name == status } ?: return
            if (id.isNotBlank()) put(id, vote)
        }
        response.findAllObjects("likeButtonRenderer").forEach { record(it) }
        response.findAllObjects("musicResponsiveListItemRenderer").forEach { row ->
            val id =
                row["playlistItemData"].asObject()?.get("videoId").primitiveText()
                    ?: row["overlay"]
                        .findAllObjects("watchEndpoint")
                        .firstOrNull()
                        ?.get("videoId")
                        .primitiveText()
            row["menu"].findAllObjects("likeButtonRenderer").forEach { record(it, id) }
        }
    }

internal suspend fun HttpResponse.browseResponseWithVotes(
    innerTube: InnerTube,
    session: InnerTube.SessionSnapshot,
    revision: Long,
    authenticated: Boolean = true,
): BrowseResponse {
    val raw = bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)
    if (innerTube.sessionSnapshot() != session) throw CancellationException("YouTube session changed")
    if (authenticated && innerTube.hasSapCookieAuth(session)) {
        SongLikeState.reconcileRemoteVotes(parseSongVotes(raw), revision)
    }
    return repositoryJson.decodeFromJsonElement<BrowseResponse>(raw)
}
