package com.metrolist.shared.ui

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Whether the current device should use TV focus and input behavior. */
val LocalIsTv: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** Whether the app is currently displayed in picture-in-picture mode. */
val LocalIsInPipMode: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** Whether the expanded player currently hides the system bars; modal sheets opened above it keep them hidden. */
val LocalPlayerImmersiveMode: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
