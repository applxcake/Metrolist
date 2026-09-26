package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeShelfHeaderTest {
    @Test
    fun preservesRecommendationSourceRatherThanUsingARecommendedItem() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        val client = HttpClient(MockEngine { error("Shelf parsing must not make requests") })
        try {
            val sections = mutableListOf<HomeSection>()
            YouTubeRepository(InnerTube(client)).processShelfToSections(
                Json
                    .parseToJsonElement(
                        """
                        {"musicCarouselShelfRenderer": {
                          "header": {"musicCarouselShelfBasicHeaderRenderer": {
                            "title": {"runs": [{"text": "Source artist", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCsource"}}}]},
                            "strapline": {"runs": [{"text": "Similar to"}]},
                            "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://example.com/source.jpg"}]}}}
                          }},
                          "numItemsPerColumn": "2",
                          "contents": [{"musicNavigationButtonRenderer": {
                            "buttonText": {"runs": [{"text": "Recommendation"}]},
                            "clickCommand": {"browseEndpoint": {"browseId": "UCrecommendation"}}
                          }}]
                        }}
                        """.trimIndent(),
                    ).jsonObject,
                sections,
            )
            val section = sections.single()
            assertEquals("Source artist", section.title)
            assertEquals("Similar to", section.subtitle)
            assertEquals("UCsource", section.headerBrowseId)
            assertEquals("https://example.com/source.jpg", section.thumbnail)
            assertEquals("UCrecommendation", section.items.single().id)
            assertEquals(true, section.isMultiRow)
        } finally {
            client.close()
            Settings.replaceSharedForTest(null)
        }
    }
}
