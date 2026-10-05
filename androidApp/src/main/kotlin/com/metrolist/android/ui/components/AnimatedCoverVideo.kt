package com.metrolist.android.ui.components

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R
import com.metrolist.android.playback.buildVideoMediaSource
import com.metrolist.android.ui.player.AnimatedCoverCache
import com.metrolist.android.ui.player.CanvasCache
import com.metrolist.android.ui.player.canvasCacheIdentity
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.api.artwork.runYouTubeCanvasPlaybackClock
import com.metrolist.shared.api.artwork.youtubeCanvasSeekPrerollMs
import com.metrolist.shared.playback.SeekableMediaSource
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAG = "ArtworkVideo"

@OptIn(UnstableApi::class)
private fun buildCanvasMediaSource(
    context: Context,
    url: String,
    playbackResource: PlaybackResource?,
    mediaSourceFactory: DefaultMediaSourceFactory,
    openSources: MutableList<SeekableMediaSource>,
    cacheKey: String?,
    clips: List<YouTubeCanvasClip>,
): MediaSource =
    if (playbackResource != null && !CanvasCache.isCachedUrl(url)) {
        checkNotNull(
            buildVideoMediaSource(
                context,
                playbackResource,
                GlobalYouTube.client,
                onVideoSourceOpened = { openSources += it },
                sabrSeekPrerollMs = youtubeCanvasSeekPrerollMs(clips, false) ?: SabrInputStream.DEFAULT_SEEK_PREROLL_MS,
                cacheDataSource =
                    cacheKey?.let { key ->
                        { upstream ->
                            CanvasCache.get(context).factory(
                                key = key,
                                upstream = upstream,
                                identity = playbackResource.canvasCacheIdentity(),
                                mimeType = playbackResource.videoMimeType,
                                durationMs = playbackResource.durationSeconds?.times(1000),
                            )
                        }
                    },
            ),
        )
    } else {
        mediaSourceFactory.createMediaSource(MediaItem.fromUri(url))
    }

@OptIn(UnstableApi::class)
@Composable
fun AnimatedCoverVideo(
    url: String,
    modifier: Modifier = Modifier,
    headers: Map<String, String> = emptyMap(),
    playbackResource: PlaybackResource? = null,
    onError: (() -> Unit)? = null,
    onReadyChanged: ((Boolean) -> Unit)? = null,
    cacheKey: String? = null,
    playing: Boolean = true,
    clips: List<YouTubeCanvasClip> = emptyList(),
    dataSourceFactory: DataSource.Factory? = null,
    onFrame: ((ImageBitmap?) -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnError = rememberUpdatedState(onError)
    val currentOnReadyChanged = rememberUpdatedState(onReadyChanged)
    val currentOnFrame = rememberUpdatedState(onFrame)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var textureView by remember(url, playbackResource) { mutableStateOf<TextureView?>(null) }
    val openSources =
        remember(url, headers, playbackResource, cacheKey, dataSourceFactory) {
            mutableListOf<SeekableMediaSource>()
        }
    val videoPlayer =
        remember(url, headers, playbackResource, cacheKey, dataSourceFactory) {
            val mediaSourceFactory =
                DefaultMediaSourceFactory(context).setDataSourceFactory(
                    when {
                        dataSourceFactory != null -> {
                            dataSourceFactory
                        }

                        CanvasCache.isCachedUrl(url) -> {
                            CanvasCache.get(context).factory(url, null)
                        }

                        cacheKey != null && playbackResource == null -> {
                            CanvasCache.get(context).factory(
                                cacheKey,
                                DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers),
                                identity = url,
                            )
                        }

                        else -> {
                            AnimatedCoverCache.createDataSourceFactory(context, headers)
                        }
                    },
                )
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
                    repeatMode = Player.REPEAT_MODE_ALL
                    setMediaSource(
                        buildCanvasMediaSource(
                            context,
                            url,
                            playbackResource,
                            mediaSourceFactory,
                            openSources,
                            cacheKey,
                            clips,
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
        LaunchedEffect(url, playbackResource) {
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

                override fun onPlayerError(error: PlaybackException) {
                    YtLogger.e(TAG, "Artwork video playback failed: ${error.errorCodeName}", error)
                    hasRenderedFrame = false
                    currentOnFrame.value?.invoke(null)
                    currentOnReadyChanged.value?.invoke(false)
                    currentOnError.value?.invoke()
                }
            }
        videoPlayer.addListener(listener)
        onDispose {
            currentOnReadyChanged.value?.invoke(false)
            currentOnFrame.value?.invoke(null)
            videoPlayer.removeListener(listener)
            videoPlayer.release()
            openSources.forEach(SeekableMediaSource::close)
            YtLogger.d(TAG, "Released artwork video player")
        }
    }
    LaunchedEffect(videoPlayer, clips) {
        if (playbackResource?.hasSabrVideo == true || clips.isNotEmpty()) {
            runYouTubeCanvasPlaybackClock(
                clips = clips,
                currentPositionMs = { videoPlayer.currentPosition },
                isPlaying = { videoPlayer.isPlaying },
                playWhenReady = { videoPlayer.playWhenReady },
                isEnded = { videoPlayer.playbackState == Player.STATE_ENDED },
                updatePlaybackPosition = { position -> openSources.forEach { it.updatePlaybackPosition(position) } },
                seekTo = videoPlayer::seekTo,
            )
        }
    }
    LifecycleStartEffect(videoPlayer, playing) {
        videoPlayer.playWhenReady = playing
        onStopOrDispose { videoPlayer.pause() }
    }

    LaunchedEffect(videoPlayer, textureView, onFrame != null, hasRenderedFrame, lifecycle) {
        if (onFrame == null || !hasRenderedFrame) return@LaunchedEffect
        val texture = textureView ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                // Sample the existing decoder at low resolution; the blur does not need full-rate frames.
                if (texture.isAvailable && texture.width > 0 && texture.height > 0) {
                    val width = (64L * texture.width / maxOf(texture.width, texture.height)).toInt().coerceAtLeast(1)
                    val height = (64L * texture.height / maxOf(texture.width, texture.height)).toInt().coerceAtLeast(1)
                    runCatching { texture.getBitmap(width, height) }
                        .getOrNull()
                        ?.let { currentOnFrame.value?.invoke(it.asImageBitmap()) }
                }
                delay(500L)
            }
        }
    }

    key(url) {
        AndroidView(
            factory = {
                (LayoutInflater.from(it).inflate(R.layout.music_video_player_view, null, false) as PlayerView).apply {
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(Color.TRANSPARENT)
                    player = videoPlayer
                    textureView = videoSurfaceView as? TextureView
                }
            },
            update = { it.player = videoPlayer },
            onRelease = { it.player = null },
            modifier = modifier.graphicsLayer { alpha = if (hasRenderedFrame) 1f else 0f },
        )
    }
}
