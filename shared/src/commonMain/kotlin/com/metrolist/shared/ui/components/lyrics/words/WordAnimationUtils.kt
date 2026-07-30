package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.MotionDurationScale
import com.metrolist.shared.model.WordTimestamp

internal object FixedMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float get() = 1f
}

internal class LyricAnimationState {
    val globalX = Animatable(0f)
    val colorState = Animatable(0f)
    val simpleState = Animatable(0f)
    val elevations = mutableMapOf<Long, Animatable<Float, AnimationVector1D>>()
    val growAnimations = mutableMapOf<Int, Animatable<Float, AnimationVector1D>>()
    var isFirstRun = true

    fun elevationFor(key: Long): Animatable<Float, AnimationVector1D> = elevations.getOrPut(key) { Animatable(0f) }

    fun growAnimFor(index: Int): Animatable<Float, AnimationVector1D> = growAnimations.getOrPut(index) { Animatable(0f) }
}

internal fun packElevationKey(
    isHeavy: Boolean,
    value: Long,
): Long = (value shl 1) or (if (isHeavy) 1L else 0L)

internal class VisualCluster(
    val start: Int,
    val end: Int,
    var lineIdx: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var width: Float = 0f,
    var isHeavy: Boolean = false,
    var disableScale: Boolean = false,
    var isRtl: Boolean = false,
    var isJoiningScript: Boolean = false,
    var wordStartMs: Long = 0L,
    var wordEndMs: Long = 0L,
    var intensity: Float = 0f,
    var normX: Float = 0f,
    var sharedElevationCenter: Float = -1f,
    val subLayout: TextLayoutResult,
    var charMaxScale: Float = 1.0f,
    var charShadowIntensity: Float = 0f,
    var charTranslateYPeak: Float = 0f,
    var charDelayMs: Long = 0L,
    var syllableIndex: Int = -1,
)

internal class ClusterMeta(
    val start: Int,
    val end: Int,
    val lineIdx: Int,
    val x: Float,
    val y: Float,
    val width: Float,
) {
    var isHeavy: Boolean = false
    var disableScale: Boolean = false
    var isRtl: Boolean = false
    var isJoiningScript: Boolean = false
    var wordStartMs: Long = 0L
    var wordEndMs: Long = 0L
    var intensity: Float = 0f
    var normX: Float = 0f
    var charDelayMs: Long = 0L
    var charMaxScale: Float = 1.0f
    var charShadowIntensity: Float = 0f
    var charTranslateYPeak: Float = 0f
    var sharedElevationCenter: Float = -1f
}

internal class AlignedSyllable(
    val syllable: WordTimestamp,
    val startOffset: Int,
    val endOffset: Int,
)

internal class ReconstructedWord(
    val startIndex: Int,
    val endIndex: Int,
    val wordStartTimeMs: Long,
    val wordEndTimeMs: Long,
    val wordLen: Int,
    val syllables: List<AlignedSyllable>,
)

internal fun Char.Companion.toCodePoint(
    high: Char,
    low: Char,
): Int = ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000

internal fun String.codePointAt(index: Int): Int {
    if (index >= length) return 0
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) {
            return Char.toCodePoint(high, low)
        }
    }
    return high.code
}

internal fun isCJK(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF ||
            cp in 0x3040..0x309F || cp in 0x30A0..0x30FF || cp in 0xAC00..0xD7AF
        ) {
            return true
        }
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
    }
    return false
}

internal fun isArabic(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x0600..0x06FF || cp in 0x0750..0x077F || cp in 0x08A0..0x08FF || cp in 0xFB50..0xFDFF || cp in 0xFE70..0xFEFF) {
            return true
        }
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
    }
    return false
}

internal fun isJoiningScript(text: String): Boolean = isArabic(text)

internal fun containsJoiningScript(text: String): Boolean = isJoiningScript(text)

internal fun Char.isBidiOrInvisible(): Boolean =
    when (this) {
        '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u2066', '\u2067', '\u2068', '\u2069', '\uFEFF',
        -> true

        else -> false
    }

internal fun String.stripBidiControls(): String = filterNot { it.isBidiOrInvisible() }

internal fun isRtlText(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x0590..0x08FF || cp in 0xFB1D..0xFDFF || cp in 0xFE70..0xFEFF) {
            return true
        }
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
    }
    return false
}

internal fun accelerateDecelerateInterpolation(input: Float): Float = (kotlin.math.cos((input + 1f) * kotlin.math.PI) / 2f + 0.5f).toFloat()

internal fun DrawScope.drawWipeText(
    vc: VisualCluster,
    topLeft: Offset,
    cdDrawX: Float,
    isRtlLine: Boolean,
    lineLeft: Float,
    lineRight: Float,
    lineStart: Float,
    lineWidth: Float,
    activeSylIdx: Int,
    activeLineIdx: Int,
    curGX: Float,
    isActiveSylLastOfLine: Boolean,
    activeSylProgress: Float,
    gradientWidth: Float,
    pastBrush: Brush,
    unlitBrush: Brush,
    litColor: Color,
    unlitColor: Color,
    shadow: Shadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f),
) {
    val halfGradientWidth = gradientWidth / 2f
    val localStart = if (isRtlLine) lineRight - (vc.x + vc.width) else vc.x - lineLeft
    val localEnd = localStart + vc.width

    val isPartOfActiveSyl = vc.syllableIndex != -1 && vc.syllableIndex == activeSylIdx
    val effectiveLineIdx = if (isPartOfActiveSyl) vc.lineIdx else activeLineIdx

    val rawLocalX = curGX - lineStart
    val brushShift =
        if (vc.lineIdx == effectiveLineIdx && isActiveSylLastOfLine) {
            activeSylProgress * halfGradientWidth
        } else {
            0f
        }

    val localX =
        when {
            isPartOfActiveSyl -> rawLocalX + brushShift
            vc.lineIdx < activeLineIdx -> lineWidth + gradientWidth * 2f
            vc.lineIdx > activeLineIdx -> -gradientWidth * 2f
            else -> rawLocalX + brushShift
        }

    if (localX >= localEnd + halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = pastBrush, shadow = shadow)
    } else if (localX <= 0f || localX <= localStart - halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = shadow)
    } else {
        val translate = if (isRtlLine) lineRight - localX else lineLeft + localX
        val bandStart: Float
        val bandEnd: Float
        if (localX < halfGradientWidth) {
            val growProgress = (localX / halfGradientWidth).coerceIn(0f, 1f)
            val growWidth = maxOf(0.1f, gradientWidth * growProgress)
            if (isRtlLine) {
                bandStart = lineRight - growWidth
                bandEnd = lineRight
            } else {
                bandStart = lineLeft
                bandEnd = lineLeft + growWidth
            }
        } else {
            bandStart = translate - halfGradientWidth
            bandEnd = translate + halfGradientWidth
        }

        val brush =
            if (isRtlLine) {
                Brush.linearGradient(
                    0.0f to litColor,
                    0.1f to litColor,
                    0.9f to unlitColor,
                    1.0f to unlitColor,
                    start = Offset(bandEnd - cdDrawX, 0f),
                    end = Offset(bandStart - cdDrawX, 0f),
                )
            } else {
                Brush.linearGradient(
                    0.0f to litColor,
                    0.1f to litColor,
                    0.9f to unlitColor,
                    1.0f to unlitColor,
                    start = Offset(bandStart - cdDrawX, 0f),
                    end = Offset(bandEnd - cdDrawX, 0f),
                )
            }
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = shadow)
    }
}
