package com.metrolist.shared.discord

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscordCurrentUserTest {
    @Test
    fun absentNullAndBlankDisplayNamesUseTheUsername() =
        runTest {
            Settings.replaceSharedForTest(Settings(MapSettings()).apply { enableDiscordIntegration = false })
            try {
                for ((field, expected) in listOf(
                    "" to "handle",
                    ",\"global_name\":null" to "handle",
                    ",\"global_name\":\"  \"" to "handle",
                    ",\"global_name\":\"Name\"" to "Name",
                )) {
                    HttpClient(MockEngine { respond("{\"id\":\"1\",\"username\":\"handle\"$field}") }).use { client ->
                        DiscordRpcManager.init(client, StandardTestDispatcher(testScheduler))
                        try {
                            assertEquals(expected, DiscordRpcManager.fetchCurrentUser("token")?.name)
                        } finally {
                            DiscordRpcManager.destroy()
                        }
                    }
                }
            } finally {
                Settings.replaceSharedForTest(null)
            }
        }
}
