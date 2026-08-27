package com.metrolist.android.playback

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import timber.log.Timber

class DownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manager: SongDownloadManager by lazy { GlobalContext.get().get() }
    private var drainJob: Job? = null
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        foregroundStarted =
            try {
                ServiceCompat.startForeground(
                    this,
                    SongDownloadManager.NOTIFICATION_ID,
                    manager.aggregateNotification(),
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                )
                true
            } catch (e: RuntimeException) {
                Timber.tag(TAG).w(e, "foreground download quota is unavailable")
                stopSelf()
                false
            }
        if (!foregroundStarted) return
        manager.resetInterruptedDownloads()
        drainQueue()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (foregroundStarted) drainQueue()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun drainQueue() {
        if (drainJob?.isActive == true) return
        drainJob =
            serviceScope.launch {
                while (isActive && manager.processNext()) {
                    // SongDownloadManager updates the existing foreground notification.
                }
                if (!manager.hasRunnableDownloads()) {
                    ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
    }

    companion object {
        private const val TAG = "DownloadService"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            } catch (e: RuntimeException) {
                Timber.tag(TAG).w(e, "foreground download service start deferred")
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DownloadService::class.java))
        }
    }
}
