package com.metrolist.android.ui.components

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R
import com.metrolist.android.playback.buildVideoMediaSource
import com.metrolist.android.ui.player.AnimatedCoverCache
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.api.artwork.runYouTubeCanvasPlaybackClock
import com.metrolist.shared.api.artwork.youtubeCanvasClips
import com.metrolist.shared.api.artwork.youtubeCanvasSeekPrerollMs
import com.metrolist.shared.playback.SeekableMediaSource
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackResource

private const val TAG = "ArtworkVideo"
private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@OptIn(UnstableApi::class)
private fun buildCanvasMediaSource(
    context: Context,
    url: String,
    playbackResource: PlaybackResource?,
    mediaSourceFactory: DefaultMediaSourceFactory,
    clips: List<YouTubeCanvasClip>,
    useActualDurationForClips: Boolean,
    openSources: MutableList<SeekableMediaSource>,
): MediaSource {
    fun source(): MediaSource =
        if (playbackResource != null) {
            checkNotNull(
                buildVideoMediaSource(
                    context,
                    playbackResource,
                    GlobalYouTube.client,
                    onVideoSourceOpened = { openSources += it },
                    sabrSeekPrerollMs =
                        youtubeCanvasSeekPrerollMs(clips, useActualDurationForClips)
                            ?: SabrInputStream.DEFAULT_SEEK_PREROLL_MS,
                ),
            )
        } else {
            mediaSourceFactory.createMediaSource(MediaItem.fromUri(url))
        }
    return if (clips.isEmpty() || playbackResource?.hasSabrVideo == true) {
        source()
    } else {
        ConcatenatingMediaSource(
            *clips
                .map { clip ->
                    ClippingMediaSource(source(), clip.startMs * 1_000L, clip.endMs * 1_000L)
                }.toTypedArray(),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AnimatedCoverVideo(
    url: String,
    modifier: Modifier = Modifier,
    headers: Map<String, String> = emptyMap(),
    playbackResource: PlaybackResource? = null,
    clips: List<YouTubeCanvasClip> = emptyList(),
    useActualDurationForClips: Boolean = false,
    onError: (() -> Unit)? = null,
    onReadyChanged: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnError = rememberUpdatedState(onError)
    val currentOnReadyChanged = rememberUpdatedState(onReadyChanged)
    var sabrClips by remember(url, playbackResource, clips, useActualDurationForClips) { mutableStateOf(clips) }
    val openSources = remember(url, headers, playbackResource, clips, useActualDurationForClips) { mutableListOf<SeekableMediaSource>() }
    val videoPlayer =
        remember(url, headers, playbackResource, clips, useActualDurationForClips) {
            val trackSelector =
                DefaultTrackSelector(context).apply {
                    parameters =
                        buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .setTrackTypeDisabled(C.TRACK_TYPE_METADATA, true)
                            .build()
                }
            val loadControl =
                DefaultLoadControl
                    .Builder()
                    .setBufferDurationsMs(10_000, 30_000, 1_000, 2_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            val mediaSourceFactory =
                DefaultMediaSourceFactory(context).setDataSourceFactory(
                    AnimatedCoverCache.createDataSourceFactory(context, headers),
                )
            val builder =
                ExoPlayer
                    .Builder(context)
                    .setTrackSelector(trackSelector)
                    .setLoadControl(loadControl)
            builder.setMediaSourceFactory(mediaSourceFactory)
            val player = builder.build()
            try {
                player.apply {
                    volume = 0f
                    repeatMode =
                        if (playbackResource?.hasSabrVideo == true && clips.isNotEmpty()) {
                            Player.REPEAT_MODE_OFF
                        } else {
                            Player.REPEAT_MODE_ALL
                        }
                    setMediaSource(
                        buildCanvasMediaSource(
                            context,
                            url,
                            playbackResource,
                            mediaSourceFactory,
                            clips,
                            useActualDurationForClips,
                            openSources,
                        ),
                    )
                    prepare()
                    YtLogger.d(TAG, "Prepared artwork video player")
                }
            } catch (error: Exception) {
                YtLogger.e(TAG, "Artwork video preparation failed", error)
                player.release()
                openSources.forEach(SeekableMediaSource::close)
                null
            }
        }

    if (videoPlayer == null) {
        LaunchedEffect(url, playbackResource, clips, useActualDurationForClips) {
            currentOnReadyChanged.value?.invoke(false)
            currentOnError.value?.invoke()
        }
        return
    }

    var hasRenderedFrame by remember(videoPlayer) { mutableStateOf(false) }
    DisposableEffect(videoPlayer) {
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    YtLogger.d(TAG, "Rendered first artwork video frame")
                    if (!hasRenderedFrame) {
                        hasRenderedFrame = true
                        currentOnReadyChanged.value?.invoke(true)
                    }
                }

                var actualClipsApplied = false

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState != Player.STATE_READY || !useActualDurationForClips || clips.isNotEmpty() ||
                        actualClipsApplied
                    ) {
                        return
                    }
                    val duration = videoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: return
                    val actualClips = youtubeCanvasClips(duration)
                    if (actualClips.isEmpty()) return
                    actualClipsApplied = true
                    if (playbackResource?.hasSabrVideo == true) {
                        videoPlayer.repeatMode = Player.REPEAT_MODE_OFF
                        sabrClips = actualClips
                        return
                    }
                    val mediaSourceFactory =
                        DefaultMediaSourceFactory(context).setDataSourceFactory(
                            AnimatedCoverCache.createDataSourceFactory(context, headers),
                        )
                    try {
                        videoPlayer.setMediaSource(
                            buildCanvasMediaSource(
                                context,
                                url,
                                playbackResource,
                                mediaSourceFactory,
                                actualClips,
                                useActualDurationForClips,
                                openSources,
                            ),
                        )
                        videoPlayer.prepare()
                    } catch (error: Exception) {
                        YtLogger.e(TAG, "Artwork video preparation failed", error)
                        hasRenderedFrame = false
                        currentOnReadyChanged.value?.invoke(false)
                        currentOnError.value?.invoke()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    YtLogger.e(TAG, "Artwork video playback failed: ${error.errorCodeName}", error)
                    hasRenderedFrame = false
                    currentOnReadyChanged.value?.invoke(false)
                    currentOnError.value?.invoke()
                }
            }
        videoPlayer.addListener(listener)
        onDispose {
            currentOnReadyChanged.value?.invoke(false)
            videoPlayer.removeListener(listener)
            videoPlayer.release()
            openSources.forEach(SeekableMediaSource::close)
            YtLogger.d(TAG, "Released artwork video player")
        }
    }
    LaunchedEffect(videoPlayer, sabrClips) {
        if (playbackResource?.hasSabrVideo == true) {
            runYouTubeCanvasPlaybackClock(
                clips = sabrClips,
                currentPositionMs = { videoPlayer.currentPosition },
                isPlaying = { videoPlayer.isPlaying },
                playWhenReady = { videoPlayer.playWhenReady },
                isEnded = { videoPlayer.playbackState == Player.STATE_ENDED },
                updatePlaybackPosition = { position -> openSources.forEach { it.updatePlaybackPosition(position) } },
                seekTo = videoPlayer::seekTo,
            )
        }
    }
    LifecycleStartEffect(videoPlayer) {
        videoPlayer.play()
        onStopOrDispose { videoPlayer.pause() }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (hasRenderedFrame) 1f else 0f,
        animationSpec = tween(400, easing = M3EmphasizedEasing),
        label = "animatedCoverVideoAlpha",
    )

    key(url) {
        AndroidView(
            factory = {
                (LayoutInflater.from(it).inflate(R.layout.music_video_player_view, null, false) as PlayerView).apply {
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(Color.TRANSPARENT)
                    player = videoPlayer
                }
            },
            update = { it.player = videoPlayer },
            onRelease = { it.player = null },
            modifier = modifier.graphicsLayer { alpha = videoAlpha },
        )
    }
}
