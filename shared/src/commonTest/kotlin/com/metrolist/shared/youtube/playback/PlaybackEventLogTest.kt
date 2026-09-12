package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.StreamAttemptDiagnostic
import com.metrolist.innertubex.extraction.StreamDiagnostics
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.SabrProtocolException
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackEventLogTest {
    @AfterTest
    fun tearDown() {
        PlaybackEventLog.clear()
    }

    @Test
    fun ringBufferDropsOldestEvents() {
        PlaybackEventLog.clear()
        repeat(PlaybackEventLog.MAX_EVENTS + 5) { index ->
            PlaybackEventLog.info(PlaybackEventKind.PLAYER, "event $index")
        }
        val events = PlaybackEventLog.events.value
        assertEquals(PlaybackEventLog.MAX_EVENTS, events.size)
        assertEquals("event 5", events.first().message)
        assertEquals("event ${PlaybackEventLog.MAX_EVENTS + 4}", events.last().message)
    }

    @Test
    fun boundedExportKeepsNewestEventsWithinClipboardLimit() {
        repeat(20) { index ->
            PlaybackEventLog.info(PlaybackEventKind.PLAYER, "event-$index ${"x".repeat(100)}")
        }

        val exported = PlaybackEventLog.exportText(maxEvents = 20, maxChars = 3_000)

        assertTrue(exported.length <= 3_000)
        assertContains(exported, "older events omitted")
        assertContains(exported, "event-19")
        assertFalse(exported.contains("event-0 "))
    }

    @Test
    fun assignsUniqueIdsToIdenticalEvents() {
        PlaybackEventLog.clear()

        repeat(2) {
            PlaybackEventLog.info(
                kind = PlaybackEventKind.TRACE,
                message = "duplicate",
            )
        }

        assertEquals(listOf(1L, 2L), PlaybackEventLog.events.value.map(PlaybackEvent::id))
    }

    @Test
    fun exportIncludesClearHttpAndSabrErrors() {
        PlaybackEventLog.clear()
        PlaybackEventLog.error(
            PlaybackEventKind.STREAM,
            PlaybackErrorMessages.httpStatus(403),
            videoId = "abc123",
            clientName = "ANDROID_MUSIC",
            profileId = "android_music",
        )
        PlaybackEventLog.error(
            PlaybackEventKind.SABR,
            "SABR stream failed",
            videoId = "abc123",
            error =
                SabrProtocolException(
                    "SABR stream protection requires attestation (status 3, retry=4/3)",
                    SabrFailureKind.ATTESTATION_REQUIRED,
                ),
        )
        val exported = PlaybackEventLog.exportText()
        assertContains(exported, "HTTP 403 Forbidden")
        assertContains(exported, "poToken is missing/invalid")
        assertContains(exported, "SABR attestation required")
        assertFalse(exported.contains("abc123"))
        assertContains(exported, "client=ANDROID_MUSIC")
    }

    @Test
    fun redactsSensitiveUrlQueryValues() {
        val redacted =
            PlaybackUrlRedaction.redact(
                "https://rr1---sn-abc.googlevideo.com/videoplayback" +
                    "?id=video&itag=251&pot=SECRETTOKEN&n=sigvalue&ns=namespace&spc=playbackcontext" +
                    "&ip=192.0.2.1&bui=visitorbinding&futureCredential=secret",
            )
        assertContains(redacted, "itag=251")
        assertContains(redacted, "id=<redacted:5chars>")
        assertContains(redacted, "pot=<redacted:11chars>")
        assertContains(redacted, "n=<redacted:8chars>")
        assertContains(redacted, "ns=<redacted:9chars>")
        assertContains(redacted, "spc=<redacted:15chars>")
        assertContains(redacted, "ip=<redacted:9chars>")
        assertContains(redacted, "bui=<redacted:14chars>")
        assertContains(redacted, "futureCredential=<redacted:6chars>")
        assertFalse(redacted.contains("SECRETTOKEN"))
        assertFalse(redacted.contains("sigvalue"))
        assertFalse(redacted.contains("namespace"))
        assertFalse(redacted.contains("playbackcontext"))
        assertFalse(redacted.contains("192.0.2.1"))
        assertFalse(redacted.contains("visitorbinding"))
    }

    @Test
    fun exportIncludesEnvironmentAndPerLineDetails() {
        PlaybackEventLog.clear()
        PlaybackEventLog.error(
            PlaybackEventKind.STREAM,
            PlaybackErrorMessages.httpStatus(403),
            videoId = "abc123",
            clientName = "ANDROID_MUSIC",
            profileId = "android_music",
            details =
                mapOf(
                    "transport" to "SABR",
                    "sampleRate" to "48000",
                ),
            error = IllegalStateException("cdn refused"),
        )
        val exported = PlaybackEventLog.exportText()
        assertContains(exported, "Environment:")
        assertContains(exported, "appVersion=")
        assertContains(exported, "platform=")
        assertContains(exported, "signedIn=")
        assertContains(exported, "  transport=SABR")
        assertContains(exported, "  sampleRate=48000")
        assertContains(exported, "exceptionChain=")
        assertContains(exported, "exceptionTypes=")
        assertFalse(exported.contains("  transport=SABR sampleRate=48000"))
        assertFalse(exported.contains("cdn refused"))
    }

    @Test
    fun exportExcludesRawThrowableMessagesAndSuppressedMessages() {
        val secret = "private-title-and-token"
        val error =
            IllegalStateException(
                "https://example.test/media?pot=$secret\n    at $secret",
                UnsupportedOperationException(secret),
            )
        error.addSuppressed(IllegalArgumentException(secret))

        PlaybackEventLog.error(PlaybackEventKind.PLAYER, "Playback failed.", error = error)

        val exported = PlaybackEventLog.exportText()
        assertContains(exported, "IllegalStateException")
        assertContains(exported, "IllegalArgumentException")
        assertContains(exported, "UnsupportedOperationException")
        assertFalse(exported.contains("exceptionStack="))
        assertFalse(exported.contains(secret))
        assertFalse(exported.contains("https://example.test"))
    }

    @Test
    fun resourceDetailsIncludeStreamAttemptsAndRedactedUrl() {
        val details =
            PlaybackResource(
                videoId = "abc123",
                url = "https://rr1---sn-abc.googlevideo.com/videoplayback?id=video&itag=251&pot=SECRETTOKEN&n=sigvalue",
                headers = mapOf("User-Agent" to "Metrolist/test", "Cookie" to "SAPISID=secret"),
                loudnessDb = -7.5,
                expiresAt = null,
                contentLengthBytes = 1234,
                itag = 251,
                mimeType = "audio/webm",
                codecs = "opus",
                bitrate = 160000,
                sampleRate = 48000,
                clientName = "ANDROID_MUSIC",
                profileId = "android_music",
                requireBoundedRange = true,
                useRangeChunks = false,
                streamDiagnostics =
                    StreamDiagnostics(
                        attempts =
                            listOf(
                                StreamAttemptDiagnostic(
                                    clientName = "ANDROID_MUSIC",
                                    profileId = "android_music",
                                    userAgent = "agent-a",
                                    outcome = "playability:UNPLAYABLE",
                                ),
                                StreamAttemptDiagnostic(
                                    clientName = "WEB",
                                    profileId = "web",
                                    userAgent = "agent-b",
                                    outcome = "playable_response",
                                ),
                            ),
                        usedAuthenticatedWatchPage = true,
                    ),
            ).toPlaybackLogDetails()
        assertEquals("Direct", details["transport"])
        assertEquals("48000", details["sampleRate"])
        assertEquals("-7.5", details["loudnessDb"])
        assertEquals("Metrolist/test", details["userAgent"])
        assertEquals("Cookie,User-Agent", details["headerKeys"])
        assertContains(details.getValue("url"), "pot=<redacted:11chars>")
        assertFalse(details.getValue("url").contains("SECRETTOKEN"))
        assertFalse(details.values.any { it.contains("SAPISID=secret") })
        assertContains(details.getValue("streamAttempts"), "ANDROID_MUSIC")
        assertContains(details.getValue("streamAttempts"), "WEB")
        assertEquals("true", details["authenticatedWatchPage"])
        assertEquals("rr1---sn-abc.googlevideo.com", details["urlHost"])
    }

    @Test
    fun resourceDetailsExcludeOriginAndRefererTargets() {
        val secret = "private-account-path"
        val details =
            PlaybackResource(
                videoId = "abc123",
                url = "https://media.example.test/videoplayback?itag=251",
                headers =
                    mapOf(
                        "Origin" to "https://music.example.test/$secret?token=value",
                        "Referer" to "https://music.example.test/$secret",
                    ),
                loudnessDb = null,
                expiresAt = null,
            ).toPlaybackLogDetails()

        assertEquals("true", details["originPresent"])
        assertEquals("music.example.test", details["originHost"])
        assertEquals("true", details["refererPresent"])
        assertEquals("music.example.test", details["refererHost"])
        assertFalse(details.values.any { it.contains(secret) })
    }

    @Test
    fun songDetailsExcludeDisplayMetadata() {
        val details =
            SongItem(
                id = "abc123",
                title = "Private title",
                thumbnail = "https://example.test/private-artwork",
                artists = listOf(ArtistTiny(id = "artist", name = "Private artist")),
                album = AlbumTiny(id = "album", name = "Private album"),
                duration = 123,
                isExplicit = true,
                musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
            ).toPlaybackLogDetails()

        assertEquals("123", details["songDurationSeconds"])
        assertEquals("true", details["songExplicit"])
        assertEquals("youtube", details["songSource"])
        assertEquals("MUSIC_VIDEO_TYPE_OMV", details["musicVideoType"])
        assertFalse(details.containsKey("songTitle"))
        assertFalse(details.containsKey("artists"))
        assertFalse(details.containsKey("album"))
        assertFalse(details.values.any { it.contains("Private") })
    }

    @Test
    fun describeStreamResolveIncludesAttemptChain() {
        val error =
            StreamResolveException(
                reason = StreamResolveException.Reason.NO_PLAYABLE_STREAM,
                message = "No playable stream found for this track.",
                diagnostics =
                    StreamDiagnostics(
                        attempts =
                            listOf(
                                StreamAttemptDiagnostic(
                                    clientName = "ANDROID_MUSIC",
                                    profileId = "android_music",
                                    userAgent = "agent",
                                    outcome = "playability:UNPLAYABLE",
                                ),
                                StreamAttemptDiagnostic(
                                    clientName = "WEB",
                                    profileId = "web",
                                    userAgent = "agent",
                                    outcome = "playable_response",
                                ),
                            ),
                        usedAuthenticatedWatchPage = false,
                    ),
            )
        val described = PlaybackErrorMessages.describe(error)
        assertTrue(described.contains("No playable audio stream"))
        assertTrue(described.contains("unplayable"))
        assertTrue(described.contains("ANDROID_MUSIC"))
        assertTrue(described.contains("WEB"))
    }
}
