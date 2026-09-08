package com.metrolist.desktop.utils

import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryException
import io.sentry.protocol.SentryStackFrame
import io.sentry.protocol.SentryStackTrace
import io.sentry.protocol.SentryThread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SentryManagerTest {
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
