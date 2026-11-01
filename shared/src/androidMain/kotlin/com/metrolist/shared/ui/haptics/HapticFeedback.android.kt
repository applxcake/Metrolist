package com.metrolist.shared.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger

private const val HAPTICS_TAG = "Haptics"

/**
 * Android-native haptic feedback manager.
 *
 * Uses the platform vibrator directly because view haptic constants can be too
 * subtle or ignored entirely on some Android devices.
 */
private class AndroidHapticFeedbackManager(
    private val vibrator: Vibrator?,
) : HapticFeedbackManager {
    private val isEnabled: Boolean
        get() = Settings.shared.enableHapticFeedback

    override fun performHapticFeedback(type: HapticType) {
        if (!isEnabled) {
            return
        }

        val activeVibrator = vibrator
        if (activeVibrator == null) {
            Logger.w(HAPTICS_TAG, "Skipped haptic type=$type because vibrator service is unavailable")
            return
        }

        if (!activeVibrator.hasVibrator()) {
            Logger.w(HAPTICS_TAG, "Skipped haptic type=$type because device reports no vibrator")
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

        vibrateWithEffect(activeVibrator, timings, amplitudes)
    }

    private fun vibrateWithEffect(
        vibrator: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // Amplitude control arrived in Android 8, so older devices only get the timing pattern.
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, -1)
            return
        }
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
actual fun rememberHapticManager(): HapticFeedbackManager {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = context.findVibrator()
        AndroidHapticFeedbackManager(vibrator)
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
