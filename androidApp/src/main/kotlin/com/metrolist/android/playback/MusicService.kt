package com.metrolist.android.playback

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.snapshotFlow
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.cast.AndroidMdnsCastDiscovery
import com.metrolist.android.constants.MediaSessionConstants
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.deviceconnect.canUseDeviceConnectTrack
import com.metrolist.android.deviceconnect.requiresDeviceConnectTrackReload
import com.metrolist.android.deviceconnect.toDeviceConnectRepeatMode
import com.metrolist.android.deviceconnect.toPlayerRepeatMode
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.models.PersistRadioQueueChip
import com.metrolist.android.models.PlaybackPersistenceWriter
import com.metrolist.android.models.playbackPersistenceJson
import com.metrolist.android.ui.GlobalPlaybackNetworkMonitor
import com.metrolist.android.widget.EXTRA_WIDGET_COMMAND_TOKEN
import com.metrolist.android.widget.MetrolistWidgetManager
import com.metrolist.android.widget.MusicWidgetReceiver
import com.metrolist.android.widget.WIDGET_COMMAND_TOKEN
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.sabr.findSabrProtocolException
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.PlaylistPage
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.MusicTrackResult
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.api.shouldLoadPlaylistPage
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastError
import com.metrolist.shared.cast.CastMedia
import com.metrolist.shared.cast.JvmCastManager
import com.metrolist.shared.cast.shouldHandleCastPlaybackEnd
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.deviceconnect.DcLocalPlaybackState
import com.metrolist.shared.deviceconnect.DcPlaybackAction
import com.metrolist.shared.deviceconnect.DcPlaybackCommand
import com.metrolist.shared.deviceconnect.DcPlaybackSnapshot
import com.metrolist.shared.deviceconnect.DcScrobbleSession
import com.metrolist.shared.deviceconnect.DcSyncError
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackPort
import com.metrolist.shared.discord.DiscordActivityBuilder
import com.metrolist.shared.discord.DiscordDefaults
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.PresenceStatus
import com.metrolist.shared.discord.resolveDiscordButtonLabel
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.model.RadioQueuePage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.buildRadioQueueRecommendations
import com.metrolist.shared.model.canSwitchToMusicVideo
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.selectRadioQueueChip
import com.metrolist.shared.model.varyRadioRecommendations
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.playback.PlaybackFailure
import com.metrolist.shared.playback.PlaybackFailureCategory
import com.metrolist.shared.playback.PlaybackFailureClassifier
import com.metrolist.shared.playback.PlaybackRecoveryAction
import com.metrolist.shared.playback.PlaybackRecoveryBudget
import com.metrolist.shared.playback.PlaybackRecoveryPolicy
import com.metrolist.shared.playback.QueuePlaybackRequest
import com.metrolist.shared.playback.SleepTimerController
import com.metrolist.shared.playback.findPlaybackHttpStatusCode
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.ScrobbleManager
import com.metrolist.shared.utils.ScrobbleSessions
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.android.ext.android.inject
import org.koin.core.component.KoinComponent
import timber.log.Timber
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import com.metrolist.shared.generated.resources.Res as SharedRes
import com.metrolist.shared.generated.resources.shuffle as sharedShuffle
import com.metrolist.shared.generated.resources.start_radio as sharedStartRadio

internal const val NEXT_TRACK_PRELOAD_DELAY_MS = 5_000L
private const val NEXT_TRACK_PRELOAD_SETTLE_DELAY_MS = 500L
private const val CROSSFADE_UPDATE_INTERVAL_MS = 16L

internal data class AndroidCrossfadeState(
    val nextSong: SongItem,
    val progress: Float,
)

internal const val QUEUE_AUTO_LOAD_LIMIT = 2
internal const val QUEUE_PRE_CACHE_LIMIT = 2
private const val PLAYBACK_PERSISTENCE_INTERVAL_MS = 30_000L
private const val REPORTING_TAG = "DeviceConnectReporting"
private const val ANDROID_AUTO_VIDEO_MAX_HEIGHT = 720

// AndroidTokenProvider.close() releases its minter; later requests can create a fresh one.
internal suspend fun releaseIdleTokenProvider(
    playbackRequested: Flow<Boolean>,
    playbackLoading: Flow<Boolean>,
    tokenProvider: TokenProvider,
) {
    try {
        combine(playbackRequested, playbackLoading) { requested, loading -> requested || loading }
            .distinctUntilChanged()
            .collectLatest { active ->
                if (!active) {
                    delay(60.seconds)
                    tokenProvider.close()
                }
            }
    } finally {
        withContext(NonCancellable) { tokenProvider.close() }
    }
}

internal fun upcomingPreCacheTracks(
    queue: List<SongItem>,
    currentIndex: Int,
    limit: Int = QUEUE_PRE_CACHE_LIMIT,
): List<SongItem> {
    if (queue.isEmpty() || currentIndex !in queue.indices || limit <= 0) return emptyList()
    val startIndex = currentIndex + 1
    if (startIndex >= queue.size) return emptyList()
    val endIndex = minOf(startIndex + limit, queue.size)
    return queue.subList(startIndex, endIndex)
}

internal data class AutoLoadMoreTrigger(
    val sessionId: Long,
    val currentIndex: Int,
    val queueSize: Int,
    val currentSongId: String?,
    val shouldLoadMore: Boolean,
)

internal fun hasUpcomingQueuedTracks(
    queue: List<SongItem>,
    currentIndex: Int,
): Boolean {
    if (queue.isEmpty() || currentIndex !in queue.indices) return false
    for (i in (currentIndex + 1) until queue.size) {
        if (!queue[i].queueSourceTitle.isRecommendedQueueSource()) {
            return true
        }
    }
    return false
}

internal fun shouldAutoLoadMore(
    currentIndex: Int,
    queue: List<SongItem>,
    autoLoadMore: Boolean,
    repeatMode: Int,
    disableLoadMoreWhenRepeatAll: Boolean,
): Boolean =
    autoLoadMore &&
        queue.isNotEmpty() &&
        currentIndex in queue.indices &&
        !hasUpcomingQueuedTracks(queue, currentIndex) &&
        repeatMode != Player.REPEAT_MODE_ONE &&
        !(repeatMode == Player.REPEAT_MODE_ALL && disableLoadMoreWhenRepeatAll)

internal fun shouldPreloadNextTrack(
    playbackPositionMs: Long,
    nextVideoId: String?,
    repeatMode: Int,
    stopAfterCurrentSong: Boolean,
): Boolean =
    playbackPositionMs >= NEXT_TRACK_PRELOAD_DELAY_MS &&
        nextVideoId != null &&
        repeatMode != Player.REPEAT_MODE_ONE &&
        !stopAfterCurrentSong

internal fun shouldStartAndroidCrossfade(
    playbackPositionMs: Long,
    durationMs: Long,
    crossfadeDurationMs: Long,
    isPlaying: Boolean,
    crossfadeEnabled: Boolean,
    isCrossfading: Boolean,
    repeatMode: Int,
    isGapless: Boolean,
    stopAfterCurrentSong: Boolean,
): Boolean {
    if (!isPlaying || !crossfadeEnabled || isCrossfading || isGapless || stopAfterCurrentSong || durationMs <= 0L) return false
    if (repeatMode == Player.REPEAT_MODE_ONE || playbackPositionMs <= 500L) return false
    val remainingMs = durationMs - playbackPositionMs
    return remainingMs in 1L..crossfadeDurationMs
}

internal class CrossfadeCompletionGuard {
    private var playbackInstanceId: Long? = null
    private var completionConsumed = false

    fun arm(playbackInstanceId: Long) {
        this.playbackInstanceId = playbackInstanceId
        completionConsumed = false
    }

    fun clear() {
        playbackInstanceId = null
        completionConsumed = false
    }

    fun consume(completedPlaybackInstanceId: Long?): Boolean {
        if (completedPlaybackInstanceId == null || completedPlaybackInstanceId != playbackInstanceId) return false
        playbackInstanceId = null
        completionConsumed = true
        return true
    }

    fun takeConsumedCompletion(): Boolean = completionConsumed.also { completionConsumed = false }

    fun discardConsumedCompletion() {
        completionConsumed = false
    }
}

internal fun repeatedQueueIndex(
    repeatMode: Int,
    currentIndex: Int,
    lastIndex: Int,
    hasMore: Boolean = false,
): Int? =
    when {
        currentIndex !in 0..lastIndex -> null
        repeatMode == Player.REPEAT_MODE_ONE -> currentIndex
        repeatMode == Player.REPEAT_MODE_ALL && currentIndex == lastIndex && !hasMore -> 0
        else -> null
    }

internal fun nextQueuedIndex(
    queueSize: Int,
    currentIndex: Int,
    repeatMode: Int,
    hasMore: Boolean = false,
): Int? =
    if (currentIndex !in 0 until queueSize) {
        null
    } else {
        (currentIndex + 1).takeIf { it < queueSize }
            ?: repeatedQueueIndex(repeatMode, currentIndex, queueSize - 1, hasMore)
    }

internal suspend fun <T> cachedAudioResource(
    wantVideo: Boolean,
    videoResolutionFailed: Boolean = false,
    load: suspend () -> T?,
): T? = if (wantVideo && !videoResolutionFailed) null else load()

internal fun shouldRequestQueueVideo(
    isVideoSong: Boolean,
    isVideoModeActive: Boolean? = null,
    isLocal: Boolean = false,
    isPodcast: Boolean = false,
): Boolean {
    if (isLocal || isPodcast) return false
    return when (isVideoModeActive) {
        true -> true
        false -> false
        null -> isVideoSong
    }
}

internal fun manualVideoModeTarget(isVideoModeActive: Boolean): Boolean = !isVideoModeActive

internal fun shouldResolveMusicTrackCounterpart(
    sourceIsVideoSong: Boolean,
    wantVideo: Boolean,
): Boolean = sourceIsVideoSong && !wantVideo

internal enum class CastQueueReplacementResult {
    REMOTE,
    LOCAL,
    STALE,
}

internal class CastDisconnectSuppression {
    private var explicitDisconnectInProgress = false
    private var explicitDisconnectPending = false
    private var replacementPending = false

    fun beginExplicitDisconnect() {
        explicitDisconnectInProgress = true
        explicitDisconnectPending = false
    }

    fun finishExplicitDisconnect(disconnected: Boolean) {
        if (!explicitDisconnectInProgress) return
        explicitDisconnectInProgress = false
        explicitDisconnectPending = disconnected
    }

    fun beginReplacement() {
        replacementPending = true
    }

    fun cancelReplacement() {
        replacementPending = false
    }

    fun finishReplacement(disconnected: Boolean) {
        if (!replacementPending) return
        replacementPending = false
        if (disconnected) explicitDisconnectPending = true
    }

    fun onConnectionState(isConnected: Boolean): Boolean {
        if (isConnected) {
            if (!explicitDisconnectInProgress && !replacementPending) explicitDisconnectPending = false
            return false
        }
        val suppress = explicitDisconnectInProgress || explicitDisconnectPending || replacementPending
        explicitDisconnectInProgress = false
        explicitDisconnectPending = false
        replacementPending = false
        return suppress
    }
}

internal suspend fun routeCastQueueReplacement(
    suppression: CastDisconnectSuppression,
    isCurrentRequest: () -> Boolean,
    isConnected: () -> Boolean,
    replace: suspend () -> Boolean,
    disconnect: suspend () -> Unit,
    onFailure: (Exception) -> Unit = {},
): CastQueueReplacementResult {
    if (!isCurrentRequest()) return CastQueueReplacementResult.STALE
    suppression.beginReplacement()
    val replaced =
        try {
            replace()
        } catch (error: CancellationException) {
            suppression.cancelReplacement()
            throw error
        } catch (error: Exception) {
            onFailure(error)
            false
        }
    val connected = isConnected()
    suppression.finishReplacement(disconnected = !connected)
    if (!isCurrentRequest()) return CastQueueReplacementResult.STALE
    if (replaced && connected) return CastQueueReplacementResult.REMOTE
    if (connected) {
        suppression.beginExplicitDisconnect()
        try {
            disconnect()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(error)
        } finally {
            suppression.finishExplicitDisconnect(disconnected = !isConnected())
        }
    }
    return if (isCurrentRequest()) CastQueueReplacementResult.LOCAL else CastQueueReplacementResult.STALE
}

internal fun shouldActivateQueueVideoMode(
    videoRequested: Boolean,
    resolvedResourceHasVideo: Boolean,
): Boolean = videoRequested && resolvedResourceHasVideo

internal fun androidVideoMaxHeight(
    quality: MusicVideoQuality,
    resolvedMaxHeight: Int?,
): Int? =
    if (quality == MusicVideoQuality.AUTO) {
        resolvedMaxHeight?.coerceAtMost(ANDROID_AUTO_VIDEO_MAX_HEIGHT)
    } else {
        resolvedMaxHeight
    }

internal fun SongItem.toAndroidContentHints(wantVideo: Boolean) =
    toContentHints().let { hints ->
        hints.copy(
            wantVideo = wantVideo,
            maxVideoHeight = androidVideoMaxHeight(Settings.shared.musicVideoQuality, hints.maxVideoHeight),
        )
    }

private const val AUTOMOTIVE_PLAYBACK_REQUEST_PREFIX = "auto:request:"

private fun MediaItem.withAutomotivePlaybackRequestGeneration(generation: Long): MediaItem =
    buildUpon()
        .setMediaId("$AUTOMOTIVE_PLAYBACK_REQUEST_PREFIX$generation:$mediaId")
        .build()

private fun MediaItem.automotivePlaybackRequestGeneration(): Long? =
    mediaId
        .takeIf { it.startsWith(AUTOMOTIVE_PLAYBACK_REQUEST_PREFIX) }
        ?.removePrefix(AUTOMOTIVE_PLAYBACK_REQUEST_PREFIX)
        ?.substringBefore(':')
        ?.toLongOrNull()

internal data class AutomotiveSongResolution(
    val songs: List<SongItem>,
    val startIndex: Int,
)

internal fun resolveAutomotiveSongRequest(
    requestedItemCount: Int,
    requestedStartIndex: Int,
    pinnedSongs: List<SongItem>?,
    singleItemQueue: AutomotiveSongQueue?,
    individuallyResolvedSongs: List<SongItem?>,
): AutomotiveSongResolution? {
    if (requestedItemCount == 1 && pinnedSongs != null) return AutomotiveSongResolution(pinnedSongs, 0)
    if (requestedItemCount == 1 && singleItemQueue != null) {
        return AutomotiveSongResolution(singleItemQueue.songs, singleItemQueue.startIndex)
    }
    if (individuallyResolvedSongs.size != requestedItemCount || individuallyResolvedSongs.any { it == null }) return null
    val songs = individuallyResolvedSongs.filterNotNull()
    if (songs.isEmpty()) return null
    return AutomotiveSongResolution(songs, requestedStartIndex.takeIf(songs.indices::contains) ?: 0)
}

internal sealed interface AutomotiveMediaItemsApplication {
    data object Reject : AutomotiveMediaItemsApplication

    data class Apply(
        val mediaItems: List<MediaItem>,
        val queueTitle: String?,
        val replacesQueue: Boolean,
        val shuffleModeEnabled: Boolean?,
    ) : AutomotiveMediaItemsApplication
}

class AutomotivePlaybackRequestGate internal constructor(
    private val queueReplacement:
        (songs: List<SongItem>, startIndex: Int, queueTitle: String?, shuffleModeEnabled: Boolean?, replacement: () -> Unit) -> Unit =
        { _, _, _, _, replacement -> replacement() },
) {
    private data class PendingApplication(
        val generation: Long,
        val mediaItems: List<MediaItem>,
        val resolvedMediaIds: List<String>,
        val startIndex: Int,
        val startPositionMs: Long,
        val queueTitle: String?,
        val replacesQueue: Boolean,
        val shuffleModeEnabled: Boolean?,
    )

    private var generation = 0L
    private var pendingApplication: PendingApplication? = null

    @Synchronized
    internal fun start(isGuestPlaybackLocked: Boolean): Long {
        val requestGeneration = ++generation
        pendingApplication = null
        if (isGuestPlaybackLocked) throw CancellationException()
        return requestGeneration
    }

    @Synchronized
    internal fun resolve(
        requestGeneration: Long,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
        queueTitle: String? = null,
        replacesQueue: Boolean = true,
        shuffleModeEnabled: Boolean? = null,
        canApply: Boolean = true,
    ): MediaSession.MediaItemsWithStartPosition {
        if (!canApply || requestGeneration != generation || mediaItems.isEmpty()) throw CancellationException()
        val originalItems = mediaItems.toList()
        val resolvedItems = originalItems.map { it.withAutomotivePlaybackRequestGeneration(requestGeneration) }
        pendingApplication =
            PendingApplication(
                generation = requestGeneration,
                mediaItems = originalItems,
                resolvedMediaIds = resolvedItems.map(MediaItem::mediaId),
                startIndex = startIndex,
                startPositionMs = normalizeMediaItemStartPosition(startPositionMs),
                queueTitle = queueTitle,
                replacesQueue = replacesQueue,
                shuffleModeEnabled = shuffleModeEnabled,
            )
        return MediaSession.MediaItemsWithStartPosition(resolvedItems, startIndex, startPositionMs)
    }

    @Synchronized
    internal fun consume(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): AutomotiveMediaItemsApplication? {
        val requestGenerations = mediaItems.mapNotNull(MediaItem::automotivePlaybackRequestGeneration)
        if (requestGenerations.isEmpty()) {
            return if (mediaItems.any { it.mediaId.startsWith(AUTOMOTIVE_PLAYBACK_REQUEST_PREFIX) }) {
                AutomotiveMediaItemsApplication.Reject
            } else {
                null
            }
        }
        val requestGeneration = requestGenerations.distinct().singleOrNull() ?: return AutomotiveMediaItemsApplication.Reject
        val pending = pendingApplication
        if (
            requestGenerations.size != mediaItems.size ||
            pending?.generation != requestGeneration ||
            pending.resolvedMediaIds != mediaItems.map(MediaItem::mediaId) ||
            pending.startIndex != startIndex ||
            pending.startPositionMs != normalizeMediaItemStartPosition(startPositionMs)
        ) {
            return AutomotiveMediaItemsApplication.Reject
        }
        pendingApplication = null
        return AutomotiveMediaItemsApplication.Apply(
            pending.mediaItems,
            pending.queueTitle,
            pending.replacesQueue,
            pending.shuffleModeEnabled,
        )
    }

    internal fun replaceQueue(
        application: AutomotiveMediaItemsApplication.Apply,
        songs: List<SongItem>,
        startIndex: Int,
        replacement: () -> Unit,
    ) {
        queueReplacement(songs, startIndex, application.queueTitle, application.shuffleModeEnabled, replacement)
    }
}

