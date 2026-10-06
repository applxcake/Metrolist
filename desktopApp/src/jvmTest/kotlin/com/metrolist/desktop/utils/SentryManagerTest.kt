package com.metrolist.desktop.utils

import com.metrolist.desktop.playback.PlaybackErrorReporter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlaybackErrorContext
import com.metrolist.shared.playback.PlaybackFailure
import io.sentry.Breadcrumb
import io.sentry.Hint
import io.sentry.ITransportFactory
import io.sentry.Sentry
import io.sentry.SentryEnvelope
import io.sentry.SentryEvent
import io.sentry.SentryOptions
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryException
import io.sentry.protocol.SentryStackFrame
import io.sentry.protocol.SentryStackTrace
import io.sentry.protocol.SentryThread
import io.sentry.transport.ITransport
import io.sentry.transport.RateLimiter
import java.io.File
import java.net.URLClassLoader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SentryManagerTest {
    @Test
    fun disabledReportingDoesNotLoadTheSdk() {
        val urls =
            generateSequence(javaClass.classLoader) { it.parent }
                .filterIsInstance<URLClassLoader>()
                .flatMap { it.urLs.asSequence() }
                .plus(System.getProperty("java.class.path").split(File.pathSeparator).map { File(it).toURI().toURL() })
                .distinct()
                .toList()
        assertTrue(urls.isNotEmpty())
        val blocked = mutableListOf<String>()
        val loader =
            object : URLClassLoader(urls.toTypedArray(), ClassLoader.getPlatformClassLoader()) {
                override fun loadClass(
                    name: String,
                    resolve: Boolean,
                ): Class<*> {
                    if (name.startsWith("io.sentry.")) {
                        blocked.add(name)
                        throw ClassNotFoundException(name)
                    }
                    return super.loadClass(name, resolve)
                }
            }
        loader.use {
            it.loadClass(DisabledTelemetryProbe::class.java.name).getMethod("run").invoke(null)
        }
        assertTrue(blocked.isEmpty(), "Disabled telemetry loaded Sentry classes: $blocked")
    }

    @Test
    fun usesStableDesktopReleaseName() {
        assertEquals("com.metrolist.desktop@14.0.0-a16", desktopSentryRelease("14.0.0-a16"))
    }

    @Test
    fun carriesSourceRevisionIntoEvents() {
        val options = SentryOptions()
        val revision = "0123456789abcdef0123456789abcdef01234567"

        configureDesktopSentry(options, "release", "test", revision)

        assertEquals(revision, options.tags["source_revision"])
    }

    @Test
    fun sanitizerKeepsTheSafeLaunchPing() {
        val event =
            SentryEvent().apply {
                message = Message().apply { formatted = "app.launch" }
            }

        sanitizeSentryEvent(event)

        assertEquals("app.launch", event.message?.formatted)
    }

    @Test
    fun capturesOnlySanitizedDataInTheActualEnvelope() {
        val captured = AtomicReference<SentryEvent>()
        val sent = CountDownLatch(1)
        Sentry.init { options ->
            configureDesktopSentry(options, desktopSentryRelease("test"), "test")
            options.isEnableUncaughtExceptionHandler = false
            options.setTransportFactory(
                ITransportFactory { transportOptions, _ ->
                    object : ITransport {
                        private val rateLimiter = RateLimiter(transportOptions)

                        override fun send(
                            envelope: SentryEnvelope,
                            hint: Hint,
                        ) {
                            envelope.items.forEach { item ->
                                runCatching { item.getEvent(transportOptions.serializer) }
                                    .getOrNull()
                                    ?.let {
                                        captured.set(it)
                                        sent.countDown()
                                    }
                            }
                        }

                        override fun flush(timeoutMillis: Long) = Unit

                        override fun getRateLimiter(): RateLimiter = rateLimiter

                        override fun isHealthy(): Boolean = true

                        override fun close() = Unit

                        override fun close(isRestarting: Boolean) = Unit
                    }
                },
            )
        }
        try {
            Sentry.captureEvent(
                SentryEvent().apply {
                    message = Message().apply { formatted = "private title" }
                    request = Request().apply { url = "https://private.example/token" }
                    setExtra("playback.video_id", "stable-id")
                    setExtra("private", "token")
                },
            )
            assertTrue(sent.await(5, TimeUnit.SECONDS), "Sentry transport did not receive an envelope")
            val event = assertNotNull(captured.get())
            assertEquals(desktopSentryRelease("test"), event.release)
            assertEquals("test", event.environment)
            assertNull(event.message)
            assertNull(event.request)
            assertEquals(mapOf("playback.video_id" to "stable-id"), event.extras)
        } finally {
            Sentry.close()
        }
    }

    @Test
    fun sanitizerRemovesRuntimeTextAndNetworkTargets() {
        val secret = "private-title-and-token"
        val frame = SentryStackFrame().apply { vars = mutableMapOf("secret" to secret) }
        val event =
            SentryEvent().apply {
                serverName = secret
                request = Request().apply { url = "https://private.example/$secret" }
                message = Message().apply { formatted = secret }
                throwable = IllegalStateException(secret)
                exceptions =
                    listOf(
                        SentryException().apply {
                            value = secret
                            stacktrace = SentryStackTrace(listOf(frame))
                        },
                    )
                threads =
                    listOf(
                        SentryThread().apply {
                            name = "ktor-client https://private.example/$secret"
                            stacktrace = SentryStackTrace(listOf(frame))
                        },
                    )
                breadcrumbs =
                    listOf(
                        Breadcrumb(secret).apply { category = "http" },
                        Breadcrumb(secret).apply {
                            category = "playback"
                            setData("playback.video_id", "stable-id")
                            setData("url", "https://private.example/$secret")
                        },
                    )
                setExtra("playback.video_id", "stable-id")
                setExtra("private", secret)
            }

        sanitizeSentryEvent(event)

        assertNull(event.serverName)
        assertNull(event.request)
        assertNull(event.message)
        assertNull(event.throwable)
        assertNull(
            event.exceptions
                .orEmpty()
                .single()
                .value,
        )
        assertNull(frame.vars)
        assertEquals(
            "network-worker",
            event.threads
                .orEmpty()
                .single()
                .name,
        )
        assertEquals(1, event.breadcrumbs.orEmpty().size)
        assertNull(
            event.breadcrumbs
                .orEmpty()
                .single()
                .message,
        )
        assertEquals(
            mapOf("playback.video_id" to "stable-id"),
            event.breadcrumbs
                .orEmpty()
                .single()
                .data,
        )
        assertEquals(mapOf("playback.video_id" to "stable-id"), event.extras)
    }
}

object DisabledTelemetryProbe {
    @JvmStatic
    fun run() {
        check(!SentryManager.isEnabled)
        SentryManager.shutdown()
        PlaybackErrorReporter.setActivePlayback(
            SongItem(id = "test", title = "test", thumbnail = null, artists = emptyList(), album = null),
            null,
        )
        PlaybackErrorReporter.clearActivePlayback()
        val context = PlaybackErrorContext(stage = "test")
        PlaybackErrorReporter.report(IllegalStateException("test"), context)
        PlaybackErrorReporter.report(PlaybackFailure(stage = "test", message = "test"), context)
    }
}
