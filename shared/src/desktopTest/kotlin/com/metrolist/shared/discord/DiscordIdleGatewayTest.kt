package com.metrolist.shared.discord

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscordIdleGatewayTest {
    @Test
    fun savedCredentialsDoNotOpenGatewayWhenPresenceIsDisabled() =
        runBlocking {
            val settings =
                Settings(MapSettings()).apply {
                    enableDiscordIntegration = false
                    discordAccessToken = "saved-token"
                }
            Settings.replaceSharedForTest(settings)
            val requests = AtomicInteger()
            val client =
                HttpClient(
                    MockEngine {
                        requests.incrementAndGet()
                        error("Disabled presence must not contact Discord")
                    },
                )
            try {
                DiscordRpcManager.init(client)
                withTimeout(5_000) { DiscordRpcManager.accessTokenFlow.first { it == "saved-token" } }
                DiscordRpcManager.reconnectWithToken("replacement-token")
                delay(100)
                assertEquals(0, requests.get())
                assertEquals("replacement-token", DiscordRpcManager.accessTokenFlow.value)
                assertEquals(DiscordRpcManager.Status.Disconnected, DiscordRpcManager.connectionStatus.value)
            } finally {
                DiscordRpcManager.destroy()
                client.close()
                Settings.replaceSharedForTest(null)
            }
        }
}
