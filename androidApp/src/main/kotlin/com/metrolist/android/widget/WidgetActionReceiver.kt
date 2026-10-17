package com.metrolist.android.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.metrolist.android.App
import com.metrolist.android.MainActivity
import com.metrolist.android.playback.MusicService
import timber.log.Timber
import java.util.UUID

internal const val EXTRA_WIDGET_COMMAND_TOKEN = "com.metrolist.android.widget.COMMAND_TOKEN"
internal val WIDGET_COMMAND_TOKEN: String = UUID.randomUUID().toString()

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (!(context.applicationContext as App).startup.isReady) return
        val serviceAction =
            when (intent.action) {
                MusicWidgetReceiver.ACTION_PLAY_PAUSE,
                MusicWidgetReceiver.ACTION_LIKE,
                MusicWidgetReceiver.ACTION_NEXT,
                MusicWidgetReceiver.ACTION_PREVIOUS,
                MusicWidgetReceiver.ACTION_UPDATE_WIDGET,
                PlaylistWidgetReceiver.ACTION_PLAY_TARGET,
                -> intent.action

                TurntableWidgetReceiver.ACTION_TURNTABLE_PLAY_PAUSE -> MusicWidgetReceiver.ACTION_PLAY_PAUSE

                TurntableWidgetReceiver.ACTION_TURNTABLE_NEXT -> MusicWidgetReceiver.ACTION_NEXT

                TurntableWidgetReceiver.ACTION_TURNTABLE_PREVIOUS -> MusicWidgetReceiver.ACTION_PREVIOUS

                TurntableWidgetReceiver.ACTION_UPDATE_TURNTABLE_WIDGET -> MusicWidgetReceiver.ACTION_UPDATE_WIDGET

                else -> null
            } ?: return

        try {
            val serviceIntent =
                Intent(context, MusicService::class.java).apply {
                    action = serviceAction
                    putExtra(EXTRA_WIDGET_COMMAND_TOKEN, WIDGET_COMMAND_TOKEN)
                    if (serviceAction == PlaylistWidgetReceiver.ACTION_PLAY_TARGET) {
                        putExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TYPE, intent.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TYPE))
                        putExtra(PlaylistWidgetReceiver.EXTRA_TARGET_ID, intent.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_ID))
                        putExtra(
                            PlaylistWidgetReceiver.EXTRA_TARGET_TITLE,
                            intent.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TITLE),
                        )
                    }
                }
            when {
                MusicService.isRunning -> context.startService(serviceIntent)
                serviceAction == PlaylistWidgetReceiver.ACTION_PLAY_TARGET -> ContextCompat.startForegroundService(context, serviceIntent)
                else -> return
            }
        } catch (error: RuntimeException) {
            Timber.w(error, "Widget action could not start playback service")
            if (serviceAction == PlaylistWidgetReceiver.ACTION_PLAY_TARGET) {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        action = MainActivity.ACTION_OPEN_WIDGET_TARGET
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(
                            MainActivity.EXTRA_WIDGET_TARGET_TYPE,
                            intent.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TYPE),
                        )
                        putExtra(
                            MainActivity.EXTRA_WIDGET_TARGET_ID,
                            intent.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_ID),
                        )
                    },
                )
            }
        }
    }
}
