package com.metrolist.android

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.listentogether.ListenTogetherManager

val LocalMiniPlayerBottomInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

val LocalListenTogetherManager: ProvidableCompositionLocal<ListenTogetherManager?> = compositionLocalOf { null }

val LocalShowIconContainer: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

val LocalIsTv: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope: ProvidableCompositionLocal<SharedTransitionScope?> = compositionLocalOf { null }
