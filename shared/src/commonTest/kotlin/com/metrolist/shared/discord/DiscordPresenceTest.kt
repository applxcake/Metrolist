package com.metrolist.shared.discord

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscordPresenceTest {
    @Test
    fun richPresenceIncludesApplicationAndButtons() {
        val activity =
            DiscordPresence.buildActivity(
                name = "Metrolist",
                type = ActivityType.Listening,
                applicationId = "app-id",
                buttons = listOf("Listen" to "https://example.com/song"),
            )

        val json =
            Json
                .parseToJsonElement(
                    DiscordPresence.buildPresenceUpdate(PresenceStatus.Online, activities = listOf(activity)),
                ).jsonObject
        val wireActivity =
            json
                .getValue("d")
                .jsonObject
                .getValue("activities")
                .jsonArray
                .single()
                .jsonObject

        assertEquals("app-id", wireActivity.getValue("application_id").jsonPrimitive.content)
        assertEquals(
            "Listen",
            wireActivity
                .getValue("buttons")
                .jsonArray
                .single()
                .jsonPrimitive.content,
        )
        assertEquals(
            "https://example.com/song",
            wireActivity
                .getValue("metadata")
                .jsonObject
                .getValue("button_urls")
                .jsonArray
                .single()
                .jsonPrimitive.content,
        )
    }
}
