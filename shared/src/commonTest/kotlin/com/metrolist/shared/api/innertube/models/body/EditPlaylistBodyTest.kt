package com.metrolist.shared.api.innertube.models.body

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.jsonPrimitive

class EditPlaylistBodyTest {
    @Test
    fun setPlaylistDescriptionActionUsesExpectedMutationPayload() {
        val action = Action.SetPlaylistDescriptionAction("A description")

        assertEquals("ACTION_SET_PLAYLIST_DESCRIPTION", action["action"]?.jsonPrimitive?.content)
        assertEquals("A description", action["playlistDescription"]?.jsonPrimitive?.content)
    }
}
