package com.metrolist.android.discord

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscordGatewayTest {
    @Test
    fun freshIdentifyResetsRegionalResumeGateway() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val gateway =
            DiscordGateway(
                appId = "test",
                tokenProvider = { "Bearer token" },
                externalScope = scope,
            )

        try {
            gateway.setGatewayUrl("wss://gateway-us-east1-c.discord.gg/?v=10&encoding=json")

            gateway.resetForFreshIdentify()

            assertEquals(
                "wss://gateway.discord.gg/?v=10&encoding=json",
                gateway.currentGatewayUrl,
            )
        } finally {
            gateway.closeHttp()
            scope.cancel()
        }
    }
}
