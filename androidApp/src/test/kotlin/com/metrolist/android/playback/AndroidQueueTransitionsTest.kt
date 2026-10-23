package com.metrolist.android.playback

import com.metrolist.android.playback.automix.AutomixCoordinator
import com.metrolist.android.playback.automix.TrackTransitionMetadata
import com.metrolist.android.playback.automix.TransitionTier
import com.metrolist.shared.playback.automix.BeatAnalysis
import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidQueueTransitionsTest {
    @Test
    fun beatmixTierSelectedForCompatibleBpmAndLateVocals() {
        // Track A (120 BPM) and Track B (124 BPM, firstLyricMs = 12000L)
        val trackerA = BeatAnalysis(bpm = 120f, confidence = 0.85f, firstDownbeatOffsetMs = 0L)
        val trackerB = BeatAnalysis(bpm = 124f, confidence = 0.82f, firstDownbeatOffsetMs = 150L)
        val metadataB = TrackTransitionMetadata(firstLyricTimestampMs = 12000L)

        val plan = AutomixCoordinator.planTransition(trackerA, trackerB, metadataB)

        assertEquals(TransitionTier.BEATMIX, plan.tier)
        // 120 / 124 = 0.96774...
        assertEquals(0.9677f, plan.tempoRatio, 0.001f)
    }

    @Test
    fun dropCutTierSelectedForColdStartVocals() {
        // Track B with firstLyricMs = 1200L (cold vocal start <= 3000ms)
        val trackerA = BeatAnalysis(bpm = 120f, confidence = 0.90f, firstDownbeatOffsetMs = 0L)
        val trackerB = BeatAnalysis(bpm = 120f, confidence = 0.90f, firstDownbeatOffsetMs = 0L)
        val metadataB = TrackTransitionMetadata(firstLyricTimestampMs = 1200L)

        val plan = AutomixCoordinator.planTransition(trackerA, trackerB, metadataB)

        assertEquals(TransitionTier.DROP_CUT, plan.tier)
        // No tempo adjustments applied for drop cut
        assertEquals(1.0f, plan.tempoRatio, 0.0001f)
    }

    @Test
    fun smartTruncationSelectedForLargeTempoJumpsOrLowConfidence() {
        // Track A (80 BPM) and Track B (140 BPM) -> tempo jump = 60/80 = 75% > 6%
        val trackerA = BeatAnalysis(bpm = 80f, confidence = 0.90f, firstDownbeatOffsetMs = 0L)
        val trackerB = BeatAnalysis(bpm = 140f, confidence = 0.85f, firstDownbeatOffsetMs = 0L)
        val metadataB = TrackTransitionMetadata(firstLyricTimestampMs = 15000L)

        val plan = AutomixCoordinator.planTransition(trackerA, trackerB, metadataB)

        assertEquals(TransitionTier.SMART_TRUNCATION, plan.tier)
        assertEquals(1.0f, plan.tempoRatio, 0.0001f)
    }

    @Test
    fun smartTruncationSelectedForLowConfidence() {
        val trackerA = BeatAnalysis(bpm = 120f, confidence = 0.20f, firstDownbeatOffsetMs = 0L)
        val trackerB = BeatAnalysis(bpm = 122f, confidence = 0.25f, firstDownbeatOffsetMs = 0L)
        val metadataB = TrackTransitionMetadata(firstLyricTimestampMs = 15000L)

        val tier = AutomixCoordinator.evaluateTransitionTier(trackerA, trackerB, metadataB.firstLyricTimestampMs)
        assertEquals(TransitionTier.SMART_TRUNCATION, tier)
    }

    @Test
    fun extractFirstLyricTimestampMsParsesLrcLinesCorrectly() {
        val lrc =
            """
            [ti:Song Title]
            [ar:Artist]
            [offset:0]
            [00:02.45]Hello world
            [00:05.10]Second line
            """.trimIndent()
        val timestamp = extractFirstLyricTimestampMs(lrc)
        assertEquals(2450L, timestamp)
    }

    @Test
    fun extractFirstLyricTimestampMsReturnsNullForBlankLyrics() {
        assertEquals(null, extractFirstLyricTimestampMs(null))
        assertEquals(null, extractFirstLyricTimestampMs(""))
        assertEquals(null, extractFirstLyricTimestampMs("[ti:Metadata Only]"))
    }
}
