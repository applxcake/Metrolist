/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.metrolist.music.di.appModule
import com.metrolist.music.utils.CrashHandler
import org.koin.android.ext.koin.androidContext
import timber.log.Timber
import org.koin.core.context.startKoin

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        // Install crash handler and timber first
        CrashHandler.install(this)
        Timber.plant(Timber.DebugTree())

        startKoin {
            androidContext(this@App)
            modules(appModule)
        }

        val channel = NotificationChannel(
            "updates",
            "Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        )

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }
}
