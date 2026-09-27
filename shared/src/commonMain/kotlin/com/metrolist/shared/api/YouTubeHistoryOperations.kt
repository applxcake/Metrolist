package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeHistoryParser.parseHistoryResponse
import com.metrolist.shared.api.YouTubeResponseParser.browseId
import com.metrolist.shared.settings.Settings
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

internal class YouTubeHistoryOperations(
    private val innerTube: InnerTube,
    private val requireCurrentSession: (InnerTube.SessionSnapshot) -> Unit,
) {
    fun isYouTubeHistoryAvailable(): Boolean = innerTube.hasSapCookieAuth()

    fun isHistorySyncEnabled(): Boolean = isYouTubeHistoryAvailable() && Settings.shared.ytmSync && !Settings.shared.pauseListenHistory

    suspend fun getHistory(): List<YouTubeHistoryEntry> = getHistoryResult().entries

    suspend fun getHistoryResult(): YouTubeHistoryResult =
        try {
            val requestSession = innerTube.sessionSnapshot()
            if (!Settings.shared.ytmSync || Settings.shared.pauseListenHistory || !innerTube.hasSapCookieAuth(requestSession)) {
                return YouTubeHistoryResult(emptyList(), complete = true)
            }

            suspend fun loadPage(
                browseId: String? = null,
                continuation: String? = null,
            ): BrowseResponse {
                requireCurrentSession(requestSession)
                val response =
                    innerTube.browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        continuation = continuation,
                        setLogin = true,
                    )
                requireCurrentSession(requestSession)
                check(response.status.isSuccess()) { "History browse failed with HTTP ${response.status.value}" }
                return response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT).also { requireCurrentSession(requestSession) }
            }

            val first = parseHistoryResponse(loadPage(browseId = "FEmusic_history"))
            val result =
                collectPageBranches(first, maxRequests = Int.MAX_VALUE) { branch ->
                    parseHistoryResponse(loadPage(continuation = branch.token), branch.sectionTitle)
                }
            requireCurrentSession(requestSession)
            YouTubeHistoryResult(result.items, result.complete)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            YouTubeHistoryResult(emptyList(), complete = false)
        }

    suspend fun removeHistoryItems(feedbackTokens: List<String>) {
        val tokens = feedbackTokens.filter { it.isNotBlank() }
        if (tokens.isEmpty() || !isYouTubeHistoryAvailable()) return
        val response = innerTube.feedback(YouTubeClient.WEB_REMIX, tokens)
        check(response.status.isSuccess()) { "History removal failed with HTTP ${response.status.value}" }
    }
}
