package com.metrolist.shared.utils

import kotlin.math.absoluteValue
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

fun formatPlaybackSpeed(speed: Float): String = formatPlaybackSpeed(speed.toDouble())

fun formatPlaybackSpeed(speed: Double): String = speed.formatFixed(2)

fun formatPlaybackPitch(semitones: Int): String =
    when {
        semitones > 0 -> "+$semitones"
        else -> semitones.toString()
    }

fun playbackPitchToSemitones(pitch: Float): Int = (12 * log2(pitch.coerceIn(0.5f, 2f))).roundToInt().coerceIn(-12, 12)

fun semitonesToPlaybackPitch(semitones: Int): Float = 2f.pow(semitones.coerceIn(-12, 12) / 12f)

fun formatLoudness(loudness: Float): String = formatLoudness(loudness.toDouble())

fun formatLoudness(loudness: Double): String = loudness.formatFixed(2)

fun formatFileSize(bytes: Long): String {
    if (bytes < 0) return "-${formatFileSize(-bytes)}"
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes.toDouble() / 1024.0).format(1)} KB"
        bytes < 1024L * 1024 * 1024 -> "${(bytes.toDouble() / (1024.0 * 1024.0)).format(1)} MB"
        bytes < 1024L * 1024 * 1024 * 1024 -> "${(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).format(1)} GB"
        else -> "${(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0 * 1024.0)).format(1)} TB"
    }
}

private fun Double.formatFixed(digits: Int): String {
    if (!isFinite()) return toString()
    if (digits <= 0) return roundToLong().toString()
    val factor = (1..digits).fold(1L) { acc, _ -> acc * 10L }
    val scaled = (this * factor).roundToLong()
    val absolute = scaled.absoluteValue
    return buildString {
        if (scaled < 0) append('-')
        append(absolute / factor)
        append(localeDecimalSeparator())
        append((absolute % factor).toString().padStart(digits, '0'))
    }
}

private val MONTHLY_LISTENERS_NUMBER_REGEX = Regex("^[0-9]+(?:[\\s.,][0-9]+)*")

private data class MonthlyListenersValue(
    val text: String,
)

fun monthlyListenersCount(raw: String?): String? = parseMonthlyListeners(raw)?.text

fun monthlyAudienceText(
    value: String?,
    audienceLabel: String,
): String? = monthlyListenersCount(value)?.let { "$it $audienceLabel" }

private fun parseMonthlyListeners(raw: String?): MonthlyListenersValue? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    val numberMatch = MONTHLY_LISTENERS_NUMBER_REGEX.find(text) ?: return null
    if (!numberMatch.value.any(Char::isDigit)) return null
    val numberEnd = numberMatch.range.last + 1
    val rest = text.substring(numberEnd)
    val letterIndex = rest.indexOfFirst { it.isLetter() }
    if (letterIndex < 0) return MonthlyListenersValue(numberMatch.value.trim())
    val unitEnd = letterIndex + rest.substring(letterIndex).takeWhile { it.isLetter() }.length
    return MonthlyListenersValue(text.substring(0, numberEnd + unitEnd).trim())
}

private fun Double.format(digits: Int): String {
    if (!isFinite()) return toString()
    if (digits <= 0) return roundToLong().toString()

    val factor = (1..digits).fold(1L) { acc, _ -> acc * 10L }
    val scaled = (this * factor).roundToLong()
    val whole = scaled / factor
    val fraction =
        (scaled % factor)
            .absoluteValue
            .toString()
            .padStart(digits, '0')
            .trimEnd('0')
    return if (fraction.isEmpty()) whole.toString() else "$whole${localeDecimalSeparator()}$fraction"
}
