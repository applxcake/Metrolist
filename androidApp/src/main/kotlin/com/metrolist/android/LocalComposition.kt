package com.metrolist.android

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.shared.db.MusicDatabase

/**
 * CompositionLocal for PlayerConnection
 */
val LocalPlayerConnection: ProvidableCompositionLocal<PlayerConnection?> = compositionLocalOf { null }

/**
 * Extra space to reserve at the bottom of scrollable content when the floating mini player is visible
 * (it is drawn above the navigation host and does not affect [androidx.compose.material3.Scaffold] padding).
 */
val LocalMiniPlayerBottomInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/**
 * CompositionLocal for Database
 * TODO: Implement database in KMP base
 */
val LocalDatabase: ProvidableCompositionLocal<MusicDatabase?> = compositionLocalOf { null }

/**
 * CompositionLocal for DownloadUtil
 * TODO: Implement download util in KMP base
 */
val LocalDownloadUtil: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for ListenTogetherManager
 * TODO: Implement Listen Together in KMP base
 */
val LocalListenTogetherManager: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for PlayerAwareWindowInsets
 * TODO: Implement window insets handling
 */
val LocalPlayerAwareWindowInsets: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for BottomSheetPageState
 * TODO: Implement bottom sheet state
 */
val LocalBottomSheetPageState: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }

/**
 * CompositionLocal for MenuState
 * TODO: Implement menu state
 */
val LocalMenuState: ProvidableCompositionLocal<Any?> = compositionLocalOf { null }
