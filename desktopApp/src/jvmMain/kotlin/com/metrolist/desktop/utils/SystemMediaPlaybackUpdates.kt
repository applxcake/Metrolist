package com.metrolist.desktop.utils

import dev.nucleusframework.media.control.MediaPlaybackState
import dev.nucleusframework.media.control.MediaPlaybackStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.sample

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
internal fun systemMediaPlaybackUpdates(
    changes: Flow<MediaPlaybackState>,
    positions: StateFlow<Long>,
    currentPositionMs: () -> Long,
): Flow<MediaPlaybackState> =
    changes.flatMapLatest { state ->
        flow {
            emit(state)
            val updates = if (state.status == MediaPlaybackStatus.PLAYING) positions.sample(1_000L) else positions.drop(1)
            updates.collect { emit(state.copy(positionMs = currentPositionMs())) }
        }
    }
