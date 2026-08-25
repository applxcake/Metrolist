/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.app.Application
import com.metrolist.shared.settings.Settings
import io.sentry.Sentry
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
            options.sampleRate = 1.0
            options.tracesSampleRate = 1.0
            options.isDebug = false
            options.environment = "production"
            options.isSendDefaultPii = false
            options.isEnableUncaughtExceptionHandler = true
            options.isAnrEnabled = true
            options.isAttachAnrThreadDump = false
            options.isTombstoneEnabled = false
            options.isAttachRawTombstone = false
            options.addInAppInclude("com.metrolist")
            options.beforeSend =
                io.sentry.SentryOptions.BeforeSendCallback { event, _ ->
                    event.takeUnless { it.getTag("playback.recovered") == "true" }
                }
        }
    }
}
