package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.diagnosticSummary
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentHintsTest {
    @Test
    fun diagnosticSummaryDoesNotExposeSourceMetadata() {
        val summary =
            ContentHints(
                endpointParams = "private-endpoint-params",
                sourceSong = SongItem("private-id", "private-title", null, emptyList(), null),
            ).diagnosticSummary()

        assertFalse("private-endpoint-params" in summary)
        assertFalse("private-id" in summary)
        assertFalse("private-title" in summary)
        assertTrue("endpointParamsPresent=true" in summary)
        assertTrue("sourceSongPresent=true" in summary)
    }
}
