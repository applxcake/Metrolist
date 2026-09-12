/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.utils

import com.metrolist.shared.api.ScrobbleApiException
import com.metrolist.shared.api.ScrobbleFailureDisposition
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.listenbrainz.ListenBrainz
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

class ScrobbleManager internal constructor(
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    startRetryLoop: Boolean,
) {
    constructor(scope: CoroutineScope) : this(scope, ::getCurrentTimeMillis, true)

    var minSongDuration: Int by Settings.shared::lastFmMinDuration
    var scrobbleDelayPercent: Float by Settings.shared::lastFmDelayPercent
    var scrobbleDelaySeconds: Int by Settings.shared::lastFmMaxDelay
    private var scrobbleJob: Job? = null
    private var totalPlayedMs = 0L
    private var lastUpdateMs = 0L
    private var currentSong: SongItem? = null
    private var isScrobbled = false
    private var isScrobblePending = false
    private var songGeneration = 0L
    private var songStartedAtTimestamp = 0L

    init {
        if (startRetryLoop) {
            scope.launch(Dispatchers.Default) {
                delay(5_000.milliseconds)
                while (isActive) {
                    try {
                        retryPendingScrobbles()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                    }
                    delay(RETRY_SWEEP_MS.milliseconds)
                }
            }
        }
    }

    fun onSongStart(song: SongItem?) {
        if (song == null || currentSong?.id == song.id) return
        startPlaybackInstance(song)
    }

    fun onPlaybackInstanceStart(song: SongItem) {
        startPlaybackInstance(song)
    }

    private fun startPlaybackInstance(song: SongItem) {
        onSongStop()
        currentSong = song
        songGeneration++
        totalPlayedMs = 0L
        lastUpdateMs = clock()
        isScrobbled = false
        isScrobblePending = false
        songStartedAtTimestamp = clock() / 1000
        updateNowPlaying(song)
        startTicker()
    }

    fun onSongResume(song: SongItem) {
        if (currentSong?.id != song.id) {
            onSongStart(song)
            return
        }
        lastUpdateMs = clock()
        startTicker()
    }

    fun onSongPause() {
        updatePlayedTime()
        lastUpdateMs = 0L
        checkScrobble()
        scrobbleJob?.cancel()
        scrobbleJob = null
    }

    fun onSongStop() {
        updatePlayedTime()
        checkScrobble()
        songGeneration++
        scrobbleJob?.cancel()
        scrobbleJob = null
        currentSong = null
        lastUpdateMs = 0L
    }

    private fun startTicker() {
        scrobbleJob?.cancel()
        scrobbleJob = null
        val song = currentSong ?: return
        val remainingMs = (scrobbleThresholdMs(song) ?: return) - totalPlayedMs
        if (currentAccounts().isEmpty()) return
        scrobbleJob =
            scope.launch {
                delay(remainingMs.coerceAtLeast(0L).milliseconds)
                updatePlayedTime()
                checkScrobble()
            }
    }

    private fun updatePlayedTime() {
        if (lastUpdateMs == 0L) return
        val now = clock()
        totalPlayedMs += (now - lastUpdateMs).coerceAtLeast(0L)
        lastUpdateMs = now
    }

    private fun checkScrobble() {
        val song = currentSong ?: return
        if (isScrobbled) return
        val thresholdMs = scrobbleThresholdMs(song) ?: return
        if (totalPlayedMs >= thresholdMs) scrobbleSong(song)
    }

    private fun scrobbleThresholdMs(song: SongItem): Long? {
        val duration = song.duration?.takeIf { it >= minSongDuration } ?: return null
        return min(
            (duration * 1000 * scrobbleDelayPercent).toLong(),
            scrobbleDelaySeconds * 1000L,
        )
    }

    private fun scrobbleSong(song: SongItem) {
        val accounts = currentAccounts()
        if (accounts.isEmpty() || isScrobbled || isScrobblePending) return
        isScrobblePending = true
        val generation = songGeneration
        val artist = song.artists.joinToString { it.name }
        val track = song.title
        val album = song.album?.name
        val albumArtist = song.artists.firstOrNull()?.name
        val duration = song.duration
        val timestamp = songStartedAtTimestamp
        val submissionId = "$timestamp:$generation:${clock()}"

        try {
            scope.launch(Dispatchers.Default) {
                var shouldMarkScrobbled = false
                try {
                    accounts.forEach { account ->
                        val result = submit(account, artist, track, timestamp, album, albumArtist, duration)
                        handleFailure(
                            account,
                            result.exceptionOrNull(),
                            submissionId,
                            track,
                            artist,
                            album,
                            albumArtist,
                            duration,
                            timestamp,
                        )
                    }
                    shouldMarkScrobbled = true
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    shouldMarkScrobbled = true
                } finally {
                    scope.launch {
                        if (generation == songGeneration) {
                            if (shouldMarkScrobbled) isScrobbled = true
                            isScrobblePending = false
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            isScrobblePending = false
        }
    }

    private fun updateNowPlaying(song: SongItem) {
        val artist = song.artists.joinToString { it.name }
        currentAccounts(nowPlaying = true).forEach { account ->
            scope.launch(Dispatchers.Default) {
                val result =
                    when (account.provider) {
                        ScrobbleProvider.LAST_FM -> {
                            LastFM.updateNowPlaying(
                                GlobalInnerTube.client,
                                artist,
                                song.title,
                                song.album?.name,
                                song.artists.firstOrNull()?.name,
                                song.duration,
                                account.credential,
                            )
                        }

                        ScrobbleProvider.LISTEN_BRAINZ -> {
                            ListenBrainz.updateNowPlaying(
                                GlobalInnerTube.client,
                                account.credential,
                                artist,
                                song.title,
                                song.album?.name,
                                song.duration,
                            )
                        }
                    }
                val failure = result.exceptionOrNull() as? ScrobbleApiException
                if (failure?.disposition == ScrobbleFailureDisposition.AUTHENTICATION) {
                    ScrobbleSessions.disconnect(account.provider, account.credential)
                }
            }
        }
    }

    private suspend fun submit(
        account: ScrobbleAccount,
        artist: String,
        track: String,
        timestamp: Long,
        album: String?,
        albumArtist: String?,
        duration: Long?,
    ): Result<Unit> =
        when (account.provider) {
            ScrobbleProvider.LAST_FM -> {
                LastFM.scrobble(
                    GlobalInnerTube.client,
                    artist,
                    track,
                    timestamp,
                    album,
                    albumArtist,
                    duration,
                    account.credential,
                )
            }

            ScrobbleProvider.LISTEN_BRAINZ -> {
                ListenBrainz.scrobble(
                    GlobalInnerTube.client,
                    account.credential,
                    artist,
                    track,
                    timestamp,
                    album,
                    duration,
                )
            }
        }

    private suspend fun handleFailure(
        account: ScrobbleAccount,
        failure: Throwable?,
        submissionId: String,
        track: String,
        artist: String,
        album: String?,
        albumArtist: String?,
        duration: Long?,
        timestamp: Long,
    ) {
        if (failure == null) return
        val apiFailure = failure as? ScrobbleApiException
        when (apiFailure?.disposition) {
            ScrobbleFailureDisposition.AUTHENTICATION -> {
                ScrobbleSessions.disconnect(account.provider, account.credential)
            }

            ScrobbleFailureDisposition.PERMANENT -> {}

            ScrobbleFailureDisposition.RETRY, null -> {
                val pending =
                    PendingScrobble(
                        id = "${account.provider.name}:${account.account}:$submissionId",
                        provider = account.provider,
                        account = account.account,
                        track = track,
                        artist = artist,
                        album = album,
                        albumArtist = albumArtist,
                        duration = duration,
                        timestamp = timestamp,
                        attemptCount = 1,
                        nextAttemptAtMs = nextAttemptAt(1, apiFailure?.retryAfterMs, track.hashCode()),
                    )
                ScrobbleSessions.enqueueIfCurrent(account, pending)
            }
        }
    }

    private suspend fun retryPendingScrobbles() {
        val now = clock()
        val blockedProviders = mutableSetOf<ScrobbleProvider>()
        for (pending in PendingScrobbleStore.all()) {
            if (pending.provider in blockedProviders || pending.nextAttemptAtMs > now) continue
            val account = ScrobbleSessions.current(pending.provider) ?: continue
            if (account.account != pending.account) continue
            val result =
                submit(
                    account,
                    pending.artist,
                    pending.track,
                    pending.timestamp,
                    pending.album,
                    pending.albumArtist,
                    pending.duration,
                )
            val failure = result.exceptionOrNull()
            val apiFailure = failure as? ScrobbleApiException
            when {
                failure == null -> {
                    PendingScrobbleStore.remove(pending.id)
                    delay(1_000.milliseconds)
                }

                apiFailure?.disposition == ScrobbleFailureDisposition.AUTHENTICATION -> {
                    ScrobbleSessions.disconnect(account.provider, account.credential)
                }

                apiFailure?.disposition == ScrobbleFailureDisposition.PERMANENT -> {
                    PendingScrobbleStore.remove(pending.id)
                }

                else -> {
                    val attempts = pending.attemptCount + 1
                    PendingScrobbleStore.upsert(
                        pending.copy(
                            attemptCount = attempts,
                            nextAttemptAtMs = nextAttemptAt(attempts, apiFailure?.retryAfterMs, pending.id.hashCode()),
                        ),
                    )
                    blockedProviders += pending.provider
                }
            }
        }
    }

    private fun currentAccounts(nowPlaying: Boolean = false): List<ScrobbleAccount> =
        buildList {
            if (Settings.shared.lastFmEnabled &&
                Settings.shared.lastFmActivityEnabled &&
                (!nowPlaying || Settings.shared.lastFmUseNowPlaying)
            ) {
                ScrobbleSessions.current(ScrobbleProvider.LAST_FM)?.let(::add)
            }
            if (Settings.shared.listenBrainzEnabled && (!nowPlaying || Settings.shared.listenBrainzUseNowPlaying)) {
                ScrobbleSessions.current(ScrobbleProvider.LISTEN_BRAINZ)?.let(::add)
            }
        }

    private fun nextAttemptAt(
        attempt: Int,
        retryAfterMs: Long?,
        seed: Int,
    ): Long {
        val exponent = (attempt - 1).coerceIn(0, 10)
        val backoff = (BASE_RETRY_MS * (1L shl exponent)).coerceAtMost(MAX_RETRY_MS)
        val jitter = (seed.toLong().and(0x7fffffffL) % 10_000L)
        return clock() + maxOf(backoff + jitter, retryAfterMs ?: 0L)
    }

    fun onPlayerStateChanged(
        isPlaying: Boolean,
        song: SongItem?,
    ) {
        if (song == null) {
            onSongStop()
            return
        }
        if (isPlaying) {
            if (currentSong?.id != song.id) onSongStart(song) else onSongResume(song)
        } else {
            if (currentSong?.id == song.id) onSongPause() else onSongStop()
        }
    }

    private companion object {
        const val RETRY_SWEEP_MS = 30_000L
        const val BASE_RETRY_MS = 30_000L
        const val MAX_RETRY_MS = 6 * 60 * 60 * 1000L
    }

    internal val playedMsForTest get() = totalPlayedMs
    internal val startedAtForTest get() = songStartedAtTimestamp
    internal val hasActiveTickerForTest get() = scrobbleJob?.isActive == true
}
