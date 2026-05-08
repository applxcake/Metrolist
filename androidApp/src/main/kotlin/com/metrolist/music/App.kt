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
import com.metrolist.music.utils.dataStore
import com.metrolist.shared.settings.initializeAndroidSettings
import com.metrolist.shared.state.coreModule
import com.metrolist.shared.youtube.di.sharedModule
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import timber.log.Timber

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        // Install crash handler and timber first
        CrashHandler.install(this)
        Timber.plant(Timber.DebugTree())

        AndroidContextProvider.applicationContext = applicationContext

        initializeAndroidSettings(dataStore)

        startKoin {
            androidContext(this@App)
            modules(coreModule, sharedModule, appModule)
        }

        val channel =
            NotificationChannel(
                "updates",
                "Updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            )

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }
}
