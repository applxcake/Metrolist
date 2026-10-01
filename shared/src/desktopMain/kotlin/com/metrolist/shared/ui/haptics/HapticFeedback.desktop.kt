package com.metrolist.shared.ui.haptics

import androidx.compose.runtime.Composable

private val noHaptics = HapticFeedbackManager { }

@Composable
actual fun rememberHapticManager(): HapticFeedbackManager = noHaptics
