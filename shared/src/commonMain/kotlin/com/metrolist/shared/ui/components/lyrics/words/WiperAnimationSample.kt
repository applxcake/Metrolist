package com.metrolist.shared.ui.components.lyrics.words

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

internal data class WiperAnimationSample(
    val syllableIndex: Int,
    val positionMs: Long,
    val elapsedMs: Long,
)

internal fun Flow<WiperAnimationSample>.wiperAnimationStarts(playbackSpeed: Float): Flow<WiperAnimationSample> =
    distinctUntilChanged { previous, current ->
        // Compare with the last tween start so small clock corrections cannot accumulate unnoticed.
        val expectedDeltaMs = (current.elapsedMs - previous.elapsedMs) * playbackSpeed.toDouble()
        previous.syllableIndex == current.syllableIndex &&
            abs((current.positionMs - previous.positionMs) - expectedDeltaMs) <= 100.0
    }
