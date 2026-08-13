package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

internal data class PlaybackErrorContext(
    val stage: String,
    val videoId: String? = null,
    val clientName: String? = null,
    val profileId: String? = null,
    val responseCode: Int? = null,
    val playerErrorCode: Int? = null,
    val queueIndex: Int? = null,
    val queueSize: Int? = null,
    val recovered: Boolean? = null,
    val song: SongItem? = null,
    val resource: PlaybackResource? = null,
)

internal object PlaybackSnackbarEvents {
    private val _messages = Channel<String>(capacity = Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun emit(message: String) {
        _messages.trySend(message)
    }
}
