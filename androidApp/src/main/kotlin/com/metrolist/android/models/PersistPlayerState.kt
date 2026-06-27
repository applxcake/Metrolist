/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.models

import com.metrolist.shared.model.SongItem
import kotlinx.serialization.Serializable

@Serializable
data class PersistPlayerState(
    val playWhenReady: Boolean,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
    val volume: Float,
    val currentPosition: Long,
    val currentMediaItemIndex: Int,
    val playbackState: Int,
    val queueTitle: String? = null,
    val queueSongs: List<SongItem> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
) : java.io.Serializable
