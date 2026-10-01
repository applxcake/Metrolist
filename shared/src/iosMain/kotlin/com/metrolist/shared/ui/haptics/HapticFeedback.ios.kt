package com.metrolist.shared.ui.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.metrolist.shared.settings.Settings

@Composable
actual fun rememberHapticManager(): HapticFeedbackManager {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) {
        HapticFeedbackManager { type ->
            if (!Settings.shared.enableHapticFeedback) return@HapticFeedbackManager
            haptics.performHapticFeedback(
                when (type) {
                    HapticType.HEAVY, HapticType.LONG_PRESS, HapticType.SUCCESS, HapticType.WARNING, HapticType.ERROR -> {
                        HapticFeedbackType.LongPress
                    }

                    else -> {
                        HapticFeedbackType.TextHandleMove
                    }
                },
            )
        }
    }
}
