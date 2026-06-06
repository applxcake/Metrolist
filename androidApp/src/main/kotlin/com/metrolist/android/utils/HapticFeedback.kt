/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Haptic feedback utilities for consistent and appropriate tactile feedback
 */

package com.metrolist.android.utils

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.settings.Settings
import timber.log.Timber

private const val HAPTICS_TAG = "Haptics"

enum class HapticType {
    LIGHT,
    MEDIUM,
    HEAVY,
    SELECTION,
    SUCCESS,
    WARNING,
    ERROR,
    TEXT_HANDLE_MOVE,
    VIRTUAL_KEY,
    KEYBOARD_TAP,
    LONG_PRESS,
    CONTEXT_CLICK,
    KEYBOARD_RELEASE,
}

/**
 * Android-native haptic feedback manager.
 *
 * Uses the platform vibrator directly because view haptic constants can be too
 * subtle or ignored entirely on some Android devices.
 */
class HapticFeedbackManager constructor(
    private val vibrator: Vibrator?,
) {
    companion object {
        private val hapticAudioAttributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
    }


    private val isEnabled: Boolean
        get() = Settings.shared.enableHapticFeedback

    fun performHapticFeedback(type: HapticType) {
        if (!isEnabled) {
            Timber.tag(HAPTICS_TAG).d("Skipped haptic type=%s because app setting is disabled", type)
            return
        }

        val activeVibrator = vibrator
        if (activeVibrator == null) {
            Timber.tag(HAPTICS_TAG).w("Skipped haptic type=%s because vibrator service is unavailable", type)
            return
        }

        if (!activeVibrator.hasVibrator()) {
            Timber.tag(HAPTICS_TAG).w("Skipped haptic type=%s because device reports no vibrator", type)
            return
        }

        val effect = when (type) {
            HapticType.LIGHT,
            HapticType.SELECTION,
            HapticType.VIRTUAL_KEY,
            HapticType.TEXT_HANDLE_MOVE,
            HapticType.KEYBOARD_RELEASE,
            -> createWaveformEffect(timings = longArrayOf(0L, 18L), amplitudes = intArrayOf(0, 105))

            HapticType.MEDIUM,
            HapticType.KEYBOARD_TAP,
            HapticType.CONTEXT_CLICK,
            -> createWaveformEffect(timings = longArrayOf(0L, 16L, 10L, 20L), amplitudes = intArrayOf(0, 120, 0, 155))

            HapticType.HEAVY,
            HapticType.LONG_PRESS,
            HapticType.SUCCESS,
            HapticType.WARNING,
            HapticType.ERROR,
            -> createWaveformEffect(timings = longArrayOf(0L, 20L, 12L, 28L), amplitudes = intArrayOf(0, 180, 0, 220))
        }

        vibrate(activeVibrator, effect, type)
    }

    private fun createWaveformEffect(
        timings: LongArray,
        amplitudes: IntArray,
    ): VibrationEffect = VibrationEffect.createWaveform(timings, amplitudes, -1)

    private fun vibrate(
        vibrator: Vibrator,
        effect: VibrationEffect,
        type: HapticType,
    ) {
        Timber.tag(HAPTICS_TAG).d(
            "Dispatching haptic type=%s hasVibrator=%s sdk=%d",
            type,
            vibrator.hasVibrator(),
            Build.VERSION.SDK_INT,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, hapticAudioAttributes)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect)
        }
    }
}

@Composable
fun rememberHapticManager(): HapticFeedbackManager {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = context.findVibrator()
        Timber.tag(HAPTICS_TAG).d(
            "Creating haptic manager enabled=%s vibratorPresent=%s hasVibrator=%s sdk=%d",
            Settings.shared.enableHapticFeedback,
            vibrator != null,
            vibrator?.hasVibrator() == true,
            Build.VERSION.SDK_INT,
        )
        HapticFeedbackManager(vibrator)
    }
}

private fun Context.findVibrator(): Vibrator? {
    val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    Timber.tag(HAPTICS_TAG).d(
        "findVibrator result present=%s hasVibrator=%s sdk=%d",
        vibrator != null,
        vibrator?.hasVibrator() == true,
        Build.VERSION.SDK_INT,
    )

    return vibrator
}
