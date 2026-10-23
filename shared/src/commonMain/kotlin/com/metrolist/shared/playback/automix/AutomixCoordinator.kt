package com.metrolist.shared.playback.automix

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3-Tier transition classification:
 * - [BEATMIX]: Overlapped beat-synced crossfade with bass swap and frequency shelving.
 * - [DROP_CUT]: Direct cut aligned to a downbeat kick or vocal entry.
 * - [SMART_TRUNCATION]: Fade-out skipping dead air or silent intros/outros.
 */
enum class TransitionTier {
    BEATMIX,
    DROP_CUT,
    SMART_TRUNCATION,
}

/**
 * Transition metadata including lyrics timing.
 */
data class TrackTransitionMetadata(
    val firstLyricTimestampMs: Long? = null,
)

/**
 * Evaluated execution plan for a transition between two decks.
 */
data class TransitionPlan(
    val tier: TransitionTier,
    val tempoRatio: Float,
    val overlapDurationMs: Long,
)

/**
 * Orchestrates 3-tier transition strategy evaluation, tempo ratios,
 * and gain/filter curves.
 */
object AutomixCoordinator {
    const val MAX_BEATMATCH_TEMPO_DELTA = 0.10f // 10% max tempo delta
    const val MIN_BEAT_CONFIDENCE = 0.40f
    const val COLD_VOCAL_THRESHOLD_MS = 3000L
    const val DEFAULT_CROSSFADE_MS = 8000L

    /**
     * Resolves effective BPM alignment checking direct, half-time, and double-time.
     */
    fun effectiveBpmMatch(bpmA: Float, bpmB: Float): Pair<Float, Float> {
        if (bpmA <= 0f || bpmB <= 0f) return 1f to bpmB
        val directDelta = abs(bpmA - bpmB) / bpmA
        val doubleDelta = abs(bpmA - (bpmB * 2f)) / bpmA
        val halfDelta = abs(bpmA - (bpmB / 2f)) / bpmA

        return when {
            directDelta <= doubleDelta && directDelta <= halfDelta -> directDelta to bpmB
            doubleDelta <= halfDelta -> doubleDelta to (bpmB * 2f)
            else -> halfDelta to (bpmB / 2f)
        }
    }

    /**
     * Evaluates track compatibility to select the transition tier.
     */
    fun evaluateTransitionTier(
        trackerA: BeatAnalysis,
        trackerB: BeatAnalysis,
        firstLyricTimestampMs: Long?,
    ): TransitionTier {
        val firstLyricMs = firstLyricTimestampMs ?: Long.MAX_VALUE
        if (firstLyricMs <= COLD_VOCAL_THRESHOLD_MS) {
            return TransitionTier.DROP_CUT
        }

        val bpmA = trackerA.bpm
        val bpmB = trackerB.bpm
        val (bpmDelta, _) = effectiveBpmMatch(bpmA, bpmB)

        // Both tracks have detected beat grids
        if (trackerA.confidence >= MIN_BEAT_CONFIDENCE && trackerB.confidence >= MIN_BEAT_CONFIDENCE) {
            return if (bpmDelta <= MAX_BEATMATCH_TEMPO_DELTA) TransitionTier.BEATMIX else TransitionTier.SMART_TRUNCATION
        }

        // Track A has a strong rhythmic grid and Track B has an ungridded intro (no conflicting tempo)
        if (trackerA.confidence >= MIN_BEAT_CONFIDENCE && bpmA in 60f..180f && (trackerB.confidence < MIN_BEAT_CONFIDENCE || bpmDelta <= MAX_BEATMATCH_TEMPO_DELTA)) {
            return TransitionTier.BEATMIX
        }

        // Track B has a strong rhythmic grid and Track A is fading out
        if (trackerB.confidence >= MIN_BEAT_CONFIDENCE && bpmB in 60f..180f && trackerA.confidence < MIN_BEAT_CONFIDENCE) {
            return TransitionTier.BEATMIX
        }

        return TransitionTier.SMART_TRUNCATION
    }

