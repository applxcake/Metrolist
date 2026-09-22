package com.metrolist.shared.discord

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiscordShutdownTest {
    @Test
    fun presenceClearAndCloseUseOneGatewayOperation() =
        runTest {
            val events = mutableListOf<String>()

            flushDiscordPresenceBeforeClose(shouldClear = true) { clearPresence ->
                if (clearPresence) events += "clear"
                events += "close"
            }

            assertEquals(listOf("clear", "close"), events)
        }

    @Test
    fun unreadyGatewayClosesWithoutPresenceClear() =
        runTest {
            val events = mutableListOf<String>()

            flushDiscordPresenceBeforeClose(shouldClear = false) { clearPresence ->
                if (clearPresence) events += "clear"
                events += "close"
            }

            assertEquals(listOf("close"), events)
        }

    @Test
    fun stalledGatewayShutdownDoesNotBlockAppShutdown() =
        runTest {
            var completed = false

            flushDiscordPresenceBeforeClose(
                shouldClear = true,
                timeoutMs = 1L,
                shutdownGateway = { awaitCancellation() },
            )
            completed = true

            assertTrue(completed)
        }
}
