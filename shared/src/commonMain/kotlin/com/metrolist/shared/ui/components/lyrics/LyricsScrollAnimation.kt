package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.time.TimeSource

internal val LyPlusScrollEasing = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)

internal const val LYRICS_SCROLL_LOCK_MS = 400L
internal const val LYRICS_FORCED_SCROLL_MS = 500
internal const val LYRICS_FAR_JUMP_VIEWPORTS = 2f

private const val MAX_STAGGER_STEPS = 12
private const val STAGGER_WINDOW_MS = 150f
private const val SUPPRESS_TAIL_MS = 250L
private const val DEFAULT_FLIP_DURATION_MS = 400L
private const val MIN_FLIP_DISTANCE_PX = 0.5f
private const val SHIFT_RING = 32

internal class LyPlusSpring(
    private val peakMs: Float,
    zeta: Float = 0.78f,
    settleRatio: Float = 1.5f,
) {
    private val tailMs = peakMs * settleRatio
    private val peakValue: Float
    val totalMs: Float = peakMs + tailMs

    init {
        val peakS = peakMs / 1000.0
        val omegaD = PI / peakS
        val omega0 = omegaD / sqrt(1.0 - zeta * zeta)
        val decayRate = zeta * omega0
        peakValue = (1.0 + exp(-decayRate * peakS)).toFloat()
    }

    fun value(tMs: Float): Float =
        when {
            tMs <= 0f -> {
                0f
            }

            tMs >= totalMs -> {
                1f
            }

            tMs < peakMs -> {
                peakValue * LyPlusScrollEasing.transform(tMs / peakMs)
            }

            else -> {
                val u = (tMs - peakMs) / tailMs
                1f + (peakValue - 1f) * 0.5f * (1f + cos(PI.toFloat() * u))
            }
        }
}

internal class LyricsScrollStagger(
    private val scrollingDown: Boolean,
    private val referenceIndex: Int,
    val durationMs: Long,
    val delayIncrementMs: Float,
    private val linesBefore: IntArray,
) {
    fun steps(index: Int): Int {
        val last = linesBefore.size - 1
        val steps =
            if (scrollingDown) {
                if (index <= referenceIndex) {
                    0
                } else {
                    linesBefore[index.coerceAtMost(last)] - linesBefore[referenceIndex.coerceIn(0, last)]
                }
            } else {
                if (index >= referenceIndex) {
                    0
                } else {
                    linesBefore[(referenceIndex + 1).coerceAtMost(last)] - linesBefore[(index + 1).coerceAtMost(last)]
                }
            }
        return steps.coerceIn(0, MAX_STAGGER_STEPS)
    }
}

internal class LyricsItemFlip {
    var lastTop = Float.NaN
    var seenShiftSeq = 0L
    private var startOffset = 0f
    private var startMs = 0f
    private var delayMs = 0f
    private var endMs = 0f
    private var spring: LyPlusSpring? = null

    fun translation(nowMs: Float): Float {
        val sp = spring ?: return 0f
        if (nowMs >= endMs) return 0f
        return startOffset * (1f - sp.value(nowMs - startMs - delayMs))
    }

    fun reset(top: Float) {
        lastTop = top
        spring = null
        startOffset = 0f
    }

    fun begin(
        offset: Float,
        nowMs: Float,
        delayMs: Float,
        spring: LyPlusSpring,
    ): Float {
        startOffset = offset
        startMs = nowMs
        this.delayMs = delayMs
        this.spring = spring
        endMs = nowMs + delayMs + spring.totalMs
        return endMs
    }
}

internal fun buildLinesBefore(processedItems: List<LyricsListItem>): IntArray {
    val out = IntArray(processedItems.size + 1)
    for (i in processedItems.indices) {
        out[i + 1] = out[i] + if (processedItems[i] is LyricsListItem.Line) 1 else 0
    }
    return out
}

@Stable
internal class LyricsScrollShifter {
    private val origin = TimeSource.Monotonic.markNow()
    private var tick by mutableLongStateOf(0L)
    private var active by mutableStateOf(false)
    private var activeUntilMs = 0f
    private var suppressedUntilMs = 0f
    private var stagger: LyricsScrollStagger? = null
    private var staggerUntilMs = 0f
    private var lastDurationMs = DEFAULT_FLIP_DURATION_MS