    /**
     * Calculates the time-stretch ratio for Track B.
     */
    fun calculateTempoRatio(
        tier: TransitionTier,
        bpmA: Float,
        bpmB: Float,
    ): Float {
        if (tier != TransitionTier.BEATMIX || bpmA <= 0f || bpmB <= 0f) return 1.0f
        val (bpmDelta, effectiveTargetBpmB) = effectiveBpmMatch(bpmA, bpmB)
        if (bpmDelta > MAX_BEATMATCH_TEMPO_DELTA) return 1.0f
        return (bpmA / effectiveTargetBpmB).coerceIn(0.85f, 1.15f)
    }

    /**
     * Creates a complete transition plan for Track A and Track B.
     */
    fun planTransition(
        trackerA: BeatAnalysis,
        trackerB: BeatAnalysis,
        trackBMetadata: TrackTransitionMetadata,
        configuredDurationMs: Long = DEFAULT_CROSSFADE_MS,
    ): TransitionPlan {
        val tier = evaluateTransitionTier(trackerA, trackerB, trackBMetadata.firstLyricTimestampMs)
        val tempoRatio = calculateTempoRatio(tier, trackerA.bpm, trackerB.bpm)
        val overlapDurationMs =
            when (tier) {
                TransitionTier.BEATMIX -> {
                    val beatMs = if (trackerA.bpm > 0f) (60000f / trackerA.bpm) else 500f
                    // 4 bars = 16 beats, clamped between 4s and configured crossfade duration (at least 4s)
                    val maxDuration = configuredDurationMs.coerceAtLeast(4000L)
                    (beatMs * 16L).toLong().coerceIn(4000L, maxDuration)
                }

                TransitionTier.DROP_CUT -> {
                    5L
                }

                // 5ms Hann micro-fade
                TransitionTier.SMART_TRUNCATION -> {
                    configuredDurationMs.coerceIn(1000L, 15000L)
                }
            }
        return TransitionPlan(
            tier = tier,
            tempoRatio = tempoRatio,
            overlapDurationMs = overlapDurationMs,
        )
    }

    /**
     * Calculates equal-power gain curves:
     * GainA(t) = cos(PI/2 * t), GainB(t) = sin(PI/2 * t) for t in [0, 1].
     */
    fun calculateEqualPowerGains(progress: Float): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f)
        val gainA = cos(0.5 * PI * p).toFloat()
        val gainB = sin(0.5 * PI * p).toFloat()
        return gainA to gainB
    }

    /**
     * 5ms anti-click Hann micro-fade curve for Deck A drop cut.
     */
    fun calculateHannDropCutGain(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (0.5 * (1.0 + cos(PI * p))).toFloat()
    }

    /**
     * Detects the kick/bassline drop transient onset on mono PCM.
     * Scans for the largest positive low-frequency energy jump using a 50ms window.
     * Returns 0.0 if the first kick arrives within 1.5s (no usable intro).
     */
    fun detectKickTransient(
        monoPcm: ShortArray,
        sampleRate: Int = 11025,
        maxScanSec: Float = 15f,
    ): Float {
        val maxSamples = min(monoPcm.size, (sampleRate * maxScanSec).toInt())
        val winSize = (sampleRate * 0.050f).toInt()
        val numWins = maxSamples / winSize
        if (numWins < 4) return 0f

        val energies = FloatArray(numWins)
        for (w in 0 until numWins) {
            var sum = 0.0
            val start = w * winSize
            for (i in 0 until winSize) {
                val s = monoPcm[start + i] / 32768f
                sum += s * s
            }
            energies[w] = sqrt(sum / winSize).toFloat()
        }

        val lag = 2
        var maxJump = 0f
        var dropWin = -1
        for (w in lag until numWins) {
            var prior = 0f
            for (k in 1..lag) prior += energies[w - k]
            prior /= lag
            val jump = energies[w] - prior
            if (jump > maxJump && energies[w] > 0.004f) {
                maxJump = jump
                dropWin = w
            }
        }

        if (dropWin < 0) return 0f
        val dropSec = dropWin * 0.050f
        return if (dropSec > 1.5f) dropSec else 0f
    }
}
