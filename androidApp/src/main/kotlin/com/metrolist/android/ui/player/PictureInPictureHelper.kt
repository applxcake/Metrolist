package com.metrolist.android.ui.player

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import androidx.media3.common.VideoSize
import com.metrolist.android.R
import com.metrolist.android.widget.EXTRA_WIDGET_COMMAND_TOKEN
import com.metrolist.android.widget.MusicWidgetReceiver
import com.metrolist.android.widget.WIDGET_COMMAND_TOKEN
import com.metrolist.android.widget.WidgetActionReceiver
import timber.log.Timber

object PictureInPictureHelper {
    private const val MIN_ASPECT_RATIO = 0.41841f
    private const val MAX_ASPECT_RATIO = 2.39f

    fun enterPictureInPicture(
        activity: Activity,
        isPlaying: Boolean,
        videoSize: VideoSize?,
        hasVideo: Boolean = true,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = buildPipParams(activity, isPlaying, videoSize, hasVideo = hasVideo, canAutoEnter = false)
                activity.enterPictureInPictureMode(params)
            } catch (e: Exception) {
                Timber.tag("PictureInPictureHelper").e(e, "Failed to enter PiP mode")
            }
        }
    }

    fun updatePictureInPictureParams(
        activity: Activity,
        isPlaying: Boolean,
        videoSize: VideoSize?,
        hasVideo: Boolean = true,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val inPip = activity.isInPictureInPictureMode
                if (inPip || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hasVideo)) {
                    val params = buildPipParams(activity, isPlaying, videoSize, hasVideo = hasVideo, canAutoEnter = hasVideo && isPlaying)
                    activity.setPictureInPictureParams(params)
                }
            } catch (e: Exception) {
                Timber.tag("PictureInPictureHelper").e(e, "Failed to update PiP params")
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPipParams(
        context: Context,
        isPlaying: Boolean,
        videoSize: VideoSize?,
        hasVideo: Boolean = true,
        canAutoEnter: Boolean = false,
    ): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()

        val aspectRatio = calculatePipAspectRatio(videoSize, hasVideo)
        builder.setAspectRatio(aspectRatio)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(canAutoEnter)
        }

        val actions = ArrayList<RemoteAction>(3)

        // Previous Action
        val prevIntent =
            Intent(context, WidgetActionReceiver::class.java).apply {
                action = MusicWidgetReceiver.ACTION_PREVIOUS
                putExtra(EXTRA_WIDGET_COMMAND_TOKEN, WIDGET_COMMAND_TOKEN)
            }
        val prevPendingIntent =
            PendingIntent.getBroadcast(
                context,
                101,
                prevIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        actions.add(
            RemoteAction(
                Icon.createWithResource(context, R.drawable.ic_widget_skip_previous),
                context.getString(R.string.previous),
                context.getString(R.string.previous),
                prevPendingIntent,
            ),
        )

        // Play/Pause Action
        val playPauseIntent =
            Intent(context, WidgetActionReceiver::class.java).apply {
                action = MusicWidgetReceiver.ACTION_PLAY_PAUSE
                putExtra(EXTRA_WIDGET_COMMAND_TOKEN, WIDGET_COMMAND_TOKEN)
            }
        val playPausePendingIntent =
            PendingIntent.getBroadcast(
                context,
                102,
                playPauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val playPauseIcon = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        val playPauseText = context.getString(if (isPlaying) R.string.pause else R.string.play)
        actions.add(
            RemoteAction(
                Icon.createWithResource(context, playPauseIcon),
                playPauseText,
                playPauseText,
                playPausePendingIntent,
            ),
        )

        // Next Action
        val nextIntent =
            Intent(context, WidgetActionReceiver::class.java).apply {
                action = MusicWidgetReceiver.ACTION_NEXT
                putExtra(EXTRA_WIDGET_COMMAND_TOKEN, WIDGET_COMMAND_TOKEN)
            }
        val nextPendingIntent =
            PendingIntent.getBroadcast(
                context,
                103,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        actions.add(
            RemoteAction(
                Icon.createWithResource(context, R.drawable.ic_widget_skip_next),
                context.getString(R.string.next),
                context.getString(R.string.next),
                nextPendingIntent,
            ),
        )

        builder.setActions(actions)

        return builder.build()
    }

    private fun calculatePipAspectRatio(
        videoSize: VideoSize?,
        hasVideo: Boolean,
    ): Rational {
        if (!hasVideo || videoSize == null || videoSize.width <= 0 || videoSize.height <= 0) {
            return Rational(1, 1)
        }
        val pixelRatio =
            if (videoSize.pixelWidthHeightRatio.isFinite() && videoSize.pixelWidthHeightRatio > 0f) {
                videoSize.pixelWidthHeightRatio
            } else {
                1f
            }
        val rawRatio = (videoSize.width.toFloat() * pixelRatio) / videoSize.height.toFloat()
        if (!rawRatio.isFinite() || rawRatio <= 0f) {
            return Rational(1, 1)
        }
        val clampedRatio = rawRatio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        return Rational((clampedRatio * 1000).toInt(), 1000)
    }
}