private fun normalizeMediaItemStartPosition(startPositionMs: Long): Long =
    startPositionMs.takeUnless { it == C.TIME_UNSET }?.coerceAtLeast(0L) ?: 0L

internal fun isCurrentRecommendationRequest(
    expectedSessionId: Long,
    expectedRequestGeneration: Long,
    currentSessionId: Long,
    currentRequestGeneration: Long,
): Boolean = expectedSessionId == currentSessionId && expectedRequestGeneration == currentRequestGeneration

@UnstableApi
internal val automotiveExtraPlayerCommands =
    setOf(
        Player.COMMAND_SET_REPEAT_MODE,
        Player.COMMAND_SET_SHUFFLE_MODE,
        Player.COMMAND_CHANGE_MEDIA_ITEMS,
    )

internal val externalTransportPlayerCommandCodes =
    setOf(
        Player.COMMAND_PLAY_PAUSE,
        Player.COMMAND_PREPARE,
        Player.COMMAND_STOP,
        Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_NEXT,
        Player.COMMAND_SEEK_TO_PREVIOUS,
        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
    )

internal fun externalTransportPlayerCommands(): Player.Commands =
    Player.Commands
        .Builder()
        .addAllReadOnlyCommands()
        .apply { externalTransportPlayerCommandCodes.forEach(::add) }
        .build()

internal fun isAuthorizedExternalMediaController(
    packageName: String,
    isPackageNameVerified: Boolean,
    accessibilityPackages: Set<String>,
    homePackages: Set<String>,
    notificationListenerPackages: Set<String> = emptySet(),
): Boolean =
    isPackageNameVerified &&
        (packageName in accessibilityPackages || packageName in homePackages || packageName in notificationListenerPackages)

internal fun newQueueShuffleEnabled(
    requestedShuffle: Boolean?,
    currentShuffle: Boolean,
    persistentShuffle: Boolean,
): Boolean = requestedShuffle ?: (currentShuffle && persistentShuffle)

internal fun restoredShuffleMode(
    persistedShuffle: Boolean,
    rememberShuffleAndRepeat: Boolean,
): Boolean = persistedShuffle && rememberShuffleAndRepeat

internal fun filteredQueueSelection(
    songs: List<SongItem>,
    startIndex: Int,
    isBlocked: (SongItem) -> Boolean,
): Pair<List<SongItem>, Int>? {
    if (songs.isEmpty()) return null
    val queue = MusicQueue().apply { setQueue(songs, startIndex.coerceIn(songs.indices)) }
    queue.removeAt(songs.indices.filterTo(mutableSetOf()) { isBlocked(songs[it]) })
    return queue.items.value
        .takeIf { it.isNotEmpty() }
        ?.let { it to queue.currentIndex.value }
}

internal fun PersistPlayerState.restoredPlaybackState(
    rememberShuffleAndRepeat: Boolean,
    isBlocked: (SongItem) -> Boolean,
): Pair<PersistPlayerState, MusicQueueSnapshot> {
    val persistedQueue =
        queueSnapshot?.takeIf { it.displayedItems.isNotEmpty() }
            ?: MusicQueueSnapshot(queueSongs, queueSongs, currentMediaItemIndex, shuffleModeEnabled)
    val queue = MusicQueue().apply { restore(persistedQueue) }
    val displayed = queue.items.value
    val blockedIndices = displayed.indices.filterTo(mutableSetOf()) { isBlocked(displayed[it]) }
    val currentSurvives = persistedQueue.currentIndex in displayed.indices && persistedQueue.currentIndex !in blockedIndices
    queue.removeAt(blockedIndices)
    val restoredQueue = queue.snapshot().forRestore(restoredShuffleMode(queue.isShuffled, rememberShuffleAndRepeat))
    return copy(currentPosition = currentPosition.takeIf { currentSurvives } ?: 0L) to restoredQueue
}

@UnstableApi
internal fun isGuestRestrictedPlayerCommand(command: Int): Boolean =
    when (command) {
        Player.COMMAND_PLAY_PAUSE,
        Player.COMMAND_STOP,
        Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_NEXT,
        Player.COMMAND_SEEK_TO_PREVIOUS,
        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        Player.COMMAND_SET_SHUFFLE_MODE,
        Player.COMMAND_SET_REPEAT_MODE,
        Player.COMMAND_SET_SPEED_AND_PITCH,
        Player.COMMAND_CHANGE_MEDIA_ITEMS,
        -> true

        else -> false
    }

private fun automotivePlayerCommands(): Player.Commands =
    MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
        .buildUpon()
        .apply { automotiveExtraPlayerCommands.forEach(::add) }
        .build()

