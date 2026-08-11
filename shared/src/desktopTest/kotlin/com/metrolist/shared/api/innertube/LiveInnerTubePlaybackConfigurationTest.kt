package com.metrolist.shared.api.innertube

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LiveInnerTubePlaybackConfigurationTest {
    @Test
    fun playbackMatrixAcceptsExactlyThreeDistinctYouTubeUrls() {
        withSystemProperty(
            "innerTubePlaybackUrls",
            "https://music.youtube.com/watch?v=6LEs1yKXnb8," +
                "https://www.youtube.com/watch?v=5QBLlknVo7E," +
                "https://youtu.be/1-iKwZKc7Ok",
        ) {
            assertEquals(
                listOf("6LEs1yKXnb8", "5QBLlknVo7E", "1-iKwZKc7Ok"),
                LiveInnerTubeSuite.playbackStreamCases().map { it.videoId },
            )
        }

        withSystemProperty(
            "innerTubePlaybackUrls",
            "https://youtu.be/6LEs1yKXnb8," +
                "https://www.youtube.com/watch?v=6LEs1yKXnb8," +
                "https://music.youtube.com/watch?v=5QBLlknVo7E",
        ) {
            assertFailsWith<IllegalArgumentException> { LiveInnerTubeSuite.playbackStreamCases() }
        }
    }

    @Test
    fun playbackCaseDelayCannotBeConfiguredBelowTwentySeconds() {
        withSystemProperty("innerTubePlaybackCaseDelaySeconds", "1") {
            assertEquals(20_000L, LiveInnerTubeSuite.playbackCaseDelayMs())
        }
    }

    @Test
    fun playbackClientFilterIsDedicatedAndValidated() {
        withSystemProperty("innerTubePlaybackClientFilter", "VISIONOS_SABR,TVHTML5_SIMPLY_SABR") {
            assertEquals(
                setOf("VISIONOS_SABR", "TVHTML5_SIMPLY_SABR"),
                LiveInnerTubeSuite.playbackClientFilterIds(),
            )
        }
        withSystemProperty("innerTubePlaybackClientFilter", "NOT_A_CLIENT") {
            assertFailsWith<IllegalArgumentException> { LiveInnerTubeSuite.playbackClientFilterIds() }
        }
    }

    @Test
    fun playbackStreamFilterScopesRerunsWithoutChangingThreeUrlValidation() {
        withSystemProperty("innerTubePlaybackStreamOrdinalFilter", "1,3") {
            assertEquals(listOf(1, 3), LiveInnerTubeSuite.playbackStreamCases().map { it.ordinal })
        }
        withSystemProperty("innerTubePlaybackStreamOrdinalFilter", "4") {
            assertFailsWith<IllegalArgumentException> { LiveInnerTubeSuite.playbackStreamCases() }
        }
    }

    private fun withSystemProperty(
        name: String,
        value: String,
        block: () -> Unit,
    ) {
        val previous = System.getProperty(name)
        try {
            System.setProperty(name, value)
            block()
        } finally {
            if (previous == null) {
                System.clearProperty(name)
            } else {
                System.setProperty(name, previous)
            }
        }
    }
}
