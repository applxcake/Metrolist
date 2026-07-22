/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Haptic feedback utilities for consistent and appropriate tactile feedback
 */

package com.metrolist.android.utils

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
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
class HapticFeedbackManager(
    private val vibrator: Vibrator?,
) {
    private val isEnabled: Boolean
        get() = Settings.shared.enableHapticFeedback

    fun performHapticFeedback(type: HapticType) {
        if (!isEnabled) {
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

        val (timings, amplitudes) =
            when (type) {
                HapticType.LIGHT,
                HapticType.SELECTION,
                HapticType.VIRTUAL_KEY,
                HapticType.TEXT_HANDLE_MOVE,
                HapticType.KEYBOARD_RELEASE,
                -> longArrayOf(0L, 18L) to intArrayOf(0, 105)

                HapticType.MEDIUM,
                HapticType.KEYBOARD_TAP,
                HapticType.CONTEXT_CLICK,
                -> longArrayOf(0L, 16L, 10L, 20L) to intArrayOf(0, 120, 0, 155)

                HapticType.HEAVY,
                HapticType.LONG_PRESS,
                HapticType.SUCCESS,
                HapticType.WARNING,
                HapticType.ERROR,
                -> longArrayOf(0L, 20L, 12L, 28L) to intArrayOf(0, 180, 0, 220)
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrateWithEffect(activeVibrator, timings, amplitudes)
        } else {
            @Suppress("DEPRECATION")
            activeVibrator.vibrate(timings, -1)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun vibrateWithEffect(
        vibrator: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
    ) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
            vibrator.vibrate(effect, attributes)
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

    return vibrator
}
