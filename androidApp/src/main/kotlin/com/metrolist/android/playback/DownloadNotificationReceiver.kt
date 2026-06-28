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
        val songId = intent.getStringExtra(SongDownloadManager.EXTRA_SONG_ID) ?: return
        val manager = GlobalContext.get().get<SongDownloadManager>()
        when (intent.action) {
            SongDownloadManager.ACTION_PAUSE -> manager.pause(songId)
            SongDownloadManager.ACTION_RESUME -> manager.resume(songId)
            SongDownloadManager.ACTION_CANCEL -> manager.cancel(songId)
        }
    }
}
