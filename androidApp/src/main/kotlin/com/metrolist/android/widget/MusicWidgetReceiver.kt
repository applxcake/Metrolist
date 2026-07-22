/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.metrolist.android.playback.MusicService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MusicWidgetReceiver :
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        requestWidgetRefresh(context)
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY_PAUSE,
            ACTION_LIKE,
            ACTION_NEXT,
            ACTION_PREVIOUS,
            ACTION_UPDATE_WIDGET,
            -> startMusicService(context, intent.action!!)
        }
    }

    private fun requestWidgetRefresh(context: Context) {
        if (MusicService.isRunning) {
            startMusicService(context, ACTION_UPDATE_WIDGET)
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
        const val ACTION_PLAY_PAUSE = "com.metrolist.music.widget.PLAY_PAUSE"
        const val ACTION_LIKE = "com.metrolist.music.widget.LIKE"
        const val ACTION_NEXT = "com.metrolist.music.widget.NEXT"
        const val ACTION_PREVIOUS = "com.metrolist.music.widget.PREVIOUS"
        const val ACTION_UPDATE_WIDGET = "com.metrolist.music.widget.UPDATE_WIDGET"
    }
}
