/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import io.sentry.Sentry
import io.sentry.SentryOptions

object SentryManager {
    @Synchronized
    fun initialize() {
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

        Sentry.init { options ->
            options.dsn = "https://fe4474514a54a507252b26c60e229016@o4511744603193344.ingest.de.sentry.io/4511744608436304"
            options.tracesSampleRate = 1.0
            options.isDebug = System.getenv("SENTRY_DEBUG").toBoolean()
            options.release = "com.metrolist.desktop@${BuildConfig.APP_VERSION}"
            options.environment = System.getenv("SENTRY_ENVIRONMENT") ?: "production"
            options.isEnableUncaughtExceptionHandler = false
            options.addInAppInclude("com.metrolist")
            options.beforeSend =
                SentryOptions.BeforeSendCallback { event, _ ->
                    event.takeUnless { it.throwable?.shouldReportPlaybackFailure() == false }
                }
        }
    }
}
