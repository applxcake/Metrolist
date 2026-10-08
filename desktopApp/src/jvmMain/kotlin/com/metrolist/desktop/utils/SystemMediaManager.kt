/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.desktop.utils

import androidx.compose.runtime.snapshotFlow
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.utils.OsUtil
import dev.nucleusframework.media.control.MediaControlEvent
import dev.nucleusframework.media.control.MediaControlService
import dev.nucleusframework.media.control.MediaMetadata
import dev.nucleusframework.media.control.MediaPlaybackState
import dev.nucleusframework.media.control.MediaPlaybackStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

object SystemMediaManager {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val mutex = Mutex()
    private var observerJob: Job? = null
    private var initialized = false
    private const val APP_ID = "Metrolist.Desktop"

    fun initialize() {
        if (!(OsUtil.isWindows || OsUtil.isMac) || initialized) return
        if (!MediaControlService.isAvailable()) return
        initialized = true
        scope.launch {
            mutex.withLock { MediaControlService.configure() }
        }
        observerJob =
            scope.launch(Dispatchers.Main) {
                val statusFlow =
                    snapshotFlow { PlayerState.isPlaying }
                        .map { if (it) MediaPlaybackStatus.PLAYING else MediaPlaybackStatus.PAUSED }
                        .distinctUntilChanged()

                combine<MediaPlaybackStatus, Long, MediaPlaybackState>(statusFlow, PlayerState.playbackPosition) { status, position ->
                    MediaPlaybackState(status = status, positionMs = position)
                }.distinctUntilChanged()
                    .sample(250.milliseconds)
                    .collect { state ->
                        withContext(Dispatchers.IO) {
                            mutex.withLock { MediaControlService.setPlaybackState(state) }
                        }
                    }
            }

        scope.launch {
            mutex.withLock {
                MediaControlService.attach { event ->
                    scope.launch {
                        withContext(Dispatchers.Main) {
                            when (event) {
                                MediaControlEvent.Play -> {
                                    PlayerState.play()
                                }

                                MediaControlEvent.Pause -> {
                                    PlayerState.pause()
                                }

                                MediaControlEvent.Toggle -> {
                                    PlayerState.togglePlay()
                                }

                                MediaControlEvent.Next -> {
                                    PlayerState.skipNext()
                                }

                                MediaControlEvent.Previous -> {
                                    PlayerState.skipPrevious()
                                }

                                MediaControlEvent.Stop -> {
                                    PlayerState.stop()
                                }

                                is MediaControlEvent.SeekBy -> {
                                    PlayerState.seekRelative(event.offsetMs)
                                }

                                is MediaControlEvent.SetPosition -> {
                                    PlayerState.seekToPosition(event.positionMs)
                                }

                                else -> {}
                            }
                        }
                    }
                }
            }
        }
    }

    fun updateMetadata() {
        scope.launch {
            val metadata =
                withContext(Dispatchers.Main) {
                    MediaMetadata(
                        title = PlayerState.currentTrack?.title ?: "Unknown song",
                        artist = PlayerState.currentTrack?.artists?.joinToString(", ") { it.displayName } ?: "Unknown artist",
                        album = PlayerState.currentTrack?.album?.name ?: "Unknown album",
                        coverUrl = PlayerState.currentArtworkUrl ?: "",
                        duration = PlayerState.playbackDuration.value,
                    )
                }
            mutex.withLock { MediaControlService.setMetadata(metadata) }
        }
    }

    fun shutdown() {
        if (!initialized) return
        initialized = false
        observerJob?.cancel()
        observerJob = null
        scope.launch {
            mutex.withLock { MediaControlService.detach() }
        }
    }
}