class MusicService :
    MediaLibraryService(),
    KoinComponent {
    companion object {
        private const val TAG = "MusicService"
        private const val MUSIC_VIDEO_TAG = "MusicVideo"
        const val ACTION_OPEN_PLAYER = "action_open_player"
        const val ACTION_REFRESH_AUTOMOTIVE_LIBRARY = "action_refresh_automotive_library"
        private const val HEALTHY_PLAYBACK_THRESHOLD_MS = 30_000L
        private const val MAX_HEALTHY_REQUEST_HISTORY = 64
        private const val MAX_RADIO_CONTINUATION_PAGES = 10

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val streamResolver: StreamResolver by inject()
    private val tokenProvider: TokenProvider by inject()
    private val audioCacheManager: AudioCacheManager by inject()
    private val musicVideoResolver: MusicVideoResolver by inject()
    private val database: MusicDatabase by inject()
    private val historyRepository: PlayHistoryRepository by inject()
    private val widgetManager: MetrolistWidgetManager by inject()
    private val playbackNetworkMonitor by lazy {
        GlobalPlaybackNetworkMonitor(this) {
            if (::player.isInitialized) player.invalidateActiveStreamForNetworkChange()
        }
    }

    lateinit var player: AndroidPlaybackPlayer
        private set
    lateinit var castManager: JvmCastManager
        private set
    var media3Player: Player? = null
        private set
    private var mediaSession: MediaLibrarySession? = null
    private lateinit var automotiveLibrary: AutomotiveMediaLibrary
    private val automotiveRootBrowsableOnly = ConcurrentHashMap<MediaSession.ControllerInfo, Boolean>()
    private val automotivePlaybackRequestGate =
        AutomotivePlaybackRequestGate { songs, startIndex, queueTitle, shuffleModeEnabled, replacement ->
            if (!AndroidDeviceConnect.intercept(
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_QUEUE,
                        songs = songs,
                        index = startIndex,
                        title = queueTitle,
                        finite = true,
                        enabled = shuffleModeEnabled,
                    ),
                )
            ) {
                replaceQueueSession(songs, startIndex, queueTitle, finite = true) {
                    replacement()
                    if (shuffleModeEnabled == true) player.toggleShuffle()
                    _shuffleModeEnabled.value = player.isShuffleEnabled
                }
            }
        }
    private lateinit var scrobbleManager: ScrobbleManager

    @Volatile
    private var externalReportingEnabled = true
    lateinit var sleepTimerController: SleepTimerController
        private set

    private val _isQueueLoading = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> = _isQueueLoading.asStateFlow()
    private val queueLoadingOperations = AtomicInteger()
    private val _isPlaybackLoading = MutableStateFlow(false)
    val isPlaybackLoading: StateFlow<Boolean> = _isPlaybackLoading.asStateFlow()
    private val playbackLoadingOperations = AtomicInteger()

    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()
    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled: StateFlow<Boolean> = _shuffleModeEnabled.asStateFlow()

    private val _queueChips = MutableStateFlow<List<RadioQueueChip>>(emptyList())
    val queueChips: StateFlow<List<RadioQueueChip>> = _queueChips.asStateFlow()

    private val _isVideoModeActive = MutableStateFlow(false)
    val isVideoModeActive: StateFlow<Boolean> = _isVideoModeActive.asStateFlow()
    private val _isVideoModeResolving = MutableStateFlow(false)
    val isVideoModeResolving: StateFlow<Boolean> = _isVideoModeResolving.asStateFlow()
    private val _isVideoViewerVisible = MutableStateFlow(Settings.shared.videoViewerVisible)
    val isVideoViewerVisible: StateFlow<Boolean> = _isVideoViewerVisible.asStateFlow()
    private var videoModeJob: Job? = null
    private var videoModeGeneration = 0L
    private var videoModeSongId: String? = null
    private var videoModePositionMap: CounterpartPositionMap? = null

    private var recommendationSeedSongId: String? = null
    private var radioQueueContinuation: String? = null
    private var radioQueuePlaylistId: String? = null
    private var radioQueueParams: String? = null
    private var isRadioQueue = false
    private val queuedSongIds = linkedSetOf<String>()
    private val queueSessionLock = Any()
    private var isFiniteQueue = false
    private var recommendationRequestGeneration = 0L
    private var recommendationBootstrapJob: Job? = null
    private var autoLoadMoreJob: Job? = null
    private var playlistPage: PlaylistPage? = null
    private var playlistPageJob: Job? = null
    private var lastAutoLoadedSongId: String? = null
    private var nextTrackPreloadJob: Job? = null
    private var nextTrackPreloadToken: AndroidPlaybackPlayer.PlaybackPreloadToken? = null
    private var nextTrackPreloadResource: PlaybackResource? = null
    private var nextTrackPreloadExpectedInstanceId = 0L
    private var nextTrackPreloadAttempt: NextTrackPreloadAttempt? = null
    private var crossfadeJob: Job? = null
    private var isCrossfading = false
    private val crossfadeCompletionGuard = CrossfadeCompletionGuard()
    private val crossfadeStateValue = MutableStateFlow<AndroidCrossfadeState?>(null)
    internal val crossfadeState: StateFlow<AndroidCrossfadeState?> = crossfadeStateValue.asStateFlow()
    private val castDisconnectSuppression = CastDisconnectSuppression()
    private var queuePreCacheJob: Job? = null
    private var queueCacheCurrentSongId: String? = null

    @Volatile
    private var queueSessionId = 0L
    private var streamRecoveryVideoId: String? = null
    private var streamRecoveryBudget: PlaybackRecoveryBudget? = null
    private val healthyQueueRequestIds = linkedSetOf<Long>()

    private var listeningSongId: String? = null
    private var lastListeningSong: SongItem? = null
    private var listeningPlayStartMs: Long = 0L
    private var listeningAccumulatedMs: Long = 0L
    private var listeningIsPlaying: Boolean = false

    private val playbackPersistenceWriter =
        PlaybackPersistenceWriter { Settings.shared.persistentPlaybackState = it }
    private val playbackPersistenceRequests = Channel<PlaybackPersistenceWriter.Request>(Channel.CONFLATED)

    @Volatile
    private var restoringPersistedPlayback = false
    private var pendingRestorePositionMs: Long? = null
    private var restoredSongId: String? = null
    private var playbackReleased = false
    private var syncTargetLoaded = true
    private var appliedSyncSessionId: String? = null
    private var appliedSyncTrackRevision: Long? = null
    private val deviceConnectPlayback =
        object : DeviceConnectPlaybackPort {
            override suspend fun snapshot(): DcLocalPlaybackState =
                withContext(Dispatchers.Main.immediate) {
                    check(!playbackReleased)
                    DcLocalPlaybackState(
                        queue = player.queueSnapshot(),
                        title = queueTitle.value,
                        repeatMode = repeatMode.value.toDeviceConnectRepeatMode(),
                        playing = player.wantsPlayback,
                        positionMs = player.getRealtimePositionMs(),
                        durationMs = player.duration.value,
                        speed = player.playbackSpeed(),
                        ready =
                            player.isReady && syncTargetLoaded &&
                                player.currentSong.value?.id ==
                                player.songQueue.value
                                    .getOrNull(player.currentMediaItemIndex.value)
                                    ?.id,
                        finite = isFiniteQueue,
                        scrobbleSession = scrobbleManager.session(),
                    )
                }

            override suspend fun apply(
                snapshot: DcPlaybackSnapshot,
                positionMs: Long,
                shouldCommit: () -> Boolean,
            ) = withContext(Dispatchers.Main.immediate) {
                if (playbackReleased || !shouldCommit()) return@withContext
                val desired = snapshot.playback
                val queue = desired.queue
                val song = queue.displayedItems.getOrNull(queue.currentIndex)
                if (song != null) Settings.shared.androidMiniPlayerVisible = true
                val previousQueue = player.queueSnapshot()
                val trackChanged =
                    requiresDeviceConnectTrackReload(
                        currentSongId = player.currentSong.value?.id,
                        currentResourceId = player.currentPlaybackResource.value?.let { it.musicVideoId ?: it.videoId },
                        previousQueue = previousQueue,
                        snapshot = snapshot,
                        appliedSessionId = appliedSyncSessionId,
                        appliedTrackRevision = appliedSyncTrackRevision,
                        targetLoaded = syncTargetLoaded,
                    )
                if (trackChanged) syncTargetLoaded = false
                val startedAt = SystemClock.elapsedRealtime()

                fun targetPosition(): Long {
                    val elapsed = if (desired.playing) ((SystemClock.elapsedRealtime() - startedAt) * desired.speed).toLong() else 0L
                    val target = (positionMs + elapsed).coerceAtLeast(0L)
                    return desired.durationMs.takeIf { it > 0L }?.let { target.coerceAtMost(it) } ?: target
                }
                cancelNextTrackPreload()
                val seedId = queue.originalItems.firstOrNull()?.id
                if (AndroidDeviceConnect.manager.playbackSync.isFollowing || desired.finite != isFiniteQueue ||
                    seedId != recommendationSeedSongId
                ) {
                    resetQueueSession(seedId, desired.title, desired.finite)
                }
                _queueTitle.value = desired.title
                _repeatMode.value = desired.repeatMode.toPlayerRepeatMode()
                if (trackChanged || previousQueue != queue) player.restoreQueue(queue, currentTrackChanged = trackChanged)
                _shuffleModeEnabled.value = player.isShuffleEnabled
                player.setPlaybackSpeed(desired.speed)
                if (song != null && !canUseDeviceConnectTrack(song, AndroidDeviceConnect.manager.playbackSync.isFollowing, trackChanged)) {
                    syncTargetLoaded = false
                    player.pause()
                    throw IOException(getString(R.string.playback_unable_to_play_queued_track))
                }
                if (song == null) {
                    player.stop()
                } else if (trackChanged) {
                    clearVideoMode()
                    player.pause()
                    val wantVideo =
                        shouldRequestQueueVideo(
                            isVideoSong = song.isVideoSong,
                        )
                    val started =
                        withQueueLoading(isPlaybackLoading = true) {
                            val resource =
                                fetchPlaybackResource(song, wantVideo).resource
                                    ?: throw IOException(getString(R.string.playback_unable_to_play_queued_track))
                            if (playbackReleased || !shouldCommit()) return@withQueueLoading false
                            player.prepareAndPlay(
                                song = song,
                                resource = resource,
                                positionMs = targetPosition(),
                                resumePlayback = desired.playing,
                                shouldCommit = { !playbackReleased && shouldCommit() },
                                positionMsProvider = ::targetPosition,
                            )
                        }
                    if (playbackReleased || !shouldCommit()) return@withContext
                    if (!started) throw IOException(getString(R.string.playback_unable_to_play_queued_track))
                    if (desired.playing) player.resume() else player.pause()
                    val hasVideo =
                        shouldActivateQueueVideoMode(
                            videoRequested = wantVideo,
                            resolvedResourceHasVideo = player.currentPlaybackResource.value?.hasVideo == true,
                        )
                    _isVideoModeActive.value = hasVideo
                    if (hasVideo) {
                        videoModeSongId = song.id
                        setVideoViewerVisible(true)
                    }
                } else {
                    if (abs(player.getRealtimePositionMs() - targetPosition()) > 150L) player.seekTo(targetPosition())
                    if (desired.playing) player.resume() else player.pause()
                }
                if (playbackReleased || !shouldCommit()) return@withContext
                appliedSyncSessionId = snapshot.sessionId
                appliedSyncTrackRevision = snapshot.trackRevision
                syncTargetLoaded = true
                scrobbleManager.setReportingEnabled(
                    externalReportingEnabled,
                    song,
                    player.isPlaying.value,
                    desired.scrobbleSession,
                )
                if (!isFiniteQueue && recommendationBootstrapJob == null && song != null) {
                    bootstrapRecommendations(recommendationSeedSongId ?: song.id)
                }
                savePlaybackState()
            }

            override suspend fun acknowledge(snapshot: DcPlaybackSnapshot) =
                withContext(Dispatchers.Main.immediate) {
                    if (!playbackReleased && syncTargetLoaded) {
                        appliedSyncSessionId = snapshot.sessionId
                        appliedSyncTrackRevision = snapshot.trackRevision
                    }
                }

            override suspend fun extendQueue(shouldCommit: () -> Boolean): DcLocalPlaybackState? =
                withContext(Dispatchers.Main.immediate) {
                    if (playbackReleased || !shouldCommit() || isFiniteQueue ||
                        AndroidDeviceConnect.manager.playbackSync.isFollowing
                    ) {
                        return@withContext null
                    }
                    extendRadioQueue { !playbackReleased && shouldCommit() }
                    if (!playbackReleased && shouldCommit()) snapshot() else null
                }

            override suspend fun setPlaying(playing: Boolean) =
                withContext(Dispatchers.Main.immediate) {
                    if (!playbackReleased) {
                        if (playing && syncTargetLoaded) player.resume() else player.pause()
                    }
                }

            override suspend fun setAudioOutputEnabled(enabled: Boolean) =
                withContext(Dispatchers.Main.immediate) {
                    if (!playbackReleased) player.setAudioOutputEnabled(enabled)
                }

            override suspend fun seekTo(positionMs: Long) =
                withContext(Dispatchers.Main.immediate) {
                    if (!playbackReleased) player.seekTo(positionMs)
                }

            override suspend fun setSpeed(speed: Float) =
                withContext(Dispatchers.Main.immediate) {
                    if (!playbackReleased) player.setPlaybackSpeed(speed)
                }

            override fun setExternalReportingEnabled(
                enabled: Boolean,
                session: DcScrobbleSession?,
            ) {
                val reportingChanged = externalReportingEnabled != enabled
                externalReportingEnabled = enabled
                if (reportingChanged) Logger.i(REPORTING_TAG, "platform reporting enabled=$enabled")
                player.setExternalReportingEnabled(enabled)
                val song = player.currentSong.value
                scrobbleManager.setReportingEnabled(enabled, song, player.isPlaying.value, session)
                if (!enabled) {
                    listeningSongId = null
                    lastListeningSong = null
                    listeningAccumulatedMs = 0L
                    listeningIsPlaying = false
                    DiscordRpcManager.clear()
                } else {
                    if (reportingChanged) {
                        listeningSongId = song?.id
                        lastListeningSong = song
                        listeningPlayStartMs = System.currentTimeMillis()
                        listeningAccumulatedMs = 0L
                        listeningIsPlaying = player.isPlaying.value
                    }
                    syncDiscordState()
                }
            }
        }

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.getBooleanExtra("internal_bind", false) == true) binder else super.onBind(intent)

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        playbackNetworkMonitor.start()

        setupNotificationChannel()
        setShowNotificationForIdlePlayer(SHOW_NOTIFICATION_FOR_IDLE_PLAYER_NEVER)

        val mediaNotificationProvider =
            PromotedMediaNotificationProvider(
                DefaultMediaNotificationProvider(this).apply {
                    setSmallIcon(R.drawable.ic_notification)
                },
            )
        setMediaNotificationProvider(mediaNotificationProvider)

        castManager =
            JvmCastManager(
                scope = serviceScope,
                mdnsDiscovery = AndroidMdnsCastDiscovery(this),
                localAddresses = ::castNetworkAddresses,
                appVersion = BuildConfig.APP_VERSION,
            )
        player = ExoPlaybackPlayer(this)
        automotiveLibrary = AutomotiveMediaLibrary(this, database)
        media3Player =
            MediaSessionPlayer(
                musicPlayer = player,
                repeatMode = _repeatMode,
                shuffleModeEnabled = _shuffleModeEnabled,
                remotePlaybackState = castManager.state,
                onRemotePlaybackChange = ::setCastPlayback,
                onRemoteStop = ::stopCastPlayback,
                onRemoteSeek = ::seekCastTo,
                onRemoteVolumeChange = ::setCastVolume,
                onQueueChanged = ::synchronizeMediaSessionQueue,
                mediaItemResolver = automotiveLibrary::resolveCachedSong,
                automotivePlaybackRequestGate = automotivePlaybackRequestGate,
                deviceConnectInterceptor = AndroidDeviceConnect::intercept,
            )
        scrobbleManager = ScrobbleManager(serviceScope)
        sleepTimerController =
            SleepTimerController(
                scope = serviceScope,
                player =
                    MusicSleepTimerPlayer(player) {
                        cancelAndroidCrossfade()
                        cancelNextTrackPreload()
                    },
                elapsedRealtimeMs = SystemClock::elapsedRealtime,
            )

        LastFM.initialize(BuildConfig.LASTFM_API_KEY, BuildConfig.LASTFM_SECRET)
        ScrobbleSessions
            .restorePersistedAccounts()

        setupMediaSession()
        observePlaybackEvents()
        observeCastState()
        observeListeningHistory()

        serviceScope.launch {
            restorePersistedPlayback()
            AndroidDeviceConnect.manager.playbackSync.attach(deviceConnectPlayback)
        }
        startPlaybackPersistence()
        startWidgetUpdates()
        observeSettingsChanges()

        Timber.tag(TAG).d("MusicService created backend=Media3")
    }

    private fun castNetworkAddresses(): List<InetAddress> {
        val connectivityManager = getSystemService(ConnectivityManager::class.java)
        val network = connectivityManager.activeNetwork ?: return emptyList()
        return connectivityManager
            .getLinkProperties(network)
            ?.linkAddresses
            ?.map { it.address }
            ?.filterNot { it.isAnyLocalAddress || it.isLoopbackAddress || it.isMulticastAddress }
            .orEmpty()
    }

    private fun observeCastState() {
        serviceScope.launch {
            var wasConnected = false
            var handledEndGeneration: Long? = null
            castManager.state.collect { state ->
                val suppressConnectionLoss = castDisconnectSuppression.onConnectionState(state.isConnected)
                val connectionLost = wasConnected && !state.isConnected && !suppressConnectionLoss
                wasConnected = state.isConnected
                if (!state.isConnected) {
                    handledEndGeneration = null
                }
                if (connectionLost) restoreLocalPlaybackAfterCast(state.positionMs, state.isPlaying)
                if (shouldHandleCastPlaybackEnd(state, handledEndGeneration)) {
                    handledEndGeneration = state.mediaGeneration
                    handlePlaybackCompletion()
                }
            }
        }
    }

    fun startCastDiscovery() = castManager.startDiscovery()

    fun stopCastDiscovery() = castManager.stopDiscovery()

    private fun canStartCast(): Boolean {
        val sync = AndroidDeviceConnect.manager.playbackSync
        val guest = AndroidListenTogetherManager.isGuestPlaybackLocked
        if (!guest && !sync.isActive) return true
        sync.reportError(if (guest) DcSyncError.NOT_ALLOWED else DcSyncError.CONFLICT)
        return false
    }

    fun castTo(device: CastDevice) {
        if (!canStartCast()) return
        val song = player.currentSong.value
        if (song == null) {
            castManager.showError(CastError.NO_MEDIA)
            return
        }
        serviceScope.launch {
            val resource = resolveCastResource(song)
            if (!canStartCast()) return@launch
            if (resource == null) {
                castManager.showError(CastError.UNSUPPORTED_STREAM)
                return@launch
            }
            val previousCastState = castManager.state.value.takeIf { it.isConnected }
            val position = previousCastState?.positionMs ?: player.getRealtimePositionMs()
            val playing = previousCastState?.isPlaying ?: player.isPlaying.value
            val duration = previousCastState?.durationMs?.takeIf { it > 0L } ?: player.duration.value
            val volume = previousCastState?.volume ?: player.volume.value
            if (previousCastState == null && playing) player.pause()
            previousCastState?.let { castDisconnectSuppression.beginReplacement() }
            val connected =
                try {
                    castManager.cast(
                        device = device,
                        media = CastMedia(song.title, song.previewThumbnailUrl, resource, duration),
                        positionMs = position,
                        autoplay = playing,
                        volume = volume,
                    )
                } finally {
                    previousCastState?.let {
                        castDisconnectSuppression.finishReplacement(
                            disconnected = !castManager.state.value.isConnected,
                        )
                    }
                }
            if (!connected) restoreLocalPlaybackAfterCast(position, playing)
        }
    }

    private suspend fun resolveCastResource(song: SongItem): PlaybackResource? =
        player.currentPlaybackResource.value?.takeIf {
            it.videoId == song.id && !it.isSabr && it.contentLengthBytes != null && it.mimeType != null
        } ?: withContext(Dispatchers.IO) {
            runCatching {
                streamResolver.resolve(
                    song.id,
                    song.toAndroidContentHints(wantVideo = false).copy(
                        playbackClientOverrideId = null,
                        sabrFirst = false,
                    ),
                    AudioQuality.AUTO,
                    sourceSong = song,
                )
            }.getOrNull()
        }

    fun disconnectCast() {
        serviceScope.launch {
            val remoteState = castManager.state.value
            castDisconnectSuppression.beginExplicitDisconnect()
            try {
                castManager.disconnect()
            } finally {
                castDisconnectSuppression.finishExplicitDisconnect(
                    disconnected = !castManager.state.value.isConnected,
                )
            }
            restoreLocalPlaybackAfterCast(remoteState.positionMs, remoteState.isPlaying)
        }
    }

    private fun restoreLocalPlaybackAfterCast(
        positionMs: Long,
        resumePlayback: Boolean,
    ) {
        if (player.retryPendingQueuePlayback(positionMs, resumePlayback)) return
        player.seekTo(positionMs)
        if (resumePlayback) player.resume() else player.pause()
    }

    fun toggleCastPlayback() = setCastPlayback(!castManager.state.value.isPlaying)

    fun setCastPlayback(playing: Boolean) {
        serviceScope.launch { if (playing) castManager.play() else castManager.pause() }
    }

    fun stopCastPlayback() {
        serviceScope.launch { castManager.stop() }
    }

    fun seekCastTo(positionMs: Long) {
        serviceScope.launch { castManager.seekTo(positionMs) }
    }

    fun setCastVolume(volume: Float) {
        serviceScope.launch { castManager.setVolume(volume) }
    }

    private fun observeSettingsChanges() {
        serviceScope.launch {
            snapshotFlow { Settings.shared.enableDiscordIntegration }
                .collectLatest { enabled ->
                    if (!enabled) {
                        DiscordRpcManager.clear()
                        return@collectLatest
                    }
                    while (isActive) {
                        syncDiscordState()
                        delay(30_000.milliseconds)
                    }
                }
        }
    }

    private fun setupNotificationChannel() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                "playback",
                getString(R.string.playback_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun setupMediaSession() {
        val sessionActivityPendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    action = ACTION_OPEN_PLAYER
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        mediaSession =
            MediaLibrarySession
                .Builder(this, media3Player!!, AutomotiveSessionCallback())
                .setSessionActivity(sessionActivityPendingIntent)
                .setMediaButtonPreferences(ImmutableList.of(createLikeButton()))
                .build()
                .also(::addSession)

        serviceScope.launch {
            val shuffleLabel = getString(SharedRes.string.sharedShuffle)
            val startRadioLabel = getString(SharedRes.string.sharedStartRadio)
            combine(player.currentSong, SongLikeState.likedSongsFlow, player.shuffleEnabled) { song, _, shuffleEnabled ->
                Triple(song?.id, song?.id?.let(SongLikeState::isLiked), shuffleEnabled)
            }.distinctUntilChanged().collect {
                mediaSession?.setMediaButtonPreferences(
                    ImmutableList.of(
                        createLikeButton(),
                        createShuffleButton(shuffleLabel),
                        createRadioButton(startRadioLabel),
                    ),
                )
            }
        }
    }

    private fun observePlaybackEvents() {
        serviceScope.launch {
            releaseIdleTokenProvider(player.wantsPlaybackState, isPlaybackLoading, tokenProvider)
        }
        serviceScope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                if (isPlaying) {
                    Settings.shared.pendingContinuePlayback = false
                }
                scrobbleManager.onPlayerStateChanged(isPlaying, player.currentSong.value)
                updateWidgetsSnapshot()
                if (Settings.shared.enableDiscordIntegration) {
                    syncDiscordState()
                }
            }
        }

        serviceScope.launch {
            player.currentSong.collectLatest { song ->
                if ((_isVideoModeActive.value || _isVideoModeResolving.value) && song?.id != videoModeSongId) {
                    clearVideoMode(resetViewerPreference = false)
                }
                updateWidgetsSnapshot()
                if (song != null && Settings.shared.enableDiscordIntegration) {
                    syncDiscordState()
                }
                if (song?.canSwitchToMusicVideo == true) {
                    player.isPlaying.first { it }
                    if (player.currentSong.value?.id == song.id) {
                        Timber.tag(MUSIC_VIDEO_TAG).d("resource prefetch start videoId=%s", song.id)
                        fetchPlaybackResource(song, wantVideo = true)
                    }
                }
            }
        }

        serviceScope.launch {
            player.queuePlaybackRequests.collectLatest { request ->
                try {
                    playQueueRequest(request)
                } finally {
                    player.finishPlaybackTransition(request.requestId)
                }
            }
        }

        serviceScope.launch {
            player.streamFailure.collectLatest { request ->
                try {
                    handleStreamFailure(request.failure)
                } finally {
                    player.finishPlaybackRecovery(request.transitionId)
                }
            }
        }

        serviceScope.launch {
            player.onEOFPlaybackInstance.collect(::handlePlaybackCompletion)
        }
        serviceScope.launch {
            combine(
                player.currentPosition,
                player.currentMediaItemIndex,
                player.songQueue,
                repeatMode,
            ) { position, currentIndex, queue, repeatMode ->
                val nextVideoId = nextQueuedIndex(queue.size, currentIndex, repeatMode, playlistPage?.hasMore == true)?.let { queue[it].id }
                val preloadToken = nextTrackPreloadToken
                NextTrackPreloadTrigger(
                    currentPlaybackInstanceId = player.currentPlaybackInstanceId,
                    nextVideoId = nextVideoId,
                    shouldPreload =
                        shouldPreloadNextTrack(
                            position,
                            nextVideoId,
                            repeatMode,
                            sleepTimerController.isStopAfterCurrentSong,
                        ),
                    hasValidPreload =
                        preloadToken != null &&
                            preloadToken.videoId == nextVideoId &&
                            nextTrackPreloadExpectedInstanceId == player.currentPlaybackInstanceId &&
                            player.isPreloadedPlaybackActive(preloadToken),
                )
            }.distinctUntilChanged()
                .collectLatest { trigger ->
                    if (trigger.shouldPreload && trigger.nextVideoId != null) {
                        if (!trigger.hasValidPreload) {
                            if (nextTrackPreloadToken != null) cancelNextTrackPreload()
                            delay(NEXT_TRACK_PRELOAD_SETTLE_DELAY_MS.milliseconds)
                            scheduleNextTrackPreload(trigger)
                        }
                    } else if (nextTrackPreloadToken != null || nextTrackPreloadJob?.isActive == true) {
                        cancelNextTrackPreload()
                    }
                }
        }

        serviceScope.launch {
            combine(
                player.currentPosition,
                player.duration,
                player.isPlaying,
            ) { position, duration, isPlaying ->
                Triple(position, duration, isPlaying)
            }.collect { (position, duration, isPlaying) ->
                val crossfadeDurationMs =
                    (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L)
                val queue = player.songQueue.value
                val next =
                    nextQueuedIndex(queue.size, player.currentMediaItemIndex.value, repeatMode.value, playlistPage?.hasMore == true)
                        ?.let(queue::getOrNull)
                        ?: return@collect
                val current = player.currentSong.value
                val isGapless =
                    Settings.shared.crossfadeGapless &&
                        current?.album != null &&
                        next.album != null &&
                        current.album == next.album
                if (
                    shouldStartAndroidCrossfade(
                        playbackPositionMs = position,
                        durationMs = duration,
                        crossfadeDurationMs = crossfadeDurationMs,
                        isPlaying = isPlaying,
                        crossfadeEnabled = Settings.shared.crossfadeEnabled,
                        isCrossfading = isCrossfading,
                        repeatMode = repeatMode.value,
                        isGapless = isGapless,
                        stopAfterCurrentSong = sleepTimerController.isStopAfterCurrentSong,
                    )
                ) {
                    startAndroidCrossfade()
                }
            }
        }

        serviceScope.launch {
            combine(
                player.currentMediaItemIndex,
                player.songQueue,
            ) { currentIndex, queue ->
                val currentSongId = queue.getOrNull(currentIndex)?.id
                val targetIds = upcomingPreCacheTracks(queue, currentIndex, QUEUE_PRE_CACHE_LIMIT).map { it.id }
                Triple(currentIndex, currentSongId, targetIds)
            }.distinctUntilChanged()
                .collect { (_, currentSongId, targetIds) ->
                    if (currentSongId != null && targetIds.isNotEmpty()) {
                        scheduleQueuePreCache(queueSessionId)
                    }
                }
        }

        serviceScope.launch {
            snapshotFlow { Pair(Settings.shared.autoLoadMore, Settings.shared.maxSongCacheSize) }
                .distinctUntilChanged()
                .collect { (autoLoad, cacheSize) ->
                    if (!autoLoad || cacheSize == 0) {
                        cancelSongCache()
                    } else {
                        scheduleQueuePreCache(queueSessionId)
                    }
                }
        }

        serviceScope.launch {
            combine(
                player.currentMediaItemIndex,
                player.songQueue,
                repeatMode,
            ) { currentIndex, queue, repeatMode ->
                AutoLoadMoreTrigger(
                    sessionId = queueSessionId,
                    currentIndex = currentIndex,
                    queueSize = queue.size,
                    currentSongId = queue.getOrNull(currentIndex)?.id,
                    shouldLoadMore =
                        shouldAutoLoadMore(
                            currentIndex = currentIndex,
                            queue = queue,
                            autoLoadMore = Settings.shared.autoLoadMore,
                            repeatMode = repeatMode,
                            disableLoadMoreWhenRepeatAll = Settings.shared.disableLoadMoreWhenRepeatAll,
                        ),
                )
            }.distinctUntilChanged()
                .collectLatest { trigger ->
                    if (playlistPage?.hasMore == true) {
                        if (shouldLoadPlaylistPage(trigger.currentIndex, trigger.queueSize)) schedulePlaylistPage()
                    } else if (trigger.shouldLoadMore && trigger.currentSongId != null) {
                        scheduleAutoLoadMore(trigger)
                    }
                }
        }
        serviceScope.launch {
            combine(player.currentPosition, player.currentPlaybackResource, player.currentSong) { position, resource, song ->
                Triple(position, resource, song)
            }.collectLatest { (position, resource, song) ->
                val requestId = player.latestQueuePlaybackRequestId
                if (
                    position >= HEALTHY_PLAYBACK_THRESHOLD_MS &&
                    resource != null &&
                    song != null &&
                    requestId !in healthyQueueRequestIds
                ) {
                    healthyQueueRequestIds += requestId
                    while (healthyQueueRequestIds.size > MAX_HEALTHY_REQUEST_HISTORY) {
                        healthyQueueRequestIds.remove(healthyQueueRequestIds.first())
                    }
                    withContext(Dispatchers.IO) {
                        streamResolver.reportPlaybackSuccess(
                            profileId = resource.profileId,
                            hints = song.toAndroidContentHints(wantVideo = Settings.shared.videoViewerVisible),
                        )
                    }
                }
            }
        }
    }

    private fun observeListeningHistory() {
        serviceScope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                if (!externalReportingEnabled) return@collectLatest
                if (isPlaying && !listeningIsPlaying) {
                    listeningPlayStartMs = System.currentTimeMillis()
                    listeningIsPlaying = true
                } else if (!isPlaying && listeningIsPlaying) {
                    listeningAccumulatedMs += (System.currentTimeMillis() - listeningPlayStartMs).coerceAtLeast(0L)
                    listeningIsPlaying = false
                }
            }
        }
        serviceScope.launch {
            player.currentSong.collectLatest { song ->
                if (!externalReportingEnabled) return@collectLatest
                val previous = lastListeningSong
                val previousSongId = listeningSongId
                val previousPlayTime =
                    if (previousSongId != null) {
                        var totalPlayTime = listeningAccumulatedMs
                        if (listeningIsPlaying) {
                            totalPlayTime += (System.currentTimeMillis() - listeningPlayStartMs).coerceAtLeast(0L)
                        }
                        totalPlayTime
                    } else {
                        null
                    }
                if (previous != null && previousSongId != null && previousPlayTime != null) {
                    serviceScope.launch { recordLocalPlayIfQualified(previous, previousPlayTime) }
                }
                lastListeningSong = song
                listeningSongId = song?.id
                listeningAccumulatedMs = 0L
                listeningPlayStartMs = System.currentTimeMillis()
            }
        }
    }

    private suspend fun recordLocalPlayIfQualified(
        song: SongItem,
        playTimeMs: Long,
    ) {
        val minDurationMs = (Settings.shared.historyDuration * 1000).toLong()
        if (!externalReportingEnabled || playTimeMs < minDurationMs || Settings.shared.pauseListenHistory) return
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                historyRepository.recordLocalPlay(song, playTimeMs)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
            throw error
        }
    }

    private suspend fun handleStreamFailure(failure: PlaybackFailure) {
        cancelAndroidCrossfade()
        cancelNextTrackPreload()
        Timber.tag(TAG).e("Playback failure stage=%s category=%s", failure.stage, failure.category)
        val song = player.currentSong.value ?: return
        val videoId = failure.videoId ?: song.id
        val failedPlaybackInstanceId = failure.playbackInstanceId ?: return
        val queueRequestId = player.latestQueuePlaybackRequestId
        if (
            videoId != song.id ||
            failedPlaybackInstanceId != player.currentPlaybackInstanceId
        ) {
            return
        }
        if (!failure.isMediaSourceFailure) {
            player.finishInterruptedPlayback(failedPlaybackInstanceId, failure.playbackPositionMs)
            return
        }

        if (streamRecoveryVideoId != videoId) {
            streamRecoveryVideoId = videoId
            streamRecoveryBudget = PlaybackRecoveryBudget.starting(SystemClock.elapsedRealtime())
        }

        val hints = song.toAndroidContentHints(wantVideo = Settings.shared.videoViewerVisible)
        var failedResource = player.currentPlaybackResource.value
        var lastFailure = failure.cause ?: IllegalStateException(failure.message)
        var lastHttpStatusCode = failure.httpStatusCode ?: lastFailure.findMedia3HttpStatusCode()
        var failureCategory =
            failure.category.takeUnless { it == PlaybackFailureCategory.UNKNOWN }
                ?: lastHttpStatusCode?.let(PlaybackFailureClassifier::fromHttpStatus)
                ?: PlaybackFailureClassifier.fromThrowable(lastFailure)
        var budget = streamRecoveryBudget ?: PlaybackRecoveryBudget.starting(SystemClock.elapsedRealtime())
        PlaybackEventLog.warn(
            kind = PlaybackEventKind.RECOVERY,
            message = "Android playback recovery started.",
            videoId = videoId,
            clientName = failedResource?.clientName,
            profileId = failedResource?.profileId,
            details = failure.toPlaybackLogDetails(),
            error = failure.cause,
        )
        while (
            budget.canStart(SystemClock.elapsedRealtime()) &&
            player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
            player.latestQueuePlaybackRequestId == queueRequestId &&
            player.currentSong.value?.id == videoId
        ) {
            val decision =
                PlaybackRecoveryPolicy.decide(
                    category = failureCategory,
                    budget = budget,
                    nowMs = SystemClock.elapsedRealtime(),
                )
            budget = decision.budget
            if (decision.action == PlaybackRecoveryAction.NONE) break
            PlaybackEventLog.info(
                kind = PlaybackEventKind.RECOVERY,
                message = "Trying Android playback recovery action ${decision.action}.",
                videoId = videoId,
                clientName = failedResource?.clientName,
                profileId = failedResource?.profileId,
                details =
                    mapOf(
                        "recoveryAction" to decision.action.name,
                        "failureCategory" to failureCategory.name,
                        "httpStatus" to (lastHttpStatusCode?.toString() ?: "unknown"),
                        "attemptsRemaining" to budget.attemptsRemaining.toString(),
                        "requestsRemaining" to budget.requestsRemaining.toString(),
                    ),
            )

            failedResource
                ?.takeIf {
                    decision.action == PlaybackRecoveryAction.RETRY_CLIENT ||
                        failureCategory == PlaybackFailureCategory.CDN_FORBIDDEN ||
                        failureCategory == PlaybackFailureCategory.SABR_PROTOCOL ||
                        failureCategory == PlaybackFailureCategory.SABR_ATTESTATION
                }?.let { resource ->
                    streamResolver.reportPlaybackFailure(
                        videoId = videoId,
                        clientName = resource.clientName,
                        responseCode = lastHttpStatusCode ?: lastFailure.findPlaybackHttpStatusCode(),
                        profileId = resource.profileId,
                        hints = hints,
                        category = failureCategory,
                    )
                }

            val recoveryResource =
                recoverPlaybackResource(
                    action = decision.action,
                    currentResource = failedResource,
                    videoId = videoId,
                    hints = hints,
                    sourceSong = song,
                    budget = budget,
                )
            budget = recoveryResource.budget
            streamRecoveryBudget = budget
            val freshResource = recoveryResource.resource
            if (freshResource == null) {
                lastFailure = recoveryResource.failure ?: lastFailure
                break
            }

            var prepareFailure: Throwable? = null
            val recovered =
                player.prepareAndPlay(
                    song = song,
                    resource = freshResource,
                    positionMs = failure.playbackPositionMs,
                    resumePlayback = failure.resumePlayback,
                    shouldCommit = {
                        player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
                            player.latestQueuePlaybackRequestId == queueRequestId &&
                            player.currentSong.value?.id == videoId
                    },
                    onPrepareFailure = { prepareFailure = it },
                    recoveryPlaybackInstanceId = failedPlaybackInstanceId,
                )
            if (recovered) {
                PlaybackEventLog.info(
                    kind = PlaybackEventKind.RECOVERY,
                    message = "Android playback recovered.",
                    videoId = videoId,
                    clientName = freshResource.clientName,
                    profileId = freshResource.profileId,
                    details =
                        mapOf(
                            "recoveryAction" to decision.action.name,
                            "playbackPositionMs" to failure.playbackPositionMs.toString(),
                            "transport" to if (freshResource.isSabr) "SABR" else "Direct",
                        ),
                )
                streamRecoveryBudget = null
                return
            }

            failedResource = freshResource
            lastFailure = prepareFailure ?: IllegalStateException("Refreshed stream could not be prepared")
            lastHttpStatusCode = lastFailure.findMedia3HttpStatusCode() ?: lastFailure.findPlaybackHttpStatusCode()
            failureCategory =
                lastHttpStatusCode?.let(PlaybackFailureClassifier::fromHttpStatus)
                    ?: PlaybackFailureClassifier.fromThrowable(lastFailure)
        }

        if (
            player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
            player.latestQueuePlaybackRequestId == queueRequestId &&
            player.currentSong.value?.id == videoId
        ) {
            Timber.tag(TAG).e("Stream recovery exhausted type=%s", lastFailure::class.simpleName)
            PlaybackEventLog.error(
                kind = PlaybackEventKind.RECOVERY,
                message = "Android playback recovery exhausted.",
                videoId = videoId,
                clientName = failedResource?.clientName,
                profileId = failedResource?.profileId,
                details =
                    mapOf(
                        "failureCategory" to failureCategory.name,
                        "httpStatus" to (lastHttpStatusCode?.toString() ?: "unknown"),
                        "attemptsRemaining" to budget.attemptsRemaining.toString(),
                        "requestsRemaining" to budget.requestsRemaining.toString(),
                    ),
                error = lastFailure,
            )
            player.finishInterruptedPlayback(failedPlaybackInstanceId, failure.playbackPositionMs)
            streamRecoveryBudget = null
            advanceQueueAfterCurrent()
        }
    }

    private suspend fun recoverPlaybackResource(
        action: PlaybackRecoveryAction,
        currentResource: PlaybackResource?,
        videoId: String,
        hints: ContentHints,
        sourceSong: SongItem,
        budget: PlaybackRecoveryBudget,
    ): RecoveryResourceResult {
        if (action == PlaybackRecoveryAction.RETRY_SAME_URL || action == PlaybackRecoveryAction.REBUILD_RENDERER) {
            return RecoveryResourceResult(currentResource, budget)
        }
        if (budget.requestsRemaining <= 0) return RecoveryResourceResult(null, budget)

        when (action) {
            PlaybackRecoveryAction.REFRESH_TOKEN -> streamResolver.invalidateAttestation()
            PlaybackRecoveryAction.RELOAD_PLAYER_CONFIG -> streamResolver.refreshPlayerConfigAfterStreamRejection()
            PlaybackRecoveryAction.INVALIDATE_NETWORK -> streamResolver.invalidateNetworkScope(PlaybackNetworkStateStore.current)
            else -> Unit
        }

        val nextBudget = budget.consumeRequest()
        return try {
            val resource =
                withContext(Dispatchers.IO) {
                    streamResolver.refresh(videoId, hints, AudioQuality.AUTO, sourceSong = sourceSong)
                }
            RecoveryResourceResult(resource, nextBudget)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to refresh stream type=%s", e::class.simpleName)
            RecoveryResourceResult(
                PlaybackRecoveryPolicy.retainCurrentResourceAfterFailedRefresh(action, currentResource),
                nextBudget,
                e,
            )
        }
    }

    private suspend fun playQueueRequest(request: QueuePlaybackRequest) {
        cancelAndroidCrossfade()
        cancelNextTrackPreload()
        val remoteState = castManager.state.value.takeIf { it.isConnected }
        clearVideoMode(resetViewerPreference = false)
        val sessionId = queueSessionId
        var resumePlayback = request.resumePlayback
        if (remoteState != null) {
            val resource = withQueueLoading(isPlaybackLoading = true) { resolveCastResource(request.song) }
            if (!isCurrentQueueRequest(sessionId, request)) return
            if (resource == null) castManager.showError(CastError.UNSUPPORTED_STREAM)
            val remoteAutoplay = remoteState.isPlaying || remoteState.hasEnded
            when (
                routeCastQueueReplacement(
                    suppression = castDisconnectSuppression,
                    isCurrentRequest = { isCurrentQueueRequest(sessionId, request) },
                    isConnected = { castManager.state.value.isConnected },
                    replace = {
                        resource != null &&
                            castManager.replaceMedia(
                                media =
                                    CastMedia(
                                        request.song.title,
                                        request.song.previewThumbnailUrl,
                                        resource,
                                        player.duration.value,
                                    ),
                                positionMs = request.positionMs,
                                autoplay = remoteAutoplay,
                                volume = remoteState.volume,
                            )
                    },
                    disconnect = { castManager.disconnect() },
                    onFailure = { error ->
                        Timber.tag(TAG).w("Cast queue replacement failed type=%s", error::class.simpleName)
                    },
                )
            ) {
                CastQueueReplacementResult.REMOTE -> {
                    streamRecoveryVideoId = null
                    streamRecoveryBudget = null
                    if ((!isFiniteQueue || Settings.shared.autoLoadMore) && recommendationBootstrapJob == null) {
                        bootstrapRecommendations(recommendationSeedSongId ?: request.song.id)
                    }
                    return
                }

                CastQueueReplacementResult.STALE -> {
                    return
                }

                CastQueueReplacementResult.LOCAL -> {
                    resumePlayback = remoteAutoplay
                }
            }
        }
        val wantVideo =
            shouldRequestQueueVideo(
                isVideoSong = request.song.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = request.song.isLocal || request.song.id.startsWith("local_"),
                isPodcast = request.song.isPodcast,
            )
        val hints = request.song.toAndroidContentHints(wantVideo = wantVideo)
        val targetPosition =
            (pendingRestorePositionMs?.takeIf { request.song.id == restoredSongId } ?: request.positionMs).coerceAtLeast(0L)
        pendingRestorePositionMs = null
        restoredSongId = null
        var errorReason: String? = null
        var playbackFailure: Throwable? = null
        val started =
            withQueueLoading(isPlaybackLoading = true) {
                val result = fetchPlaybackResource(request.song, wantVideo = wantVideo)
                errorReason = result.errorReason
                playbackFailure = result.failure
                var resource = result.resource ?: return@withQueueLoading false
                var budget = PlaybackRecoveryBudget.starting(SystemClock.elapsedRealtime())
                while (budget.canStart(SystemClock.elapsedRealtime())) {
                    if (!isCurrentQueueRequest(sessionId, request)) return@withQueueLoading false
                    var prepareFailure: Throwable? = null
                    if (wantVideo && resource.hasVideo) {
                        videoModeSongId = request.song.id
                    }
                    if (
                        player.prepareAndPlay(
                            song = request.song,
                            resource = resource,
                            positionMs = targetPosition,
                            resumePlayback = resumePlayback,
                            shouldCommit = { isCurrentQueueRequest(sessionId, request) },
                            onPrepareFailure = { prepareFailure = it },
                        )
                    ) {
                        return@withQueueLoading true
                    }
                    if (!isCurrentQueueRequest(sessionId, request)) return@withQueueLoading false

                    val currentFailure = prepareFailure ?: IllegalStateException("Prepared stream could not start")
                    playbackFailure = currentFailure
                    val httpStatusCode =
                        currentFailure.findMedia3HttpStatusCode() ?: currentFailure.findPlaybackHttpStatusCode()
                    val category =
                        httpStatusCode?.let(PlaybackFailureClassifier::fromHttpStatus)
                            ?: PlaybackFailureClassifier.fromThrowable(currentFailure)
                    val decision =
                        PlaybackRecoveryPolicy.decide(
                            category = category,
                            budget = budget,
                            nowMs = SystemClock.elapsedRealtime(),
                        )
                    budget = decision.budget
                    val action = decision.action
                    if (action == PlaybackRecoveryAction.NONE) break

                    if (
                        currentFailure.isMediaTransportFailure() &&
                        (
                            category == PlaybackFailureCategory.CDN_FORBIDDEN ||
                                category == PlaybackFailureCategory.SABR_PROTOCOL ||
                                category == PlaybackFailureCategory.SABR_ATTESTATION
                        )
                    ) {
                        streamResolver.reportPlaybackFailure(
                            videoId = request.song.id,
                            clientName = resource.clientName,
                            responseCode = httpStatusCode,
                            profileId = resource.profileId,
                            hints = hints,
                            category = category,
                        )
                    }
                    val recovery =
                        recoverPlaybackResource(
                            action = action,
                            currentResource = resource,
                            videoId = request.song.id,
                            hints = hints,
                            sourceSong = request.song,
                            budget = budget,
                        )
                    budget = recovery.budget
                    resource = recovery.resource ?: run {
                        playbackFailure = recovery.failure ?: currentFailure
                        errorReason = recovery.failure?.message
                        return@withQueueLoading false
                    }
                }
                false
            }

        if (!isCurrentQueueRequest(sessionId, request)) return
        if (!started) {
            PlaybackEventLog.error(
                kind = PlaybackEventKind.PLAYER,
                message = "Android queue playback could not start.",
                videoId = request.song.id,
                details =
                    mapOf(
                        "requestedVideo" to wantVideo.toString(),
                        "playbackPositionMs" to targetPosition.toString(),
                    ),
                error = playbackFailure,
            )
            showPlaybackErrorToast(
                errorReason ?: getString(R.string.playback_unable_to_play_queued_track),
            )
            return
        }

        streamRecoveryVideoId = null
        streamRecoveryBudget = null
        val hasVideo =
            shouldActivateQueueVideoMode(
                videoRequested = wantVideo,
                resolvedResourceHasVideo = player.currentPlaybackResource.value?.hasVideo == true,
            )
        _isVideoModeActive.value = hasVideo
        syncTargetLoaded = true
        AndroidDeviceConnect.manager.playbackSync.localStateChanged(trackChanged = true)
        videoModeSongId = request.song.id.takeIf { hasVideo }
        setVideoViewerVisible(hasVideo)
        if ((!isFiniteQueue || Settings.shared.autoLoadMore) && recommendationBootstrapJob == null) {
            bootstrapRecommendations(recommendationSeedSongId ?: request.song.id)
        }
    }

    private fun isCurrentQueueRequest(
        sessionId: Long,
        request: QueuePlaybackRequest,
    ): Boolean =
        sessionId == queueSessionId &&
            player.latestQueuePlaybackRequestId == request.requestId &&
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value)
                ?.id == request.song.id

    private fun Throwable.isMediaTransportFailure(): Boolean {
        if (findSabrProtocolException() != null) return true
        val visited = mutableSetOf<Throwable>()
        var current: Throwable? = this
        while (current != null && visited.add(current)) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }

    private fun createLikeButton(): CommandButton {
        val song = player.currentSong.value
        val isLiked = song?.id?.let(SongLikeState::isLiked) == true
        return CommandButton
            .Builder(if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED)
            .setDisplayName(getString(if (isLiked) R.string.remove_from_favorites else R.string.add_to_favorites))
            .setSessionCommand(MediaSessionConstants.CommandToggleLike)
            .setEnabled(song != null)
            .build()
    }

    private fun createShuffleButton(label: String): CommandButton =
        CommandButton
            .Builder(if (player.isShuffleEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF)
            .setDisplayName(label)
            .setSessionCommand(MediaSessionConstants.CommandToggleShuffle)
            .setEnabled(player.currentSong.value != null)
            .build()

    private fun createRadioButton(label: String): CommandButton =
        CommandButton
            .Builder(CommandButton.ICON_RADIO)
            .setDisplayName(label)
            .setSessionCommand(MediaSessionConstants.CommandToggleStartRadio)
            .setEnabled(player.currentSong.value != null)
            .build()

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.getStringExtra(EXTRA_WIDGET_COMMAND_TOKEN) == WIDGET_COMMAND_TOKEN) {
            when (intent.action) {
                MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
                    if (media3Player?.playWhenReady == true) media3Player?.pause() else media3Player?.play()
                }

                MusicWidgetReceiver.ACTION_LIKE -> {
                    toggleFavorite()
                }

                MusicWidgetReceiver.ACTION_NEXT -> {
                    media3Player?.seekToNext()
                }

                MusicWidgetReceiver.ACTION_PREVIOUS -> {
                    media3Player?.seekToPrevious()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun toggleFavorite() {
        val song = player.currentSong.value ?: return
        SongLikeState.toggleLike(song)
        updateWidgetsNow()
    }

    private fun startWidgetUpdates() {
        serviceScope.launch {
            combine(player.currentSong, player.isPlaying, player.duration) { _, _, _ -> }
                .collectLatest { updateWidgetsSnapshot() }
        }
    }

    private fun updateWidgetsNow() {
        serviceScope.launch { updateWidgetsSnapshot() }
    }

    private suspend fun updateWidgetsSnapshot() {
        val song = player.currentSong.value ?: return
        widgetManager.updateWidgets(
            title = song.title,
            artist = song.artists.joinToString { it.name },
            artworkUri = song.thumbnail,
            isPlaying = player.isPlaying.value,
            isLiked = SongLikeState.isLiked(song.id),
            duration = player.duration.value,
            currentPosition = player.currentPosition.value,
        )
    }

    private fun startPlaybackPersistence() {
        serviceScope.launch(Dispatchers.IO) {
            for (request in playbackPersistenceRequests) {
                playbackPersistenceWriter.write(request)
            }
        }
        serviceScope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                savePlaybackState()
                while (isPlaying) {
                    delay(PLAYBACK_PERSISTENCE_INTERVAL_MS.milliseconds)
                    savePlaybackState()
                }
            }
        }
        serviceScope.launch {
            combine(player.queueSnapshots, repeatMode) { queue, repeat -> queue to repeat }
                .distinctUntilChanged()
                .collect { savePlaybackState() }
        }
        serviceScope.launch {
            snapshotFlow { Settings.shared.persistentQueue }
                .distinctUntilChanged()
                .collect { savePlaybackStateSync() }
        }
    }

    private fun buildPersistPlayerState(): PersistPlayerState? {
        if (!Settings.shared.persistentQueue || restoringPersistedPlayback) return null
        val queue = player.queueSnapshot()
        if (queue.displayedItems.isEmpty()) return null
        val currentIndex = queue.currentIndex.coerceIn(queue.displayedItems.indices)
        val persistedQueue = queue.copy(currentIndex = currentIndex)

        return PersistPlayerState(
            playWhenReady = player.isPlaying.value,
            currentMediaItemIndex = currentIndex,
            currentPosition = player.currentPosition.value,
            queueSongs = persistedQueue.displayedItems,
            queueSnapshot = persistedQueue,
            playbackState = if (player.isPlaying.value) 3 else 1,
            repeatMode = repeatMode.value,
            shuffleModeEnabled = persistedQueue.isShuffled,
            volume = 1.0f,
            queueTitle = _queueTitle.value,
            radioQueueSeedSongId = recommendationSeedSongId,
            radioQueueFinite = isFiniteQueue,
            radioQueue = isRadioQueue,
            queueSessionId = queueSessionId.takeIf { isRadioQueue },
            radioQueueChips =
                _queueChips.value.map { chip ->
                    PersistRadioQueueChip(chip.id, chip.title, chip.playlistId, chip.params, chip.isSelected)
                },
            radioQueueSelectedChipId = _queueChips.value.firstOrNull { it.isSelected }?.id,
            radioQueueContinuation = radioQueueContinuation,
            radioQueuePlaylistId = radioQueuePlaylistId,
            radioQueueParams = radioQueueParams,
        )
    }

    private fun savePlaybackState() {
        if (restoringPersistedPlayback && Settings.shared.persistentQueue) return
        playbackPersistenceRequests.trySend(playbackPersistenceWriter.request(buildPersistPlayerState()))
    }

    private fun savePlaybackStateSync() {
        if (restoringPersistedPlayback && Settings.shared.persistentQueue) return
        playbackPersistenceWriter.writeCurrent(buildPersistPlayerState())
    }

    private suspend fun restorePersistedPlayback() {
        if (!Settings.shared.persistentQueue) {
            Settings.shared.pendingContinuePlayback = false
            return
        }
        val raw = Settings.shared.persistentPlaybackState
        if (raw.isBlank()) {
            Settings.shared.pendingContinuePlayback = false
            return
        }
        val expectedQueueSessionId = queueSessionId
        restoringPersistedPlayback = true
        try {
            val persistedState =
                withContext(Dispatchers.Default) {
                    playbackPersistenceJson.decodeFromString(PersistPlayerState.serializer(), raw)
                }
            val restoreModes = Settings.shared.rememberShuffleAndRepeat
            val (state, restoredQueue) =
                persistedState.restoredPlaybackState(restoreModes, BlockedContent.snapshot()::isBlocked)
            val restoredSongs = restoredQueue.displayedItems
            if (restoredSongs.isEmpty()) {
                Settings.shared.pendingContinuePlayback = false
                return
            }
            var restored = false
            synchronized(queueSessionLock) {
                if (queueSessionId != expectedQueueSessionId || player.songQueue.value.isNotEmpty()) return@synchronized
                val restoredSeed =
                    restoredQueue.originalItems.firstOrNull { !it.queueSourceTitle.isRecommendationGeneratedQueueSource() }
                        ?: restoredSongs.getOrNull(restoredQueue.currentIndex)
                val restoredMix = restoredQueue.originalItems.any { it.queueSourceTitle.isAutoMixQueueSource() }
                resetQueueSession(
                    seedSongId = state.radioQueueSeedSongId ?: restoredSeed?.id,
                    queueTitle =
                        state.queueTitle ?: restoredSeed?.title?.takeIf { restoredMix }?.let { getString(R.string.song_mix_title, it) },
                    finite = state.radioQueueFinite ?: !restoredMix,
                    sessionId = state.queueSessionId,
                )
                val restoredPosition = state.currentPosition
                pendingRestorePositionMs = restoredPosition.takeIf { it > 0L }
                restoredSongId = restoredSongs.getOrNull(restoredQueue.currentIndex)?.id
                isRadioQueue = state.radioQueue || restoredMix
                radioQueueContinuation = state.radioQueueContinuation
                radioQueuePlaylistId = state.radioQueuePlaylistId
                radioQueueParams = state.radioQueueParams
                _queueChips.value =
                    state.radioQueueChips.map { chip ->
                        RadioQueueChip(
                            chip.id,
                            chip.title,
                            chip.playlistId,
                            chip.params,
                            state.radioQueueSelectedChipId?.let { it == chip.id } ?: chip.isSelected,
                        )
                    }
                queuedSongIds.addAll(restoredSongs.map(SongItem::id))
                Settings.shared.androidMiniPlayerVisible = true
                player.setQueue(
                    songs = restoredSongs,
                    startIndex = restoredQueue.currentIndex,
                    startPlaying = false,
                )
                player.restoreQueue(restoredQueue)
                _shuffleModeEnabled.value = player.isShuffleEnabled
                _repeatMode.value = if (restoreModes) state.repeatMode else Player.REPEAT_MODE_OFF
                player.seekTo(restoredPosition)
                restored = true
            }
            if (restored) {
                Settings.shared.pendingContinuePlayback = Settings.shared.promptContinuePlayback
                updateWidgetsSnapshot()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to restore playback")
            Settings.shared.pendingContinuePlayback = false
        } finally {
            restoringPersistedPlayback = false
        }
    }

    private fun resetQueueSession(
        seedSongId: String? = null,
        queueTitle: String? = null,
        finite: Boolean = false,
        sessionId: Long? = null,
    ) {
        if (sessionId == null) {
            pendingRestorePositionMs = null
            restoredSongId = null
            Settings.shared.pendingContinuePlayback = false
        }
        recommendationBootstrapJob?.cancel()
        recommendationBootstrapJob = null
        playlistPageJob?.cancel()
        playlistPageJob = null
        playlistPage = null
        autoLoadMoreJob?.cancel()
        autoLoadMoreJob = null
        lastAutoLoadedSongId = null
        cancelAndroidCrossfade()
        cancelNextTrackPreload()
        cancelSongCache()
        queueSessionId = sessionId ?: (queueSessionId + 1)
        recommendationRequestGeneration++
        recommendationSeedSongId = seedSongId
        _queueTitle.value = queueTitle
        _queueChips.value = emptyList()
        isFiniteQueue = finite
        isRadioQueue = false
        radioQueueContinuation = null
        radioQueuePlaylistId = null
        radioQueueParams = null
        queuedSongIds.clear()
        seedSongId?.let { queuedSongIds.add(it) }
        streamRecoveryVideoId = null
        streamRecoveryBudget = null
    }

    private fun synchronizeMediaSessionQueue(replacesQueue: Boolean) {
        val songs = player.songQueue.value
        synchronized(queueSessionLock) {
            if (replacesQueue || songs.isEmpty()) {
                resetQueueSession(
                    seedSongId = songs.getOrNull(player.currentMediaItemIndex.value)?.id,
                    finite = true,
                )
            }
            queuedSongIds.clear()
            queuedSongIds.addAll(songs.map(SongItem::id))
        }
        if (songs.isNotEmpty()) Settings.shared.androidMiniPlayerVisible = true
        savePlaybackState()
    }

    private fun replaceQueueSession(
        songs: List<SongItem>,
        startIndex: Int,
        queueTitle: String?,
        finite: Boolean,
        replacement: () -> Unit,
    ) {
        val seed = songs.getOrNull(startIndex) ?: return
        Settings.shared.androidMiniPlayerVisible = true
        synchronized(queueSessionLock) {
            resetQueueSession(seed.id, queueTitle, finite)
            queuedSongIds.addAll(songs.map(SongItem::id))
            replacement()
        }
        savePlaybackState()
    }

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
        finite: Boolean? = null,
        fromRemote: Boolean = false,
        shuffleModeEnabled: Boolean? = null,
        playlistPage: PlaylistPage? = null,
    ) {
        val (playableSongs, adjustedStartIndex) =
            filteredQueueSelection(songs, startIndex, BlockedContent.snapshot()::isBlocked) ?: return
        val shuffleEnabled =
            newQueueShuffleEnabled(
                requestedShuffle = shuffleModeEnabled,
                currentShuffle = player.isShuffleEnabled,
                persistentShuffle = Settings.shared.persistentShuffleAcrossQueues,
            )
        if (!fromRemote &&
            AndroidDeviceConnect.intercept(
                DcPlaybackCommand(
                    DcPlaybackAction.REPLACE_QUEUE,
                    songs = playableSongs,
                    index = adjustedStartIndex,
                    title = queueTitle,
                    finite = finite ?: true,
                    enabled = shuffleEnabled,
                ),
            )
        ) {
            return
        }
        replaceQueueSession(playableSongs, adjustedStartIndex, queueTitle, finite ?: true) {
            this.playlistPage = playlistPage
            player.setQueue(
                songs = playableSongs,
                startIndex = adjustedStartIndex,
                startPlaying = true,
            )
            if (shuffleEnabled) player.toggleShuffle()
            _shuffleModeEnabled.value = player.isShuffleEnabled
        }
    }

    fun extendPlaylistBeforeSkip(): Boolean {
        if (playlistPage?.hasMore != true || player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) return false
        val sessionId = queueSessionId
        schedulePlaylistPage()
        serviceScope.launch {
            playlistPageJob?.join()
            if (sessionId == queueSessionId && player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) player.skipToNext()
        }
        return true
    }

    private fun schedulePlaylistPage() {
        if (playlistPageJob?.isActive == true || playlistPage?.hasMore != true) return
        val sessionId = queueSessionId
        playlistPageJob =
            serviceScope.launch {
                try {
                    do {
                        val previous = playlistPage ?: break
                        val next =
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.continuePlaylistPage(previous, applyContentFilters = false)
                            }
                        if (sessionId != queueSessionId || AndroidListenTogetherManager.isGuestPlaybackLocked ||
                            AndroidDeviceConnect.manager.playbackSync.isFollowing
                        ) {
                            return@launch
                        }
                        playlistPage = next
                        val additions = BlockedContent.filterSongs(next.songs.drop(previous.songs.size))
                        player.insertQueueItems(
                            player.songQueue.value.size,
                            if (player.isShuffleEnabled) additions.shuffled() else additions,
                        )
                        queuedSongIds.addAll(additions.map(SongItem::id))
                        savePlaybackState()
                    } while (playlistPage?.hasMore == true &&
                        shouldLoadPlaylistPage(player.currentMediaItemIndex.value, player.songQueue.value.size)
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w("Playlist page failed type=%s", e::class.simpleName)
                }
            }
    }

    fun playMix(seed: SongItem) {
        val title = getString(R.string.song_mix_title, seed.title)
        if (AndroidDeviceConnect.intercept(
                DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(seed), index = 0, title = title, finite = false),
            )
        ) {
            return
        }
        playQueue(
            songs = listOf(seed),
            queueTitle = getString(R.string.song_mix_title, seed.title),
            finite = false,
        )
        isRadioQueue = true
        radioQueuePlaylistId = "RDAMVM${seed.id}"
        radioQueueParams = null
        savePlaybackState()
    }

    fun updatePendingRestorePosition(position: Long) {
        if (restoredSongId != null) {
            pendingRestorePositionMs = position.coerceAtLeast(0L)
        }
    }

    private fun bootstrapRecommendations(seedSongId: String) {
        if (AndroidDeviceConnect.manager.playbackSync.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val sessionId = queueSessionId
        val requestGeneration = ++recommendationRequestGeneration
        recommendationBootstrapJob?.cancel()
        recommendationBootstrapJob =
            serviceScope.launch {
                try {
                    val page =
                        withQueueLoading {
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.startRadioQueue(seedSongId)
                            }
                        }
                    val applied =
                        applyMixPage(
                            page = page,
                            expectedSessionId = sessionId,
                            expectedRequestGeneration = requestGeneration,
                            replaceGeneratedSongs = false,
                            generatedQueueSourceTitle = QUEUE_SOURCE_AUTO_MIX,
                            playlistId = "RDAMVM$seedSongId",
                            params = null,
                        )
                    val continuation = page.continuation
                    if (applied && continuation != null) {
                        val suggestions =
                            withQueueLoading {
                                withContext(Dispatchers.IO) {
                                    GlobalYouTubeRepository.instance.continueRadioQueue(continuation)
                                }
                            }
                        applyMixPage(
                            page = suggestions,
                            expectedSessionId = sessionId,
                            expectedRequestGeneration = requestGeneration,
                            replaceGeneratedSongs = false,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).e("Failed to load Mix recommendations type=%s", e::class.simpleName)
                }
            }
    }

    fun selectQueueChip(chipId: String) {
        if (AndroidDeviceConnect.manager.playbackSync.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val chip = _queueChips.value.firstOrNull { it.id == chipId } ?: return
        if (chip.isSelected) return
        val currentSong = player.currentSong.value ?: return
        val sessionId = queueSessionId
        val requestGeneration = ++recommendationRequestGeneration
        recommendationBootstrapJob?.cancel()
        recommendationBootstrapJob =
            serviceScope.launch {
                try {
                    val page =
                        withQueueLoading {
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.startRadioQueue(
                                    videoId = recommendationSeedSongId ?: currentSong.id,
                                    playlistId = chip.playlistId,
                                    params = chip.params,
                                )
                            }
                        }
                    applyMixPage(
                        page = page,
                        expectedSessionId = sessionId,
                        expectedRequestGeneration = requestGeneration,
                        replaceGeneratedSongs = true,
                        generatedQueueSourceTitle = QUEUE_SOURCE_AUTO_MIX,
                        selectedChipId = chip.id,
                        playlistId = chip.playlistId,
                        params = chip.params,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).e("Failed to switch Mix recommendations type=%s", e::class.simpleName)
                }
            }
    }

    private fun applyMixPage(
        page: RadioQueuePage,
        expectedSessionId: Long,
        expectedRequestGeneration: Long,
        replaceGeneratedSongs: Boolean,
        generatedQueueSourceTitle: String = QUEUE_SOURCE_RECOMMENDED,
        selectedChipId: String? = null,
        playlistId: String? = null,
        params: String? = null,
        limit: Int? = null,
    ): Boolean {
        if (
            AndroidDeviceConnect.manager.playbackSync.isFollowing ||
            AndroidListenTogetherManager.isGuestPlaybackLocked ||
            !isCurrentRecommendationRequest(
                expectedSessionId,
                expectedRequestGeneration,
                queueSessionId,
                recommendationRequestGeneration,
            ) || (isFiniteQueue && !Settings.shared.autoLoadMore)
        ) {
            return false
        }

        val currentIndex = player.currentMediaItemIndex.value
        val currentQueue = player.songQueue.value
        val generatedIndices =
            if (replaceGeneratedSongs) {
                currentQueue.indices.filter { index ->
                    index != currentIndex && currentQueue[index].queueSourceTitle.isRecommendationGeneratedQueueSource()
                }
            } else {
                emptyList()
            }
        val generatedIndexSet = generatedIndices.toSet()
        val retainedIds =
            currentQueue
                .filterIndexed { index, _ -> index !in generatedIndexSet }
                .mapTo(linkedSetOf(), SongItem::id)
        val rawAdditions =
            buildRadioQueueRecommendations(
                songs = varyRadioRecommendations(page.songs),
                queuedSongIds = retainedIds,
                generatedQueueSourceTitle = generatedQueueSourceTitle,
                isBlocked = { song -> isSongBlocked(song.id) },
            )
        val additions = if (limit != null && limit > 0) rawAdditions.take(limit) else rawAdditions

        val chips = page.chips.ifEmpty { _queueChips.value }
        _queueChips.value = selectedChipId?.let(chips::selectRadioQueueChip) ?: chips
        radioQueueContinuation = page.continuation
        radioQueuePlaylistId = playlistId ?: radioQueuePlaylistId
        radioQueueParams = if (playlistId != null) params else radioQueueParams
        if (additions.isEmpty()) {
            savePlaybackState()
            return false
        }

        cancelNextTrackPreload()
        generatedIndices.asReversed().forEach(player::removeQueueItem)
        additions.forEach { song -> player.addToQueue(song) }
        queuedSongIds.clear()
        queuedSongIds.addAll(player.songQueue.value.map(SongItem::id))
        isFiniteQueue = false
        savePlaybackState()

        return additions.isNotEmpty()
    }

    private fun scheduleNextTrackPreload(trigger: NextTrackPreloadTrigger) {
        if (AndroidDeviceConnect.manager.playbackSync.isActive) return
        val attempt = NextTrackPreloadAttempt(trigger.currentPlaybackInstanceId, trigger.nextVideoId ?: return)
        val preloadToken = nextTrackPreloadToken
        if (
            preloadToken?.videoId == trigger.nextVideoId &&
            nextTrackPreloadExpectedInstanceId == trigger.currentPlaybackInstanceId &&
            player.isPreloadedPlaybackActive(preloadToken)
        ) {
            return
        }
        if (nextTrackPreloadAttempt == attempt) return
        cancelNextTrackPreload(resetAttempt = false)
        nextTrackPreloadAttempt = attempt
        val sessionId = queueSessionId
        val currentVideoId = player.currentPlaybackResource.value?.videoId ?: return
        val nextSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == trigger.nextVideoId } ?: return
        val wantNextVideo =
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
            )
        nextTrackPreloadJob =
            serviceScope.launch {
                val resource = fetchPlaybackResource(nextSong, wantVideo = wantNextVideo).resource ?: return@launch
                if (
                    sessionId != queueSessionId ||
                    player.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId ||
                    player.currentPlaybackResource.value?.videoId != currentVideoId ||
                    player.songQueue.value
                        .getOrNull(player.currentMediaItemIndex.value + 1)
                        ?.id != nextSong.id
                ) {
                    return@launch
                }
                val token =
                    withContext(Dispatchers.IO) {
                        player.prepareNextTrack(
                            resource = resource,
                            expectedCurrentPlaybackInstanceId = trigger.currentPlaybackInstanceId,
                            expectedCurrentVideoId = currentVideoId,
                            startPaused = true,
                        )
                    } ?: return@launch
                if (
                    sessionId != queueSessionId ||
                    player.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId ||
                    player.songQueue.value
                        .getOrNull(player.currentMediaItemIndex.value + 1)
                        ?.id != nextSong.id
                ) {
                    player.cancelNext()
                    return@launch
                }
                nextTrackPreloadToken = token
                nextTrackPreloadResource = resource
                nextTrackPreloadExpectedInstanceId = trigger.currentPlaybackInstanceId
            }
    }

    private fun cancelNextTrackPreload(resetAttempt: Boolean = true) {
        nextTrackPreloadJob?.cancel()
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadExpectedInstanceId = 0L
        if (resetAttempt) nextTrackPreloadAttempt = null
        player.cancelNext()
    }

    private fun startAndroidCrossfade() {
        val token = nextTrackPreloadToken ?: return
        val resource = nextTrackPreloadResource ?: return
        val expectedInstanceId = nextTrackPreloadExpectedInstanceId
        val nextSong = player.songQueue.value.firstOrNull { it.id == token.videoId } ?: return
        if (expectedInstanceId != player.currentPlaybackInstanceId) return
        isCrossfading = true
        crossfadeCompletionGuard.arm(expectedInstanceId)
        crossfadeJob?.cancel()
        crossfadeJob =
            serviceScope.launch {
                if (!player.startNextPlayback()) {
                    val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    crossfadeCompletionGuard.clear()
                    cancelNextTrackPreload(resetAttempt = false)
                    isCrossfading = false
                    if (advanceAfterAbort) advanceQueueAfterCurrent()
                    return@launch
                }
                val startPositionMs = player.getRealtimePositionMs()
                val endPositionMs = player.duration.value
                var progress = 0f
                crossfadeStateValue.value = AndroidCrossfadeState(nextSong, progress)
                while (isActive) {
                    if (!player.isPreloadedPlaybackActive(token)) {
                        val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                        player.setTransitionVolume(100f)
                        crossfadeStateValue.value = null
                        crossfadeCompletionGuard.clear()
                        cancelNextTrackPreload()
                        isCrossfading = false
                        crossfadeJob = null
                        if (advanceAfterAbort) advanceQueueAfterCurrent()
                        return@launch
                    }
                    progress =
                        maxOf(
                            progress,
                            playbackCrossfadeProgress(
                                startPositionMs,
                                endPositionMs,
                                player.getRealtimePositionMs(),
                            ),
                        )
                    val (outgoingGain, incomingGain) = playbackCrossfadeGains(progress)
                    player.setTransitionVolume(outgoingGain * 100f)
                    player.setNextVolume(incomingGain * 100f)
                    crossfadeStateValue.value = AndroidCrossfadeState(nextSong, progress)
                    if (progress >= 1f) break
                    delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                }
                player.setTransitionVolume(0f)
                player.setNextVolume(100f)
                crossfadeStateValue.value = AndroidCrossfadeState(nextSong, 1f)
                var advanceAfterAbort = false
                if (
                    expectedInstanceId == player.currentPlaybackInstanceId &&
                    player.swapToPreloadedQueueNext(token, resource)
                ) {
                    crossfadeCompletionGuard.discardConsumedCompletion()
                    nextTrackPreloadJob = null
                    nextTrackPreloadToken = null
                    nextTrackPreloadResource = null
                    nextTrackPreloadExpectedInstanceId = 0L
                    nextTrackPreloadAttempt = null
                } else {
                    advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    player.setTransitionVolume(100f)
                    cancelNextTrackPreload(resetAttempt = false)
                    if (!advanceAfterAbort && expectedInstanceId == player.currentPlaybackInstanceId) player.skipToNext()
                }
                crossfadeStateValue.value = null
                isCrossfading = false
                crossfadeJob = null
                if (advanceAfterAbort) advanceQueueAfterCurrent()
            }
    }

    private fun cancelAndroidCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeStateValue.value = null
        crossfadeCompletionGuard.clear()
        if (isCrossfading) {
            player.setTransitionVolume(100f)
            player.setNextVolume(0f)
        }
        player.cancelNext()
        isCrossfading = false
    }

    private fun cancelSongCache() {
        queuePreCacheJob?.cancel()
        queuePreCacheJob = null
        queueCacheCurrentSongId = null
    }

    private fun scheduleQueuePreCache(sessionId: Long) {
        if (!Settings.shared.autoLoadMore || Settings.shared.maxSongCacheSize == 0) return

        val currentIndex = player.currentMediaItemIndex.value
        val currentQueue = player.songQueue.value
        val currentSongId = currentQueue.getOrNull(currentIndex)?.id ?: player.currentSong.value?.id ?: return
        val currentTrackChanged = currentSongId != queueCacheCurrentSongId

        if (currentTrackChanged) {
            queueCacheCurrentSongId = currentSongId
            queuePreCacheJob?.cancel()
            queuePreCacheJob = null
        } else if (queuePreCacheJob?.isActive == true) {
            return
        }

        queuePreCacheJob =
            serviceScope.launch(Dispatchers.IO) {
                val failedSongIds = mutableSetOf<String>()
                while (isActive && sessionId == queueSessionId) {
                    val queue = player.songQueue.value
                    val index = player.currentMediaItemIndex.value
                    val targets = upcomingPreCacheTracks(queue, index, QUEUE_PRE_CACHE_LIMIT)
                    val nextSong =
                        targets.firstOrNull { song ->
                            song.id !in failedSongIds && !audioCacheManager.isCached(song.id)
                        } ?: break

                    val resource =
                        nextTrackPreloadResource?.takeIf { candidate ->
                            candidate.videoId == nextSong.id
                        }
                    try {
                        audioCacheManager.cacheSong(nextSong, resource)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.tag(TAG).w(e, "Failed to cache song in queue: %s", nextSong.id)
                    }
                    if (!audioCacheManager.isCached(nextSong.id)) {
                        failedSongIds.add(nextSong.id)
                    }
                }
            }
    }

    private fun consumePreloadedNext(completedPlaybackInstanceId: Long): Boolean {
        val token = nextTrackPreloadToken ?: return false
        val resource = nextTrackPreloadResource ?: return false
        if (nextTrackPreloadExpectedInstanceId != completedPlaybackInstanceId) {
            cancelNextTrackPreload()
            return false
        }
        val swapped = player.swapToPreloadedQueueNext(token, resource)
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadExpectedInstanceId = 0L
        nextTrackPreloadAttempt = null
        if (!swapped) player.cancelNext()
        return swapped
    }

    private fun scheduleAutoLoadMore(trigger: AutoLoadMoreTrigger) {
        if (!trigger.shouldLoadMore) return
        val currentSongId = trigger.currentSongId ?: return
        if (lastAutoLoadedSongId == currentSongId) return
        if (autoLoadMoreJob?.isActive == true) return
        val sessionId = trigger.sessionId
        if (sessionId != queueSessionId) return

        autoLoadMoreJob =
            serviceScope.launch {
                try {
                    lastAutoLoadedSongId = currentSongId
                    performAutoLoadMore(sessionId, currentSongId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Failed to auto-load recommendations")
                }
            }
    }

    private suspend fun performAutoLoadMore(
        sessionId: Long,
        seedSongId: String?,
    ): Boolean {
        recommendationBootstrapJob?.join()
        if (sessionId != queueSessionId) return false
        if (!Settings.shared.autoLoadMore) return false

        val currentQueue = player.songQueue.value
        val currentIndex = player.currentMediaItemIndex.value
        if (currentIndex !in currentQueue.indices) return false

        // Check for existing suggested tracks in the queue after currentIndex
        val suggestedIndices =
            currentQueue.indices.filter { index ->
                index > currentIndex && currentQueue[index].queueSourceTitle.isRecommendedQueueSource()
            }

        if (suggestedIndices.isNotEmpty()) {
            val indicesToPromote = suggestedIndices.take(QUEUE_AUTO_LOAD_LIMIT)
            val updates =
                indicesToPromote.associateWith { index ->
                    currentQueue[index].copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY)
                }
            player.updateQueueItems(updates)
            queuedSongIds.addAll(updates.values.map(SongItem::id))
            isFiniteQueue = false
            savePlaybackState()

            // If remaining suggestions are low, fetch more in background
            val remainingSuggested = suggestedIndices.size - indicesToPromote.size
            if (remainingSuggested < 10) {
                fetchMoreSuggestions(sessionId, seedSongId ?: player.currentSong.value?.id)
            }
            return true
        }

        // If no suggested tracks were present, fetch from InnerTube
        val seedId = seedSongId ?: player.currentSong.value?.id ?: recommendationSeedSongId ?: return false
        return fetchInitialOrMoreRecommendations(sessionId, seedId, promoteFirst = true)
    }

    private fun fetchMoreSuggestions(
        sessionId: Long,
        seedSongId: String?,
    ) {
        val continuation = radioQueueContinuation
        val seedId = seedSongId ?: recommendationSeedSongId ?: return
        serviceScope.launch {
            try {
                val requestGeneration = ++recommendationRequestGeneration
                val page =
                    withQueueLoading {
                        withContext(Dispatchers.IO) {
                            if (continuation != null) {
                                GlobalYouTubeRepository.instance.continueRadioQueue(continuation)
                            } else {
                                GlobalYouTubeRepository.instance.startRadioQueue(seedId)
                            }
                        }
                    }
                applyMixPage(
                    page = page,
                    expectedSessionId = sessionId,
                    expectedRequestGeneration = requestGeneration,
                    replaceGeneratedSongs = false,
                    playlistId = radioQueuePlaylistId ?: "RDAMVM$seedId",
                    params = radioQueueParams,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w("Failed to fetch more suggestions type=%s", e::class.simpleName)
            }
        }
    }

    private suspend fun fetchInitialOrMoreRecommendations(
        sessionId: Long,
        seedSongId: String,
        promoteFirst: Boolean,
    ): Boolean {
        val continuation = radioQueueContinuation

        var page: RadioQueuePage? = null
        if (continuation != null) {
            val seenContinuations = mutableSetOf<String>()
            var currentContinuation: String = continuation
            while (
                seenContinuations.size < MAX_RADIO_CONTINUATION_PAGES &&
                seenContinuations.add(currentContinuation) &&
                sessionId == queueSessionId
            ) {
                val token = currentContinuation
                val fetched =
                    try {
                        withQueueLoading {
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.continueRadioQueue(token)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                if (fetched != null && fetched.songs.isNotEmpty()) {
                    page = fetched
                    break
                }
                currentContinuation = fetched?.continuation ?: break
            }
        }

        if (page == null && sessionId == queueSessionId) {
            page =
                try {
                    withQueueLoading {
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.startRadioQueue(seedSongId)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
        }

        if (page == null || sessionId != queueSessionId) return false

        val currentQueue = player.songQueue.value
        val retainedIds = currentQueue.mapTo(linkedSetOf(), SongItem::id)
        val rawAdditions =
            buildRadioQueueRecommendations(
                songs = varyRadioRecommendations(page.songs),
                queuedSongIds = retainedIds,
                generatedQueueSourceTitle = QUEUE_SOURCE_RECOMMENDED,
                isBlocked = { song -> isSongBlocked(song.id) },
            )

        if (rawAdditions.isEmpty()) return false

        radioQueueContinuation = page.continuation
        radioQueuePlaylistId = radioQueuePlaylistId ?: "RDAMVM$seedSongId"

        val (toQueue, toSuggest) =
            if (promoteFirst) {
                rawAdditions.take(QUEUE_AUTO_LOAD_LIMIT).map { it.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY) } to
                    rawAdditions.drop(QUEUE_AUTO_LOAD_LIMIT)
            } else {
                emptyList<SongItem>() to rawAdditions
            }

        cancelNextTrackPreload()
        toQueue.forEach { player.addToQueue(it) }
        toSuggest.forEach { player.addToQueue(it) }
        queuedSongIds.clear()
        queuedSongIds.addAll(player.songQueue.value.map(SongItem::id))
        isFiniteQueue = false
        savePlaybackState()

        return true
    }

    private suspend fun handlePlaybackCompletion(completedPlaybackInstanceId: Long? = null) {
        if (sleepTimerController.isStopAfterCurrentSong) {
            sleepTimerController.onEndOfMediaItem()
        } else {
            advanceQueueAfterCurrent(completedPlaybackInstanceId)
        }
    }

    private suspend fun advanceQueueAfterCurrent(completedPlaybackInstanceId: Long? = null) {
        if (crossfadeCompletionGuard.consume(completedPlaybackInstanceId) || isCrossfading) return
        if (AndroidDeviceConnect.manager.playbackSync.isActive) {
            AndroidDeviceConnect.manager.playbackSync.playbackEnded()
            return
        }
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        repeatedQueueIndex(
            repeatMode = repeatMode.value,
            currentIndex = player.currentMediaItemIndex.value,
            lastIndex = player.songQueue.value.lastIndex,
            hasMore = playlistPage?.hasMore == true,
        )?.let { index ->
            cancelNextTrackPreload()
            player.skipToQueueItem(index)
            return
        }
        if (completedPlaybackInstanceId != null && consumePreloadedNext(completedPlaybackInstanceId)) return

        if (player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) {
            player.skipToNext()
            return
        }

        if (playlistPage?.hasMore == true) {
            val sessionId = queueSessionId
            schedulePlaylistPage()
            playlistPageJob?.join()
            if (sessionId != queueSessionId) return
            if (player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) {
                player.skipToNext()
                return
            }
        }

        if (isFiniteQueue && !Settings.shared.autoLoadMore) {
            player.skipToNext()
            return
        }

        autoLoadMoreJob?.join()
        if (player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) {
            player.skipToNext()
            return
        }

        if (Settings.shared.autoLoadMore) {
            val sessionId = queueSessionId
            val loaded = performAutoLoadMore(sessionId, player.currentSong.value?.id)
            if (loaded && sessionId == queueSessionId && player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) {
                player.skipToNext()
                return
            }
        }

        player.skipToNext()
    }

    private suspend fun extendRadioQueue(shouldCommit: () -> Boolean): Boolean {
        val sessionId = queueSessionId
        if (playlistPage?.hasMore == true && shouldCommit()) {
            schedulePlaylistPage()
            playlistPageJob?.join()
            return shouldCommit() && sessionId == queueSessionId &&
                player.currentMediaItemIndex.value < player.songQueue.value.lastIndex
        }

        fun isCurrent(): Boolean =
            shouldCommit() && sessionId == queueSessionId && !isFiniteQueue &&
                !AndroidDeviceConnect.manager.playbackSync.isFollowing && !AndroidListenTogetherManager.isGuestPlaybackLocked
        recommendationBootstrapJob?.join()
        if (!isCurrent()) return false
        if (player.currentMediaItemIndex.value < player.songQueue.value.lastIndex) return true
        if (!Settings.shared.autoLoadMore) return false
        val requestGeneration = ++recommendationRequestGeneration
        val seenContinuations = mutableSetOf<String>()
        var continuation = radioQueueContinuation
        while (isCurrent() && seenContinuations.size < MAX_RADIO_CONTINUATION_PAGES) {
            val nextContinuation = continuation
            if (nextContinuation != null && !seenContinuations.add(nextContinuation)) break
            val seedId = recommendationSeedSongId ?: player.currentSong.value?.id ?: return false
            val page =
                withQueueLoading {
                    withContext(Dispatchers.IO) {
                        if (nextContinuation == null) {
                            GlobalYouTubeRepository.instance.startRadioQueue(seedId)
                        } else {
                            GlobalYouTubeRepository.instance.continueRadioQueue(nextContinuation)
                        }
                    }
                }
            if (!isCurrent()) return false
            val appended =
                applyMixPage(
                    page = page,
                    expectedSessionId = sessionId,
                    expectedRequestGeneration = requestGeneration,
                    replaceGeneratedSongs = false,
                    playlistId = radioQueuePlaylistId ?: "RDAMVM$seedId",
                    params = radioQueueParams,
                )
            if (appended) return player.currentMediaItemIndex.value < player.songQueue.value.lastIndex
            continuation = page.continuation ?: break
        }
        return false
    }

    private fun isSongBlocked(id: String): Boolean = BlockedContent.isSongBlocked(id)

    fun toggleVideoMode() {
        if (_isVideoModeResolving.value) return
        val sync = AndroidDeviceConnect.manager.playbackSync
        if (!sync.canControl || AndroidListenTogetherManager.isGuestPlaybackLocked) {
            if (sync.isActive) sync.reportError(DcSyncError.NOT_ALLOWED)
            return
        }
        player.currentSong.value ?: return
        setVideoMode(!_isVideoViewerVisible.value)
    }

    fun setVideoMode(wantVideo: Boolean) {
        setVideoViewerVisible(wantVideo)
        if (wantVideo && !_isVideoModeActive.value) {
            requestVideoMode(wantVideo = true)
        } else if (!wantVideo && _isVideoModeActive.value) {
            requestVideoMode(wantVideo = false)
        }
    }

    fun changeMusicVideoResolution(quality: MusicVideoQuality) {
        if (Settings.shared.musicVideoQuality == quality) return
        Settings.shared.musicVideoQuality = quality
        if (_isVideoModeActive.value) requestVideoMode(wantVideo = true)
    }

    private fun requestVideoMode(wantVideo: Boolean) {
        val sourceSong = player.currentSong.value ?: return
        val sync = AndroidDeviceConnect.manager.playbackSync
        val syncSessionId = sync.state.value.sessionId
        val syncQueueRevision = sync.queueRevision
        val syncTrackRevision = sync.trackRevision
        val wasVideoModeActive = _isVideoModeActive.value
        if (
            sourceSong.id.startsWith("local_") ||
            sourceSong.isPodcast
        ) {
            Timber.tag(MUSIC_VIDEO_TAG).d(
                "mode request ignored videoId=%s wantVideo=%s local=%s podcast=%s",
                sourceSong.id,
                wantVideo,
                sourceSong.id.startsWith("local_"),
                sourceSong.isPodcast,
            )
            return
        }
        val target =
            PlaybackTarget(
                songId = sourceSong.id,
                playbackInstanceId = player.currentPlaybackInstanceId,
                queueRequestId = player.latestQueuePlaybackRequestId,
            )
        val generation = ++videoModeGeneration
        videoModeSongId = sourceSong.id

        videoModeJob?.cancel()
        _isVideoModeResolving.value = true
        Timber.tag(MUSIC_VIDEO_TAG).d(
            "mode request generation=%d sourceVideoId=%s wantVideo=%s sourceIsVideo=%s instance=%d queueRequest=%d positionMs=%d playing=%s playWhenReady=%s",
            generation,
            sourceSong.id,
            wantVideo,
            sourceSong.isVideoSong,
            target.playbackInstanceId,
            target.queueRequestId,
            player.getRealtimePositionMs(),
            player.isPlaying.value,
            player.wantsPlayback,
        )
        videoModeJob =
            serviceScope.launch {
                try {
                    var playbackSong = sourceSong
                    var positionMap: CounterpartPositionMap? = null
                    if (wantVideo && !sourceSong.isVideoSong) {
                        when (val result = musicVideoResolver.resolveMusicVideo(sourceSong)) {
                            is MusicVideoResult.Found -> {
                                Timber.tag(MUSIC_VIDEO_TAG).d(
                                    "counterpart video found generation=%d sourceVideoId=%s targetVideoId=%s mappedPosition=%s",
                                    generation,
                                    sourceSong.id,
                                    result.videoId,
                                    result.positionMap != null,
                                )
                                playbackSong = GlobalYouTubeRepository.instance.getSongMetadata(result.videoId)
                                    ?: throw IOException(getString(R.string.music_video_unavailable))
                                positionMap = result.positionMap
                            }

                            MusicVideoResult.NotFound -> {
                                Timber.tag(MUSIC_VIDEO_TAG).w(
                                    "counterpart video not found generation=%d sourceVideoId=%s",
                                    generation,
                                    sourceSong.id,
                                )
                                if (isCurrentVideoModeTarget(target, generation)) {
                                    showPlaybackErrorToast(getString(R.string.music_video_not_found))
                                }
                                return@launch
                            }

                            MusicVideoResult.Error -> {
                                Timber.tag(MUSIC_VIDEO_TAG).w(
                                    "counterpart video lookup failed generation=%d sourceVideoId=%s",
                                    generation,
                                    sourceSong.id,
                                )
                                if (isCurrentVideoModeTarget(target, generation)) {
                                    showPlaybackErrorToast(getString(R.string.music_video_unavailable))
                                }
                                return@launch
                            }
                        }
                    } else if (shouldResolveMusicTrackCounterpart(sourceSong.isVideoSong, wantVideo)) {
                        when (val result = musicVideoResolver.resolveMusicTrack(sourceSong)) {
                            is MusicTrackResult.Found -> {
                                Timber.tag(MUSIC_VIDEO_TAG).d(
                                    "counterpart track found generation=%d sourceVideoId=%s targetVideoId=%s mappedPosition=%s",
                                    generation,
                                    sourceSong.id,
                                    result.song.id,
                                    result.positionMap != null,
                                )
                                playbackSong = result.song
                                positionMap = result.positionMap
                            }

                            MusicTrackResult.NotFound, MusicTrackResult.Error -> {
                                Timber.tag(MUSIC_VIDEO_TAG).w(
                                    "counterpart track unavailable generation=%d sourceVideoId=%s result=%s, falling back to audio stream",
                                    generation,
                                    sourceSong.id,
                                    result::class.simpleName,
                                )
                            }
                        }
                    } else {
                        positionMap = videoModePositionMap?.reversed()
                    }

                    if (!isCurrentVideoModeTarget(target, generation)) return@launch
                    if (playbackSong.id != sourceSong.id &&
                        sync.intercept(
                            DcPlaybackCommand(
                                DcPlaybackAction.REPLACE_CURRENT,
                                songs = listOf(playbackSong),
                                positionMs = positionMap?.mapPosition(player.getRealtimePositionMs()) ?: player.getRealtimePositionMs(),
                                expectedTrackRevision = syncTrackRevision,
                            ),
                            expectedQueueRevision = syncQueueRevision,
                            expectedSessionId = syncSessionId,
                        )
                    ) {
                        return@launch
                    }

                    fun canCommit(): Boolean =
                        isCurrentVideoModeTarget(target, generation) &&
                            (playbackSong.id == sourceSong.id || (!sync.isActive && !AndroidListenTogetherManager.isGuestPlaybackLocked))

                    if (!canCommit()) return@launch
                    val result =
                        withQueueLoading(isPlaybackLoading = true) {
                            fetchPlaybackResource(playbackSong, wantVideo = wantVideo)
                        }
                    if (!canCommit()) {
                        Timber.tag(MUSIC_VIDEO_TAG).d(
                            "mode result discarded generation=%d targetVideoId=%s reason=stale_target",
                            generation,
                            playbackSong.id,
                        )
                        return@launch
                    }
                    val resource = result.resource
                    if (resource == null || (wantVideo && !resource.hasVideo)) {
                        Timber.tag(MUSIC_VIDEO_TAG).w(
                            "mode resource unusable generation=%d targetVideoId=%s wantVideo=%s resourcePresent=%s hasVideo=%s",
                            generation,
                            playbackSong.id,
                            wantVideo,
                            resource != null,
                            resource?.hasVideo,
                        )
                        showPlaybackErrorToast(
                            getString(
                                if (wantVideo) {
                                    R.string.music_video_unavailable
                                } else {
                                    R.string.music_track_unavailable
                                },
                            ),
                        )
                        return@launch
                    }
                    val transitionPositionMap = positionMap.takeUnless { wantVideo && wasVideoModeActive }

                    fun targetPositionFor(sourcePositionMs: Long): Long {
                        val mappedPositionMs = transitionPositionMap?.mapPosition(sourcePositionMs) ?: sourcePositionMs
                        return if (wantVideo) {
                            mappedPositionMs.coerceAtLeast(0L)
                        } else {
                            clampToDuration(playbackSong, mappedPositionMs)
                        }
                    }
                    val currentPositionMs = player.getRealtimePositionMs()
                    val positionMs = transitionPositionMap?.mapPosition(currentPositionMs) ?: currentPositionMs
                    val resumePlayback = player.wantsPlayback
                    videoModeSongId = playbackSong.id
                    val targetPositionMs = targetPositionFor(currentPositionMs)
                    Timber.tag(MUSIC_VIDEO_TAG).d(
                        "mode prepare generation=%d targetVideoId=%s fromPositionMs=%d mappedPositionMs=%d targetPositionMs=%d resume=%s replaceQueueItem=%s",
                        generation,
                        playbackSong.id,
                        currentPositionMs,
                        positionMs,
                        targetPositionMs,
                        resumePlayback,
                        playbackSong.id != sourceSong.id,
                    )

                    val committed =
                        player.prepareAndPlay(
                            song = playbackSong,
                            resource = resource,
                            positionMs = targetPositionMs,
                            resumePlayback = resumePlayback,
                            shouldCommit = ::canCommit,
                            replaceCurrentQueueItem = playbackSong.id != sourceSong.id,
                            positionMsProvider = { targetPositionFor(player.getRealtimePositionMs()) },
                        )
                    if (!committed) {
                        Timber.tag(MUSIC_VIDEO_TAG).d(
                            "mode prepare not committed generation=%d targetVideoId=%s",
                            generation,
                            playbackSong.id,
                        )
                        return@launch
                    }

                    videoModeSongId = playbackSong.id
                    videoModePositionMap =
                        when {
                            !wantVideo -> null
                            wasVideoModeActive -> videoModePositionMap
                            else -> positionMap
                        }
                    _isVideoModeActive.value = wantVideo
                    setVideoViewerVisible(wantVideo)
                    Timber.tag(MUSIC_VIDEO_TAG).d(
                        "mode committed generation=%d videoId=%s enabled=%s viewerVisible=%s instance=%d",
                        generation,
                        playbackSong.id,
                        wantVideo,
                        _isVideoViewerVisible.value,
                        player.currentPlaybackInstanceId,
                    )
                } catch (error: CancellationException) {
                    Timber.tag(MUSIC_VIDEO_TAG).d(
                        "mode cancelled generation=%d sourceVideoId=%s wantVideo=%s",
                        generation,
                        sourceSong.id,
                        wantVideo,
                    )
                    throw error
                } catch (error: Exception) {
                    if (isCurrentVideoModeTarget(target, generation)) {
                        Timber.tag(MUSIC_VIDEO_TAG).w(
                            "mode failed generation=%d sourceVideoId=%s wantVideo=%s type=%s",
                            generation,
                            sourceSong.id,
                            wantVideo,
                            error::class.simpleName,
                        )
                        showPlaybackErrorToast(
                            getString(
                                if (wantVideo) {
                                    R.string.music_video_unavailable
                                } else {
                                    R.string.music_track_unavailable
                                },
                            ),
                        )
                    }
                } finally {
                    if (generation == videoModeGeneration) _isVideoModeResolving.value = false
                    Timber.tag(MUSIC_VIDEO_TAG).d(
                        "mode finished generation=%d currentGeneration=%d resolving=%s",
                        generation,
                        videoModeGeneration,
                        _isVideoModeResolving.value,
                    )
                }
            }
    }

    private fun isCurrentVideoModeTarget(
        target: PlaybackTarget,
        generation: Long,
    ): Boolean =
        generation == videoModeGeneration &&
            player.currentPlaybackInstanceId == target.playbackInstanceId &&
            player.latestQueuePlaybackRequestId == target.queueRequestId &&
            player.currentSong.value?.id == target.songId

    private fun clampToDuration(
        song: SongItem,
        positionMs: Long,
    ): Long {
        val durationMs = song.duration?.times(1000L)?.takeIf { it > 0L } ?: return positionMs.coerceAtLeast(0L)
        return positionMs.coerceIn(0L, durationMs - 1L)
    }

    private fun clearVideoMode(resetViewerPreference: Boolean = false) {
        videoModeGeneration++
        videoModeJob?.cancel()
        videoModeJob = null
        videoModeSongId = null
        videoModePositionMap = null
        _isVideoModeActive.value = false
        _isVideoModeResolving.value = false
        if (resetViewerPreference) {
            setVideoViewerVisible(false)
        }
    }

    private fun setVideoViewerVisible(visible: Boolean) {
        Settings.shared.videoViewerVisible = visible
        _isVideoViewerVisible.value = visible
    }

    private suspend fun <T> withQueueLoading(
        isPlaybackLoading: Boolean = false,
        block: suspend () -> T,
    ): T {
        queueLoadingOperations.incrementAndGet()
        _isQueueLoading.value = true
        if (isPlaybackLoading) {
            playbackLoadingOperations.incrementAndGet()
            _isPlaybackLoading.value = true
        }
        return try {
            block()
        } finally {
            if (queueLoadingOperations.decrementAndGet() == 0) _isQueueLoading.value = false
            if (isPlaybackLoading && playbackLoadingOperations.decrementAndGet() == 0) {
                _isPlaybackLoading.value = false
            }
        }
    }

    private suspend fun fetchPlaybackResource(
        song: SongItem,
        wantVideo: Boolean = song.isVideoSong,
    ): PlaybackFetchResult =
        withContext(Dispatchers.IO) {
            cachedAudioResource(wantVideo) { audioCacheManager.getCachedPlaybackResource(song) }
                ?.let { return@withContext PlaybackFetchResult(resource = it) }
            val hints = song.toAndroidContentHints(wantVideo = wantVideo)
            Timber.tag(MUSIC_VIDEO_TAG).d(
                "resource resolve start videoId=%s wantVideo=%s songIsVideo=%s quality=%s maxVideoHeight=%s",
                song.id,
                wantVideo,
                song.isVideoSong,
                Settings.shared.musicVideoQuality,
                hints.maxVideoHeight,
            )
            try {
                val resource =
                    streamResolver.resolve(
                        song.id,
                        hints,
                        AudioQuality.AUTO,
                        sourceSong = song,
                    )
                Timber.tag(MUSIC_VIDEO_TAG).d(
                    "resource resolve success videoId=%s wantVideo=%s client=%s profile=%s hasVideo=%s directVideo=%s sabrVideo=%s audioItag=%s videoItag=%s videoMime=%s videoCodec=%s videoSize=%sx%s availableHeights=%s",
                    song.id,
                    wantVideo,
                    resource.clientName,
                    resource.profileId,
                    resource.hasVideo,
                    resource.hasDirectVideo,
                    resource.hasSabrVideo,
                    resource.itag,
                    resource.videoItag,
                    resource.videoMimeType,
                    resource.videoCodecs,
                    resource.videoWidth,
                    resource.videoHeight,
                    resource.availableVideoHeights,
                )
                PlaybackFetchResult(resource = resource)
            } catch (e: CancellationException) {
                Timber.tag(MUSIC_VIDEO_TAG).d("resource resolve cancelled videoId=%s wantVideo=%s", song.id, wantVideo)
                throw e
            } catch (e: Exception) {
                Timber.tag(MUSIC_VIDEO_TAG).w(e, "resource resolve failed videoId=%s wantVideo=%s", song.id, wantVideo)
                if (wantVideo) {
                    cachedAudioResource(wantVideo = true, videoResolutionFailed = true) {
                        audioCacheManager.getCachedPlaybackResource(song)
                    }?.let { return@withContext PlaybackFetchResult(resource = it) }
                    try {
                        Timber.tag(MUSIC_VIDEO_TAG).d("resource audio fallback start videoId=%s", song.id)
                        val audioResource =
                            streamResolver.resolve(
                                song.id,
                                song.toAndroidContentHints(wantVideo = false),
                                AudioQuality.AUTO,
                                sourceSong = song,
                            )
                        Timber.tag(MUSIC_VIDEO_TAG).d(
                            "resource audio fallback success videoId=%s client=%s profile=%s audioItag=%s",
                            song.id,
                            audioResource.clientName,
                            audioResource.profileId,
                            audioResource.itag,
                        )
                        return@withContext PlaybackFetchResult(resource = audioResource)
                    } catch (e2: CancellationException) {
                        Timber.tag(MUSIC_VIDEO_TAG).d("resource audio fallback cancelled videoId=%s", song.id)
                        throw e2
                    } catch (fallbackError: Exception) {
                        Timber.tag(MUSIC_VIDEO_TAG).w(fallbackError, "resource audio fallback failed videoId=%s", song.id)
                    }
                }
                PlaybackFetchResult(failure = e, errorReason = e.message)
            }
        }

    private fun showPlaybackErrorToast(reason: String) {
        PlaybackSnackbarEvents.emit(getString(R.string.playback_error_message, reason))
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        savePlaybackStateSync()
        if (Settings.shared.stopMusicOnTaskClear) {
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        savePlaybackStateSync()
        isRunning = false
        if (Settings.shared.enableDiscordIntegration) {
            DiscordRpcManager.clear()
        }
        playbackReleased = true
        AndroidDeviceConnect.manager.playbackSync.detach(deviceConnectPlayback)
        castManager.closeImmediately()
        serviceScope.cancel()
        playbackNetworkMonitor.stop()
        mediaSession?.release()
        player.release()
        super.onDestroy()
    }

    private data class PlaybackFetchResult(
        val resource: PlaybackResource? = null,
        val errorReason: String? = null,
        val failure: Throwable? = null,
    )

    private data class PlaybackTarget(
        val songId: String,
        val playbackInstanceId: Long,
        val queueRequestId: Long,
    )

    private data class RecoveryResourceResult(
        val resource: PlaybackResource?,
        val budget: PlaybackRecoveryBudget,
        val failure: Throwable? = null,
    )

    private data class NextTrackPreloadTrigger(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String?,
        val shouldPreload: Boolean,
        val hasValidPreload: Boolean,
    )

    private data class NextTrackPreloadAttempt(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String,
    )

    private fun isAuthorizedExternalMediaController(controller: MediaSession.ControllerInfo): Boolean {
        val accessibilityPackages =
            getSystemService(AccessibilityManager::class.java)
                ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .orEmpty()
                .mapTo(mutableSetOf()) { it.resolveInfo.serviceInfo.packageName }
        val homePackages =
            setOfNotNull(
                packageManager
                    .resolveActivity(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                        PackageManager.MATCH_DEFAULT_ONLY,
                    )?.activityInfo
                    ?.packageName,
            )
        return isAuthorizedExternalMediaController(
            packageName = controller.packageName,
            isPackageNameVerified = controller.isPackageNameVerified,
            accessibilityPackages = accessibilityPackages,
            homePackages = homePackages,
            notificationListenerPackages = NotificationManagerCompat.getEnabledListenerPackages(this),
        )
    }

    private inner class AutomotiveSessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            Timber.tag(TAG).d(
                "Media controller connected trusted=%s version=%d",
                controller.isTrusted,
                controller.controllerVersion,
            )
            if (!controller.isTrusted) {
                return MediaSession.ConnectionResult.accept(
                    MediaSession.ConnectionResult.DEFAULT_UNTRUSTED_SESSION_COMMANDS,
                    if (isAuthorizedExternalMediaController(controller)) {
                        externalTransportPlayerCommands()
                    } else {
                        MediaSession.ConnectionResult.DEFAULT_UNTRUSTED_PLAYER_COMMANDS
                    },
                )
            }
            val sessionCommands =
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(MediaSessionConstants.CommandToggleLike)
                    .add(MediaSessionConstants.CommandToggleShuffle)
                    .add(MediaSessionConstants.CommandToggleStartRadio)
                    .build()
            return MediaSession.ConnectionResult.accept(
                sessionCommands,
                automotivePlayerCommands(),
            )
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            automotiveRootBrowsableOnly.remove(controller)
            Timber.tag(TAG).d("Media controller disconnected")
            super.onDisconnected(session, controller)
        }

        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            if (AndroidListenTogetherManager.isGuestPlaybackLocked && isGuestRestrictedPlayerCommand(playerCommand)) {
                return SessionError.ERROR_PERMISSION_DENIED
            }
            return super.onPlayerCommandRequest(session, controller, playerCommand)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                MediaSessionConstants.ACTION_TOGGLE_LIKE -> {
                    toggleFavorite()
                }

                MediaSessionConstants.ACTION_TOGGLE_SHUFFLE -> {
                    if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
                        return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
                    }
                    media3Player?.shuffleModeEnabled = !player.isShuffleEnabled
                }

                MediaSessionConstants.ACTION_TOGGLE_START_RADIO -> {
                    if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
                        return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
                    }
                    player.currentSong.value?.let(::playMix)
                }

                else -> {
                    return super.onCustomCommand(session, controller, customCommand, args)
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val browsableOnly =
                params?.extras?.getBoolean(MediaConstants.EXTRA_KEY_ROOT_CHILDREN_BROWSABLE_ONLY, false) == true
            automotiveRootBrowsableOnly[browser] = browsableOnly
            Timber.tag(TAG).d("Automotive library root requested browsableOnly=%s", browsableOnly)
            return Futures.immediateFuture(LibraryResult.ofItem(automotiveLibrary.rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future {
                if (page < 0 || pageSize <= 0) {
                    return@future LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                }
                try {
                    val items =
                        automotiveLibrary.children(
                            parentId = parentId,
                            page = page,
                            pageSize = pageSize,
                            rootBrowsableOnly = automotiveRootBrowsableOnly[browser] == true,
                        )
                    Timber.tag(TAG).d(
                        "Automotive library children loaded root=%s page=%d count=%d",
                        parentId == AutomotiveMediaIds.ROOT,
                        page,
                        items.size,
                    )
                    LibraryResult.ofItemList(items, params)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.tag(TAG).e(error, "Automotive library children failed")
                    LibraryResult.ofError(SessionError.ERROR_IO, params)
                }
            }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            serviceScope.future {
                try {
                    automotiveLibrary.item(mediaId)?.let { LibraryResult.ofItem(it, null) }
                        ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.tag(TAG).e(error, "Automotive library item lookup failed")
                    LibraryResult.ofError(SessionError.ERROR_IO)
                }
            }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            serviceScope.future {
                if (query.isBlank()) {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                } else {
                    try {
                        val count = automotiveLibrary.searchSongs(query).size
                        session.notifySearchResultChanged(browser, query, count, params)
                        LibraryResult.ofVoid(params)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.tag(TAG).e(error, "Automotive library search failed")
                        LibraryResult.ofError(SessionError.ERROR_IO, params)
                    }
                }
            }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future {
                if (query.isBlank() || page < 0 || pageSize <= 0) {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                } else {
                    try {
                        LibraryResult.ofItemList(automotiveLibrary.search(query, page, pageSize), params)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.tag(TAG).e(error, "Automotive library search results failed")
                        LibraryResult.ofError(SessionError.ERROR_IO, params)
                    }
                }
            }

        override fun onSetMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            serviceScope.future {
                val requestGeneration =
                    automotivePlaybackRequestGate.start(AndroidListenTogetherManager.isGuestPlaybackLocked)
                val requestedItem = mediaItems.singleOrNull()
                val selectedIndex = startIndex.takeIf(mediaItems.indices::contains) ?: 0
                val selectedItem = mediaItems.getOrNull(selectedIndex)
                val queueSelection = selectedItem?.mediaId?.let(AutomotiveMediaIds::queueSong)
                if (queueSelection != null) {
                    val activeQueueIndex = automotiveQueueIndex(selectedItem.mediaId, player.queueState.value.entries)
                    return@future automotivePlaybackRequestGate.resolve(
                        requestGeneration = requestGeneration,
                        mediaItems = mediaItems,
                        startIndex = selectedIndex,
                        startPositionMs = startPositionMs,
                        replacesQueue = false,
                        canApply =
                            activeQueueIndex != null &&
                                !AndroidListenTogetherManager.isGuestPlaybackLocked,
                    )
                }

                val pinnedQueue = requestedItem?.let { automotiveLibrary.resolvePinnedPlaylist(it) }
                val songQueue = requestedItem?.let(automotiveLibrary::resolveSongQueue)
                val individuallyResolvedSongs =
                    if (mediaItems.size != 1 || (pinnedQueue == null && songQueue == null)) {
                        mediaItems.map { automotiveLibrary.resolveSong(it) }
                    } else {
                        emptyList()
                    }
                val resolution =
                    resolveAutomotiveSongRequest(
                        requestedItemCount = mediaItems.size,
                        requestedStartIndex = startIndex,
                        pinnedSongs = pinnedQueue?.songs,
                        singleItemQueue = songQueue,
                        individuallyResolvedSongs = individuallyResolvedSongs,
                    )
                val songs = resolution?.songs.orEmpty()
                automotivePlaybackRequestGate.resolve(
                    requestGeneration = requestGeneration,
                    mediaItems = songs.map(automotiveLibrary::playableItem),
                    startIndex = resolution?.startIndex ?: startIndex,
                    startPositionMs = startPositionMs,
                    queueTitle = pinnedQueue?.title,
                    shuffleModeEnabled = pinnedQueue?.shuffle,
                    canApply = resolution != null && !AndroidListenTogetherManager.isGuestPlaybackLocked,
                )
            }
    }

    private fun syncDiscordState() {
        if (!externalReportingEnabled || !Settings.shared.enableDiscordIntegration) {
            DiscordRpcManager.clear()
            return
        }

        val song =
            player.currentSong.value ?: run {
                DiscordRpcManager.clear()
                return
            }
        val isPlaying = player.isPlaying.value

        val now = System.currentTimeMillis()
        val currentPosition = player.currentPosition.value
        val startTime = if (isPlaying) now - currentPosition else 0L
        val durationMs = player.duration.value
        val remainingMs = if (durationMs > 0) (durationMs - currentPosition).coerceAtLeast(0L) else null
        val endTime = if (isPlaying && remainingMs != null) now + remainingMs else null

        val artistName = song.artists.joinToString { it.name }.ifEmpty { getString(R.string.unknown_artist) }
        val songTitle = song.title

        val settings = Settings.shared
        val activity =
            DiscordActivityBuilder.build(
                song = song,
                artistName = artistName,
                albumName = song.album?.name,
                artistThumbnail = song.artists.firstOrNull()?.thumbnail,
                songTitle = songTitle,
                startTimestamp = startTime,
                endTimestamp = endTime,
                advancedMode = settings.discordAdvancedMode,
                activityType = settings.discordActivityType.toIntOrNull() ?: 2,
                activityName = settings.discordActivityName,
                stateTemplate = settings.discordStateTemplate,
                detailsTemplate = settings.discordDetailsTemplate,
                btn1Enabled = settings.discordButton1Enabled,
                btn1Label =
                    resolveDiscordButtonLabel(
                        settings.discordButton1Text,
                        DiscordDefaults.BUTTON1_LABEL,
                        getString(R.string.discord_button1_text_default),
                    ),
                btn1Url = settings.discordButton1Url,
                btn2Enabled = settings.discordButton2Enabled,
                btn2Label =
                    resolveDiscordButtonLabel(
                        settings.discordButton2Text,
                        DiscordDefaults.BUTTON2_LABEL,
                        getString(R.string.discord_button2_text_default),
                    ),
                btn2Url = settings.discordButton2Url,
                basicBtn1Label = getString(R.string.discord_button1_text_default),
                basicBtn2Label = getString(R.string.discord_button2_text_default),
                unknownAlbum = getString(R.string.discord_unknown_album),
            )

        DiscordRpcManager.setActivity(
            activity = activity,
            songId = song.id,
            isPlaying = isPlaying,
            status = PresenceStatus.Online,
        )
    }
}
