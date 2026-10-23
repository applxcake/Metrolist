package com.metrolist.android

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.model.SongItem

/**
 * Full bottom space occupied by the floating mini player and the area below it.
 * It is drawn above the navigation host and does not affect [androidx.compose.material3.Scaffold] padding.
 */
val LocalMiniPlayerBottomInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/**
 * CompositionLocal indicating whether the player bottom sheet is expanded or expanding in fullscreen mode.
 */
val LocalPlayerExpanded: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * CompositionLocal for ListenTogetherManager
 */
val LocalListenTogetherManager: ProvidableCompositionLocal<ListenTogetherManager?> = compositionLocalOf { null }

/**
 * Controls whether settings icons should show their colored container backgrounds.
 * When false (default), icons are rendered without backgrounds (icon-only).
 */
val LocalShowIconContainer: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * Opens the add-to-playlist sheet. Must be provided by the app root; reading it outside the
 * provider is a programming error and fails loudly instead of silently dropping the action.
 */
val LocalPlaylistAdder: ProvidableCompositionLocal<(List<SongItem>) -> Unit> =
    compositionLocalOf { error("LocalPlaylistAdder was not provided") }
