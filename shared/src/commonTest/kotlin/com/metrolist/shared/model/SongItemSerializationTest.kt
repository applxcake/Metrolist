package com.metrolist.shared.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertNull

class SongItemSerializationTest {
    @Test
    fun olderPersistedQueueItemsUseMetadataDefaults() {
        val item =
            Json.decodeFromString<SongItem>(
                """{"id":"video","title":"Track","thumbnail":null,"artists":[],"album":null}""",
            )

        assertNull(item.year)
        assertNull(item.trackNumber)
        assertNull(item.totalTrackCount)
        assertNull(item.genre)
        assertNull(item.queueSourceTitle)
    }
}
