/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.app.Application
import com.metrolist.android.BuildConfig
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import io.sentry.ProfileLifecycle
import io.sentry.Sentry
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

object SentryManager {
    private lateinit var application: Application

    @Synchronized
    fun initialize(application: Application) {
        this.application = application
        applyEnabled(Settings.shared.sentryEnabled)
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        Settings.shared.sentryEnabled = enabled
        applyEnabled(enabled)
    }

    private fun applyEnabled(enabled: Boolean) {
        if (!enabled) {
            Sentry.close()
            return
        }
        if (Sentry.isEnabled()) return

        SentryAndroid.init(application) { options ->
            options.dsn = "https://fe4474514a54a507252b26c60e229016@o4511744603193344.ingest.de.sentry.io/4511744608436304"
            options.tracesSampleRate = 1.0
            options.profileSessionSampleRate = 1.0
            options.profileLifecycle = ProfileLifecycle.TRACE
            options.isStartProfilerOnAppStart = true
            options.isDebug = false
            options.environment = if (BuildConfig.DEBUG) "development" else "production"
            options.isEnableUncaughtExceptionHandler = false
            options.addInAppInclude("com.metrolist")
            options.beforeSend =
                SentryOptions.BeforeSendCallback { event, _ ->
                    event.takeUnless { it.throwable?.shouldReportPlaybackFailure() == false }
                }
        }
    }
}