    val scrollDurationMs: Long get() = lastDurationMs

    private val shiftIndex = IntArray(SHIFT_RING)
    private val shiftDelta = FloatArray(SHIFT_RING)
    private val shiftSeqs = LongArray(SHIFT_RING)
    private var shiftSeq = 0L

    private fun nowMs(): Float = origin.elapsedNow().inWholeNanoseconds / 1_000_000f

    fun translationFor(flip: LyricsItemFlip): Float {
        if (tick < 0L) return 0f
        return flip.translation(nowMs())
    }

    fun arm(stagger: LyricsScrollStagger) {
        this.stagger = stagger
        lastDurationMs = stagger.durationMs
        staggerUntilMs = nowMs() + STAGGER_WINDOW_MS
    }

    fun recordLayoutShift(
        index: Int,
        delta: Float,
    ) {
        if (abs(delta) < MIN_FLIP_DISTANCE_PX) return
        val seq = ++shiftSeq
        val slot = (seq % SHIFT_RING).toInt()
        shiftIndex[slot] = index
        shiftDelta[slot] = delta
        shiftSeqs[slot] = seq
    }

    private fun consumeLayoutShift(
        flip: LyricsItemFlip,
        index: Int,
    ): Float {
        var sum = 0f
        for (i in 0 until SHIFT_RING) {
            if (shiftSeqs[i] > flip.seenShiftSeq && shiftIndex[i] < index) sum += shiftDelta[i]
        }
        flip.seenShiftSeq = shiftSeq
        return sum
    }

    fun onPlacedWhileScrolling(
        flip: LyricsItemFlip,
        index: Int,
        top: Float,
    ) {
        val now = nowMs()
        val last = flip.lastTop
        flip.lastTop = top
        val shift = consumeLayoutShift(flip, index)
        if (last.isNaN() || abs(shift) < MIN_FLIP_DISTANCE_PX) return
        val from = top - shift + flip.translation(now)
        val end = flip.begin(from - top, now, 0f, LyPlusSpring(lastDurationMs.coerceAtLeast(1L).toFloat()))
        if (end > activeUntilMs) activeUntilMs = end
        active = true
        tick++
    }

    fun suppress(forMs: Long) {
        suppressedUntilMs = nowMs() + forMs + SUPPRESS_TAIL_MS
        stagger = null
    }

    fun onPlaced(
        flip: LyricsItemFlip,
        index: Int,
        top: Float,
        enabled: Boolean,
    ) {
        val now = nowMs()
        if (!enabled || now < suppressedUntilMs) {
            flip.reset(top)
            return
        }
        val last = flip.lastTop
        flip.lastTop = top
        if (last.isNaN() || abs(last - top) < MIN_FLIP_DISTANCE_PX) return

        val from = last + flip.translation(now)
        val armed = stagger?.takeIf { now < staggerUntilMs }
        val durationMs = armed?.durationMs ?: lastDurationMs
        val delayMs = if (armed != null) armed.steps(index) * armed.delayIncrementMs else 0f
        val end = flip.begin(from - top, now, delayMs, LyPlusSpring(durationMs.coerceAtLeast(1L).toFloat()))
        if (end > activeUntilMs) activeUntilMs = end
        active = true
        tick++
    }

    suspend fun runClock() {
        snapshotFlow { active }.collectLatest { on ->
            if (!on) return@collectLatest
            while (nowMs() < activeUntilMs) {
                withFrameNanos { }
                tick++
            }
            active = false
        }
    }
}

@Composable
internal fun Modifier.lyricsInnerFlip(
    shifter: LyricsScrollShifter?,
    index: Int,
    enabled: Boolean,
): Modifier {
    if (shifter == null) return this
    val flip = remember { LyricsItemFlip() }
    return this
        .onPlaced { shifter.onPlaced(flip, index, it.positionInParent().y, enabled) }
        .graphicsLayer { translationY = if (enabled) shifter.translationFor(flip) else 0f }
}
