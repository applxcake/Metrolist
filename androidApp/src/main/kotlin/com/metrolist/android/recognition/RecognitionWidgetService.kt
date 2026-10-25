package com.metrolist.android.recognition

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.metrolist.android.App
import com.metrolist.android.R
import com.metrolist.android.widget.RecognizerWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Records and identifies a song for the home-screen widget and Quick Settings tile. */
class RecognitionWidgetService : Service() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var recognition: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            (application as App).startup.await()
            MusicRecognitionService.status.collectLatest { RecognizerWidgets.update(this@RecognitionWidgetService) }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // getForegroundService() requires startForeground() on every start, including the stop tap
        startInForeground()
        val running = recognition
        if (intent?.action == ACTION_START && running?.isActive == true) return START_NOT_STICKY
        recognition =
            if (running?.isActive == true) {
                scope.launch {
                    running.cancelAndJoin()
                    finish()
                }
            } else {
                scope.launch {
                    (application as App).startup.await()
                    MusicRecognitionService.recognize(this@RecognitionWidgetService)
                    finish()
                }
            }
        return START_NOT_STICKY
    }

    private suspend fun finish() {
        RecognizerWidgets.update(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.widget_recognizer_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = getString(R.string.widget_recognizer_channel_desc) },
        )
        val notification =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.widget_recognizer_name))
                .setContentText(getString(R.string.widget_recognizer_notification_text))
                .setOngoing(true)
                .setSilent(true)
                .build()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.metrolist.music.recognizer.START"
        const val ACTION_TOGGLE = "com.metrolist.music.widget.recognizer.TOGGLE"
        private const val CHANNEL_ID = "widget_recognition"
        private const val NOTIFICATION_ID = 1500
    }
}
