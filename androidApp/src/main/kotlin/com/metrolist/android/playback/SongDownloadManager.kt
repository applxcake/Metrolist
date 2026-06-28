/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

class SongDownloadManager(
    private val context: Context,
    private val audioCacheManager: AudioCacheManager,
) {
    private val semaphore = Semaphore(3)
    private val activeDownloads = ConcurrentHashMap<String, DownloadTask>()

    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun pause(songId: String) {
        activeDownloads[songId]?.let { task ->
            task.control.pause()
            showProgressNotification(task, force = true)
        }
    }

    fun resume(songId: String) {
        activeDownloads[songId]?.let { task ->
            task.control.resume()
            showProgressNotification(task, force = true)
        }
    }

    fun cancel(songId: String) {
        activeDownloads[songId]?.let { task ->
            task.control.cancel()
            showProgressNotification(task, force = true)
        }
    }

    suspend fun download(song: SongItem): Boolean =
        withContext(Dispatchers.IO + NonCancellable) {
            if (song.id.isBlank()) return@withContext false
            if (!hasNotificationPermission()) return@withContext false
            val task = DownloadTask(song.id, song.title.ifBlank { song.id }, AudioDownloadControl())
            if (activeDownloads.putIfAbsent(song.id, task) != null) return@withContext true
            showProgressNotification(task, force = true)

            try {
                semaphore.withPermit {
                    val resource = resolvePlaybackResource(song) ?: return@withPermit false
                    audioCacheManager.downloadSong(
                        song = song,
                        resource = resource,
                        control = task.control,
                    ) { downloadedBytes, totalBytes ->
                        task.downloadedBytes = downloadedBytes
                        task.totalBytes = totalBytes
                        showProgressNotification(task)
                    }
                    showCompleteNotification(task)
                    true
                }
            } catch (e: Exception) {
                if (task.control.isCancelled) {
                    showCancelledNotification(task)
                } else {
                    showFailedNotification(task)
                    Timber.tag(TAG).w(e, "download failed songId=%s", song.id)
                }
                false
            } finally {
                activeDownloads.remove(song.id)
            }
        }

    suspend fun downloadAll(songs: List<SongItem>): Int =
        withContext(Dispatchers.IO + NonCancellable) {
            var completed = 0
            songs.distinctBy { it.id }.forEach { song ->
                if (download(song)) completed += 1
            }
            completed
        }

    suspend fun downloadAlbum(albumId: String): Int =
        withContext(Dispatchers.IO + NonCancellable) {
            val songs = GlobalYouTubeRepository.instance.getAlbum(albumId)?.songs ?: emptyList()
            downloadAll(songs)
        }

    suspend fun downloadPlaylist(playlistId: String): Int =
        withContext(Dispatchers.IO + NonCancellable) {
            val data = GlobalYouTubeRepository.instance.getPlaylist(playlistId)
            downloadAll(data.values.flatten().filterIsInstance<SongItem>())
        }

    private suspend fun resolvePlaybackResource(song: SongItem): PlaybackResource? {
        val resolver = GlobalYouTubeRepository.streamResolver
        if (resolver != null) {
            return resolver.resolve(song.id, song.toContentHints(), resolveAudioQuality())
        }

        return GlobalYouTubeRepository.instance.getStreamUrl(song.id)?.let { url ->
            PlaybackResource(
                videoId = song.id,
                url = url,
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
            )
        }
    }

    private fun resolveAudioQuality(): AudioQuality =
        try {
            AudioQuality.valueOf(Settings.shared.audioQuality)
        } catch (_: Exception) {
            AudioQuality.AUTO
        }

    private fun showProgressNotification(
        task: DownloadTask,
        force: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - task.lastNotificationAt < NOTIFICATION_THROTTLE_MS) return
        task.lastNotificationAt = now

        val totalBytes = task.totalBytes
        val progressPercent =
            if (totalBytes != null && totalBytes > 0L) {
                ((task.downloadedBytes * 100) / totalBytes).coerceIn(0L, 100L).toInt()
            } else {
                0
            }
        val actionText = if (task.control.isPaused) "Resume" else "Pause"
        val actionIntent = if (task.control.isPaused) ACTION_RESUME else ACTION_PAUSE
        val actionIcon = if (task.control.isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
        val status =
            when {
                task.control.isCancelled -> "Cancelling"
                task.control.isPaused -> "Paused"
                else -> "Downloading"
            }

        notify(
            task.notificationId,
            baseBuilder(task)
                .setContentTitle(status)
                .setContentText(task.title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progressPercent, totalBytes == null)
                .addAction(actionIcon, actionText, actionPendingIntent(actionIntent, task.songId))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", actionPendingIntent(ACTION_CANCEL, task.songId))
                .build(),
        )
    }

    private fun showCompleteNotification(task: DownloadTask) {
        notify(
            task.notificationId,
            baseBuilder(task)
                .setContentTitle("Download complete")
                .setContentText(task.title)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
                .build(),
        )
    }

    private fun showCancelledNotification(task: DownloadTask) {
        NotificationManagerCompat.from(context).cancel(task.notificationId)
    }

    private fun showFailedNotification(task: DownloadTask) {
        notify(
            task.notificationId,
            baseBuilder(task)
                .setContentTitle("Download failed")
                .setContentText(task.title)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
                .build(),
        )
    }

    private fun baseBuilder(task: DownloadTask): NotificationCompat.Builder =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentIntent(openAppPendingIntent())
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)

    private fun notify(
        notificationId: Int,
        notification: android.app.Notification,
    ) {
        if (!hasNotificationPermission()) return
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Timber.tag(TAG).w(e, "download notification permission denied")
        }
    }

    private fun openAppPendingIntent(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun actionPendingIntent(
        action: String,
        songId: String,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            (action + songId).hashCode(),
            Intent(context, DownloadNotificationReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_SONG_ID, songId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private data class DownloadTask(
        val songId: String,
        val title: String,
        val control: AudioDownloadControl,
        var downloadedBytes: Long = 0L,
        var totalBytes: Long? = null,
        var lastNotificationAt: Long = 0L,
    ) {
        val notificationId: Int = NOTIFICATION_ID_BASE + songId.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) % 100_000 }
    }

    companion object {
        const val CHANNEL_ID = "downloads"
        const val ACTION_PAUSE = "com.metrolist.android.action.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "com.metrolist.android.action.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "com.metrolist.android.action.DOWNLOAD_CANCEL"
        const val EXTRA_SONG_ID = "song_id"
        private const val TAG = "SongDownloadManager"
        private const val NOTIFICATION_ID_BASE = 20_000
        private const val NOTIFICATION_THROTTLE_MS = 750L
    }
}
