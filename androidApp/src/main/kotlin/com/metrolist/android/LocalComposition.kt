package com.metrolist.android

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.component.BottomSheetPageState
import com.metrolist.android.ui.component.MenuState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.android.listentogether.AndroidListenTogetherManager

/**
 * CompositionLocal for PlayerConnection
 */
val LocalPlayerConnection: ProvidableCompositionLocal<PlayerConnection?> = compositionLocalOf { null }

/**
 * Full bottom space occupied by the floating mini player and the area below it.
 * It is drawn above the navigation host and does not affect [androidx.compose.material3.Scaffold] padding.
 */
val LocalMiniPlayerBottomInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/**
 * CompositionLocal for Database
 */
val LocalDatabase: ProvidableCompositionLocal<MusicDatabase?> = compositionLocalOf { null }

/**
 * CompositionLocal for DownloadUtil
 */
val LocalDownloadUtil: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for ListenTogetherManager
 */
val LocalListenTogetherManager: ProvidableCompositionLocal<AndroidListenTogetherManager?> = compositionLocalOf { null }

/**
 * CompositionLocal for PlayerAwareWindowInsets
 */
val LocalPlayerAwareWindowInsets: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for BottomSheetPageState
 */
val LocalBottomSheetPageState: ProvidableCompositionLocal<BottomSheetPageState?> = compositionLocalOf { null }

/**
 * CompositionLocal for MenuState
 */
val LocalMenuState: ProvidableCompositionLocal<MenuState?> = compositionLocalOf { null }

/**
 * Controls whether settings icons should show their colored container backgrounds.
 * When false (default), icons are rendered without backgrounds (icon-only).
 */
val LocalShowIconContainer: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** Whether the current device should use Android TV focus and input behavior. */
val LocalIsTv: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * Shared transition scope used to morph the profile avatar between the top app bar and the side menu.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope: ProvidableCompositionLocal<SharedTransitionScope?> = compositionLocalOf { null }

/** AnimatedVisibilityScope for the side menu (visible while the side menu is open). */
val LocalSideMenuVisibilityScope: ProvidableCompositionLocal<AnimatedVisibilityScope?> = compositionLocalOf { null }
