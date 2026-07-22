package com.metrolist.shared.youtube.lyrics

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.GetTranscriptResponse
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.lyrics.YouTubeTranscriptCue
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonObject

class InnerTubeLyricsApi(
    private val innerTube: InnerTube,
) : YouTubeLyricsApi {
    override suspend fun watchNext(videoId: String): JsonObject = innerTube.next(YouTubeClient.WEB_REMIX, videoId = videoId).body()

    override suspend fun browse(browseId: String): JsonObject = innerTube.browse(YouTubeClient.WEB_REMIX, browseId = browseId).body()

    override suspend fun player(videoId: String): JsonObject = innerTube.player(YouTubeClient.WEB, videoId).body()

    override suspend fun transcript(videoId: String): List<YouTubeTranscriptCue> {
        val response = innerTube.getTranscript(YouTubeClient.WEB, videoId).body<GetTranscriptResponse>()
        return response.actions
            ?.firstOrNull()
            ?.updateEngagementPanelAction
            ?.content
            ?.transcriptRenderer
            ?.body
            ?.transcriptBodyRenderer
            ?.cueGroups
            .orEmpty()
            .mapNotNull { group ->
                val cue =
                    group.transcriptCueGroupRenderer
                        ?.cues
                        ?.firstOrNull()
                        ?.transcriptCueRenderer ?: return@mapNotNull null
                val text =
                    cue.cue
                        ?.simpleText
                        ?.trim('♪')
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                val startMs = cue.startOffsetMs ?: return@mapNotNull null
                YouTubeTranscriptCue(
                    text = text,
                    startMs = startMs,
                    durationMs = cue.durationMs ?: 0L,
                )
            }
    }

    override suspend fun getText(url: String): String = innerTube.httpClient.get(url).bodyAsText()
}
