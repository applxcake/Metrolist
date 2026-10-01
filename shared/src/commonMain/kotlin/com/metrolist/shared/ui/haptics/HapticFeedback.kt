package com.metrolist.shared.ui.haptics

import androidx.compose.runtime.Composable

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

fun interface HapticFeedbackManager {
    fun performHapticFeedback(type: HapticType)
}

@Composable
expect fun rememberHapticManager(): HapticFeedbackManager
