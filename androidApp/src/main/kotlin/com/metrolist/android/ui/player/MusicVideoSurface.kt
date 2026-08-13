package com.metrolist.android.ui.player

import android.graphics.Outline
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.PictureInPictureIcon

/**
 * Renders the video track of the shared playback [ExoPlayer] into a player artwork surface.
 * Fades in once the first frame is rendered and resets on media item transitions.
 */
@Composable
fun MusicVideoSurface(
    player: ExoPlayer?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    fillContainer: Boolean = false,
    showControls: Boolean = true,
    onFullscreenClick: (() -> Unit)? = null,
    onPiPClick: (() -> Unit)? = null,
    onPlayerError: ((PlaybackException) -> Unit)? = null,
) {
    var hasFrame by remember(player) { mutableStateOf(false) }
    var videoAspectRatio by remember(player) { mutableStateOf(player?.videoSize?.aspectRatioOrNull()) }
    val currentOnPlayerError by rememberUpdatedState(onPlayerError)
    val playerConnection = LocalPlayerConnection.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val videoAlpha by animateFloatAsState(
        targetValue = if (hasFrame) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "musicVideoFade",
    )

    DisposableEffect(player, playerConnection, lifecycleOwner) {
        var viewerReportedActive = false

        fun reportViewerActive(active: Boolean) {
            if (viewerReportedActive == active) return
            viewerReportedActive = active
            playerConnection?.setVideoViewerActive(active)
        }
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> if (player != null) reportViewerActive(true)
                    Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> reportViewerActive(false)
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (player != null && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            reportViewerActive(true)
        }

        var activeSourceId =
            player
                ?.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.toString()

        fun updateSource() {
            val sourceId =
                player
                    ?.currentMediaItem
                    ?.localConfiguration
                    ?.uri
                    ?.toString()
            if (musicVideoSourceChanged(activeSourceId, sourceId)) {
                hasFrame = false
                videoAspectRatio = null
                activeSourceId = sourceId
            }
        }
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    hasFrame = true
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    videoAspectRatio = videoSize.aspectRatioOrNull()
                }

                override fun onMediaItemTransition(
                    mediaItem: androidx.media3.common.MediaItem?,
                    reason: Int,
                ) {
                    updateSource()
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    updateSource()
                }

                override fun onPlayerError(error: PlaybackException) {
                    currentOnPlayerError?.invoke(error)
                }
            }
        player?.addListener(listener)

        onDispose {
            player?.removeListener(listener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            reportViewerActive(false)
        }
    }

    if (player == null) return

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier =
            modifier
                .then(if (!fillContainer) Modifier.aspectRatio(musicVideoContainerAspectRatio(videoAspectRatio)) else Modifier)
                .clip(shape)
                .background(Color.Black),
    ) {
        AndroidView(
            factory = { context ->
                LayoutInflater
                    .from(context)
                    .inflate(R.layout.music_video_player_view, null, false)
                    .let { it as PlayerView }
            },
            update = { view ->
                view.resizeMode =
                    if (fillContainer) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                view.outlineProvider = RoundedCornerOutlineProvider(cornerRadius.value * view.resources.displayMetrics.density)
                if (view.player !== player) {
                    view.player = player
                }
                view.clipToOutline = true
                view.invalidateOutline()
            },
            onRelease = { view -> view.player = null },
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .alpha(videoAlpha),
        )

        if (showControls && hasFrame) {
            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onPiPClick != null) {
                    FilledTonalIconButton(
                        onClick = onPiPClick,
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.5f),
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.size(32.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(
                            imageVector = PictureInPictureIcon,
                            contentDescription = stringResource(R.string.enter_pip),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (onFullscreenClick != null) {
                    FilledTonalIconButton(
                        onClick = onFullscreenClick,
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.5f),
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.size(32.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Fullscreen,
                            contentDescription = stringResource(R.string.enter_fullscreen),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

internal fun musicVideoContainerAspectRatio(videoAspectRatio: Float?): Float =
    videoAspectRatio?.takeIf { it.isFinite() && it > 0f } ?: DEFAULT_VIDEO_ASPECT_RATIO

internal fun musicVideoSourceChanged(
    previousSourceId: String?,
    currentSourceId: String?,
): Boolean = previousSourceId != currentSourceId

private const val DEFAULT_VIDEO_ASPECT_RATIO = 16f / 9f

private class RoundedCornerOutlineProvider(
    private val radiusPx: Float,
) : ViewOutlineProvider() {
    override fun getOutline(
        view: View,
        outline: Outline,
    ) {
        outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
    }
}

private fun VideoSize.aspectRatioOrNull(): Float? {
    if (width <= 0 || height <= 0) return null
    return ((width * pixelWidthHeightRatio) / height).takeIf { it.isFinite() && it > 0f }
}
