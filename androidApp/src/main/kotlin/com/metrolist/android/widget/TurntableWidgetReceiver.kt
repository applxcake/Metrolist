/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.metrolist.android.playback.MusicService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class TurntableWidgetReceiver :
    AppWidgetProvider(),
    KoinComponent {
    private val widgetManager: MetrolistWidgetManager by inject()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        requestWidgetRefresh(context)
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TURNTABLE_PLAY_PAUSE -> startMusicService(context, MusicWidgetReceiver.ACTION_PLAY_PAUSE)
            ACTION_TURNTABLE_NEXT -> startMusicService(context, MusicWidgetReceiver.ACTION_NEXT)
            ACTION_TURNTABLE_PREVIOUS -> startMusicService(context, MusicWidgetReceiver.ACTION_PREVIOUS)
            ACTION_UPDATE_TURNTABLE_WIDGET -> requestWidgetRefresh(context)
        }
    }

    private fun requestWidgetRefresh(context: Context) {
        if (MusicService.isRunning) {
            startMusicService(context, MusicWidgetReceiver.ACTION_UPDATE_WIDGET)
        } else {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.Main).launch {
                runCatching {
                    widgetManager.updateWidgets(
                        title = context.getString(com.metrolist.android.R.string.not_playing),
                        artist = context.getString(com.metrolist.android.R.string.tap_to_play),
                        artworkUri = null,
                        isPlaying = false,
                        isLiked = false,
                    )
                }
                pendingResult.finish()
            }
        }
    }

    private fun startMusicService(
        context: Context,
        action: String,
    ) {
        runCatching {
            context.startService(
                Intent(context, MusicService::class.java).apply {
                    this.action = action
                },
            )
        }
    }

    companion object {
        const val ACTION_TURNTABLE_PLAY_PAUSE = "com.metrolist.music.widget.TURNTABLE_PLAY_PAUSE"
        const val ACTION_TURNTABLE_NEXT = "com.metrolist.music.widget.TURNTABLE_NEXT"
        const val ACTION_TURNTABLE_PREVIOUS = "com.metrolist.music.widget.TURNTABLE_PREVIOUS"
        const val ACTION_UPDATE_TURNTABLE_WIDGET = "com.metrolist.music.widget.UPDATE_TURNTABLE_WIDGET"
    }
}
