/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.app.Application
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.SentryLevel
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

private const val APP_LAUNCH_MESSAGE = "app.launch"

internal fun androidSentryRelease(version: String): String = "com.metrolist.music.kmp@$version"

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
            options.release = androidSentryRelease(BuildConfig.APP_VERSION)
            BuildConfig.SOURCE_REVISION.takeIf(String::isNotBlank)?.let { options.setTag("source_revision", it) }
            options.sampleRate = 1.0
            options.tracesSampleRate = 0.0
            options.isDebug = false
            options.environment = "production"
            options.isSendDefaultPii = false
            options.isAttachServerName = false
            options.isEnableUncaughtExceptionHandler = true
            options.isEnableAutoSessionTracking = true
            options.isAnrEnabled = true
            options.isAttachAnrThreadDump = false
            options.isTombstoneEnabled = true
            options.isAttachRawTombstone = true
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
        Sentry.captureMessage(APP_LAUNCH_MESSAGE, SentryLevel.INFO)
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
