/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.koin.core.context.GlobalContext

class DownloadNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val manager = GlobalContext.get().get<SongDownloadManager>()
        when (intent.action) {
            SongDownloadManager.ACTION_PAUSE_ALL -> {
                manager.pauseAll()
            }

            SongDownloadManager.ACTION_RESUME_ALL -> {
                manager.resumeAll()
            }

            SongDownloadManager.ACTION_CANCEL_ALL -> {
                manager.cancelAll()
                DownloadService.stop(context)
            }
        }
    }
}
