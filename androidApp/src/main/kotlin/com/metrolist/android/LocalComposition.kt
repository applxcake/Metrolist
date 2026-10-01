package com.metrolist.android

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.listentogether.ListenTogetherManager

/**
 * Full bottom space occupied by the floating mini player and the area below it.
 * It is drawn above the navigation host and does not affect [androidx.compose.material3.Scaffold] padding.
 */
val LocalMiniPlayerBottomInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/**
 * CompositionLocal for ListenTogetherManager
 */
val LocalListenTogetherManager: ProvidableCompositionLocal<ListenTogetherManager?> = compositionLocalOf { null }

/**
 * Controls whether settings icons should show their colored container backgrounds.
 * When false (default), icons are rendered without backgrounds (icon-only).
 */
val LocalShowIconContainer: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
