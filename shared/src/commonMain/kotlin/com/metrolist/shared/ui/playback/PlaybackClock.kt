package com.metrolist.shared.ui.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** A display clock in milliseconds, emitting only when the displayed second changes. */
fun Flow<Long>.wholeSecondPosition(): Flow<Long> = map { it / 1_000L * 1_000L }.distinctUntilChanged()

data class PlaybackListState(
    val currentSongId: String?,
    val isPlaying: Boolean,
)

fun PlaybackUiState.listState(): PlaybackListState = PlaybackListState(currentSong?.id, isPlaying)

fun Flow<PlaybackUiState>.listStates(): Flow<PlaybackListState> = map { it.listState() }.distinctUntilChanged()
