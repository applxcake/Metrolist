package com.metrolist.shared.discord

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiscordConnectionGenerationTest {
    @Test
    fun newerConnectionInvalidatesOlderCallbacks() {
        val generation = DiscordConnectionGeneration()
        val first = generation.next()

        assertTrue(generation.isCurrent(first))
        val second = generation.next()

        assertFalse(generation.isCurrent(first))
        assertTrue(generation.isCurrent(second))
    }
}
