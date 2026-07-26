/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import io.sentry.Sentry

object SentryManager {
    @Synchronized
    fun initialize() {
        applyEnabled(Settings.shared.sentryEnabled)
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        Settings.shared.sentryEnabled = enabled
        if (Settings.shared.desktopPendingOnboardingSentryConsent.isNotBlank()) {
            Settings.shared.desktopPendingOnboardingSentryConsent = enabled.toString()
        }
        applyEnabled(enabled)
    }

    private fun applyEnabled(enabled: Boolean) {
        if (!enabled || !isPackagedApplication()) {
            Sentry.close()
            return
        }
        if (Sentry.isEnabled()) return

        Sentry.init { options ->
            options.dsn = "https://fe4474514a54a507252b26c60e229016@o4511744603193344.ingest.de.sentry.io/4511744608436304"
            options.sampleRate = 1.0
            options.tracesSampleRate = 1.0
            options.isDebug = System.getenv("SENTRY_DEBUG").toBoolean()
            options.release = "com.metrolist.desktop@${BuildConfig.APP_VERSION}"
            options.environment = System.getenv("SENTRY_ENVIRONMENT") ?: "production"
            options.isSendDefaultPii = false
            options.isEnableUncaughtExceptionHandler = true
            options.addInAppInclude("com.metrolist")
            options.beforeSend =
                io.sentry.SentryOptions.BeforeSendCallback { event, _ ->
                    event.takeUnless { it.getTag("playback.recovered") == "true" }
                }
        }
    }

    private fun isPackagedApplication(): Boolean {
        if (System.getenv("SENTRY_ENABLE_DEVELOPMENT").toBoolean()) return true
        val source =
            SentryManager::class.java.protectionDomain
                ?.codeSource
                ?.location ?: return false
        return source.protocol == "file" && source.path.endsWith(".jar", ignoreCase = true)
    }
}
