package com.metrolist.shared.youtube.innertube

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class LiveHttpArchiveTest {
    @Test
    fun sanitizerRemovesSignedUrlsSessionDataAndTitles() {
        withArchive { archive, _ ->
            val sanitizedUrl =
                archive.sanitizedUrlForTest(
                    "https://rr1.googlevideo.com/videoplayback?id=media-id&sig=signed-secret&pot=token-secret",
                )
            assertContains(sanitizedUrl, "https://rr1.googlevideo.com/videoplayback")
            assertFalse("signed-secret" in sanitizedUrl)
            assertFalse("token-secret" in sanitizedUrl)

            val sanitizedJson =
                archive.sanitizedJsonForTest(
                    """
                    {
                        "videoId":"stable-id",
                        "url":"https://rr1.googlevideo.com/videoplayback?sig=signed-secret",
                        "title":"private-title",
                        "visitorData":"visitor-secret",
                        "poToken":"token-secret",
                        "userId":123456789,
                        "accountId":987654321,
                        "runs":[
                            {"text":"nested-song-title"},
                            {"text":"nested-artist-name"}
                        ]
                    }
                    """.trimIndent(),
                )
            assertContains(sanitizedJson, "stable-id")
            assertContains(sanitizedJson, "<redacted>")
            assertFalse("signed-secret" in sanitizedJson)
            assertFalse("private-title" in sanitizedJson)
            assertFalse("visitor-secret" in sanitizedJson)
            assertFalse("token-secret" in sanitizedJson)
            assertFalse("123456789" in sanitizedJson)
            assertFalse("987654321" in sanitizedJson)
            assertFalse("nested-song-title" in sanitizedJson)
            assertFalse("nested-artist-name" in sanitizedJson)
        }
    }

    @Test
    fun archiveUsesHarShapeAndDocumentsSanitization() {
        withArchive { _, file ->
            val content = file.readText()
            assertContains(content, "\"version\": \"1.2\"")
            assertContains(content, "\"entries\": []")
            assertContains(content, "\"sanitized\": true")
        }
    }

    private fun withArchive(block: (LiveHttpArchive, java.io.File) -> Unit) {
        val directory = Files.createTempDirectory("metrolist-live-har-test")
        val file = directory.resolve("capture.har.json").toFile()
        try {
            LiveHttpArchive(file).use { archive -> block(archive, file) }
        } finally {
            Files.deleteIfExists(file.toPath())
            Files.deleteIfExists(directory)
        }
    }
}
