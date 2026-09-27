package com.metrolist.shared.api

import com.metrolist.shared.model.HomeSection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeShelfHeaderTest {
    @Test
    fun preservesRecommendationSourceRatherThanUsingARecommendedItem() {
        val sections = mutableListOf<HomeSection>()
        YouTubeResponseParser.processShelfToSections(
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
    }
}
