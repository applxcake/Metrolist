/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.SentryLevel
import io.sentry.SentryOptions

private const val APP_LAUNCH_MESSAGE = "app.launch"

internal fun desktopSentryRelease(version: String): String = "com.metrolist.desktop@$version"

object SentryManager {
    // Even Sentry.isEnabled() loads the SDK; keep opted-out sessions independent of it.
    @Volatile
    var isEnabled: Boolean = false
        private set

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
            shutdown()
            return
        }
        if (isEnabled) return

        Sentry.init { options ->
            configureDesktopSentry(
                options = options,
                release = desktopSentryRelease(BuildConfig.APP_VERSION),
                environment = System.getenv("SENTRY_ENVIRONMENT") ?: "production",
            )
        }
        isEnabled = Sentry.isEnabled()
        Sentry.startSession()
        Sentry.captureMessage(APP_LAUNCH_MESSAGE, SentryLevel.INFO)
    }

    @Synchronized
    fun shutdown() {
        if (!isEnabled) return
        isEnabled = false
        Sentry.endSession()
        Sentry.close()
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

internal fun configureDesktopSentry(
    options: SentryOptions,
    release: String,
    environment: String,
    sourceRevision: String = BuildConfig.SOURCE_REVISION,
) {
    options.dsn = "https://fe4474514a54a507252b26c60e229016@o4511744603193344.ingest.de.sentry.io/4511744608436304"
    options.sampleRate = 1.0
    options.tracesSampleRate = 0.0
    options.isDebug = System.getenv("SENTRY_DEBUG").toBoolean()
    options.release = release
    options.environment = environment
    sourceRevision.takeIf(String::isNotBlank)?.let { options.setTag("source_revision", it) }
    options.isSendDefaultPii = false
    options.isAttachServerName = false
    options.isEnableUncaughtExceptionHandler = true
    options.isEnableAutoSessionTracking = false
    options.addInAppInclude("com.metrolist")
    options.beforeBreadcrumb =
        SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
            breadcrumb.takeIf { it.category == "playback" }
        }
    options.beforeSend =
        SentryOptions.BeforeSendCallback { event, _ ->
            event.takeUnless { it.getTag("playback.recovered") == "true" }?.let(::sanitizeSentryEvent)
        }
}

internal fun sanitizeSentryEvent(event: SentryEvent): SentryEvent {
    event.serverName = null
    event.request = null
    event.message = event.message?.takeIf { it.formatted == APP_LAUNCH_MESSAGE }
    event.throwable = null
    event.exceptions?.forEach { exception ->
        exception.value = null
        exception.stacktrace?.frames?.forEach { it.vars = null }
    }
    event.threads?.forEach { thread ->
        if (thread.name.orEmpty().contains("://")) thread.name = "network-worker"
        thread.stacktrace?.frames?.forEach { it.vars = null }
    }
    event.breadcrumbs =
        event.breadcrumbs?.filter { it.category == "playback" }?.onEach { breadcrumb ->
            breadcrumb.message = null
            breadcrumb.data.keys.removeAll { !it.startsWith("playback.") }
        }
    event.extras = event.extras?.filterKeys { it.startsWith("playback.") }
    return event
}
