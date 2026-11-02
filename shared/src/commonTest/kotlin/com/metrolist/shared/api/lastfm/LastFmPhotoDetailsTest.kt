package com.metrolist.shared.api.lastfm

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class LastFmPhotoDetailsTest {
    private val pageUrl = "https://www.last.fm/music/Sydney+Rose/+images/f1c2577f5d06374747908506356ddd32"
    private val photoHtml =
        """
        <div data-image-url="/music/Sydney+Rose/+images/f1c2577f5d06374747908506356ddd32">
            <h3 class="gallery-image-title">Sydney &amp; Rose &#x1F339;</h3>
            <p class="gallery-image-description">A &quot;portrait&quot;.<br>Photo by <a href="https://example.com">Caity</a>.</p>
            <p class="gallery-image-uploaded-by">
                Uploaded by <a href="/user/emilychau">emilychau</a> on 28 Feb 2025
            </p>
        </div>
        """.trimIndent()

    @BeforeTest
    fun configureApi() {
        LastFM.initialize("api-key", "secret")
    }

    @Test
    fun parsesImageMetadataRatherThanArtistOrSidebarDetails() {
        val html = """<a href="/user/unrelated">Unrelated user</a>""" + photoHtml + photoHtml
        assertEquals(
            LastFmPhotoDetails(
                title = "Sydney & Rose 🌹",
                description = "A \"portrait\". Photo by Caity.",
                authorName = "emilychau",
                authorProfileUrl = "https://www.last.fm/user/emilychau",
                uploadDate = "28 Feb 2025",
            ),
            parsePhotoDetails(html),
        )
    }

    @Test
    fun absentFieldsStayAbsentAndDeletedUsersAreNotAttributedToTheArtist() {
        assertEquals(
            LastFmPhotoDetails(title = "Photo"),
            parsePhotoDetails("""<h3 class='gallery-image-title'>Photo</h3><p class='gallery-image-uploaded-by'>Deleted user</p>"""),
        )
        assertNull(parsePhotoDetails("<title>Last.fm - Temporarily Unavailable</title>"))
    }

    @Test
    fun decodesEntitiesWithoutTurningEncodedMarkupIntoHtml() {
        assertEquals(
            "<portrait> & &#invalid;",
            parsePhotoDetails("""<h3 class="gallery-image-title">&lt;portrait&gt; &amp; &#invalid;</h3>""")?.title,
        )
    }

    @Test
    fun decodesCommonNamedAndUppercaseHexEntities() {
        assertEquals(
            "© Jane — portrait \uD83C\uDF39 &unknown;",
            parsePhotoDetails("""<h3 class="gallery-image-title">&copy; Jane &mdash; portrait &#X1F339; &unknown;</h3>""")?.title,
        )
    }

    @Test
    fun fetchesUploaderAvatarWithoutLogin() =
        runTest {
            val client =
                HttpClient(
                    MockEngine { request ->
                        when (request.url.host) {
                            "www.last.fm" -> {
                                respond(photoHtml)
                            }

                            else -> {
                                assertEquals("user.getinfo", request.url.parameters["method"])
                                assertEquals("emilychau", request.url.parameters["user"])
                                respond(
                                    """{"user":{"name":"emilychau","image":[{"#text":"https://lastfm-img.freetls.fastly.net/i/u/64s/avatar.jpg"}]}}""",
                                )
                            }
                        }
                    },
                )
            try {
                assertEquals(
                    "https://lastfm-img.freetls.fastly.net/i/u/64s/avatar.jpg",
                    LastFM.getPhotoDetails(client, pageUrl)?.authorAvatarUrl,
                )
            } finally {
                client.close()
            }
        }

    @Test
    fun failedAvatarLookupPreservesTheOtherFields() =
        runTest {
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.host ==
                            "www.last.fm"
                        ) {
                            respond(photoHtml)
                        } else {
                            respond("Unavailable", HttpStatusCode.InternalServerError)
                        }
                    },
                )
            try {
                val details = LastFM.getPhotoDetails(client, pageUrl)
                assertEquals("emilychau", details?.authorName)
                assertEquals("Sydney & Rose 🌹", details?.title)
                assertNull(details?.authorAvatarUrl)
            } finally {
                client.close()
            }
        }

    @Test
    fun challengedPageUsesTheExistingRendererAndPropagatesCancellation() =
        runTest {
            val client = HttpClient(MockEngine { respond("<title>Client Challenge</title>", HttpStatusCode.Forbidden) })
            try {
                assertEquals(
                    "Photo",
                    LastFM
                        .getPhotoDetails(client, pageUrl) { url ->
                            assertEquals(pageUrl, url)
                            """<h3 class="gallery-image-title">Photo</h3>"""
                        }?.title,
                )
                assertNull(LastFM.getPhotoDetails(client, pageUrl) { null })
                assertFailsWith<CancellationException> {
                    LastFM.getPhotoDetails(client, pageUrl) { throw CancellationException("Viewer closed") }
                }
            } finally {
                client.close()
            }
        }

    @Test
    fun imagePageRateLimitPreservesRetryAfterWithoutRendering() =
        runTest {
            val client =
                HttpClient(
                    MockEngine {
                        respond("Rate limited", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "300"))
                    },
                )
            try {
                val error =
                    assertFailsWith<LastFmPhotoBackoff> {
                        LastFM.getPhotoDetails(client, pageUrl) { error("Must not render a rate limit") }
                    }
                assertEquals(300_000L, error.retryAfterMs)
            } finally {
                client.close()
            }
        }

    @Test
    fun avatarRateLimitPreservesRetryAfterAndPhotoDetails() =
        runTest {
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.host == "www.last.fm") {
                            respond(photoHtml)
                        } else {
                            respond("Rate limited", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "300"))
                        }
                    },
                )
            try {
                val error = assertFailsWith<LastFmPhotoBackoff> { LastFM.getPhotoDetails(client, pageUrl) }
                assertEquals(300_000L, error.retryAfterMs)
                assertEquals("emilychau", error.details?.authorName)
            } finally {
                client.close()
            }
        }

    @Test
    fun rejectsNonLastFmImagePagesBeforeFetchingOrRendering() =
        runTest {
            val client = HttpClient(MockEngine { error("Untrusted URLs must not be fetched") })
            try {
                listOf(
                    "https://www.last.fm.evil.test/music/Artist/+images/f1c2577f5d06374747908506356ddd32",
                    "https://www.last.fm@evil.test/music/Artist/+images/f1c2577f5d06374747908506356ddd32",
                    "http://www.last.fm/music/Artist/+images/f1c2577f5d06374747908506356ddd32",
                    "https://www.last.fm/user/emilychau",
                ).forEach { url ->
                    assertNull(LastFM.getPhotoDetails(client, url) { error("Untrusted URLs must not be rendered") })
                }
            } finally {
                client.close()
            }
        }

    @Test
    fun uploadDateParsesLastFmsFormat() {
        assertEquals(LocalDate(2025, 2, 28), parsePhotoUploadDate("28 Feb 2025"))
        assertEquals(LocalDate(2019, 3, 1), parsePhotoUploadDate(" 1 Mar 2019 "))
    }

    @Test
    fun uploadDateInAnotherFormatIsUnknown() {
        assertNull(parsePhotoUploadDate("3 hours ago"))
        assertNull(parsePhotoUploadDate("28. Februar 2025"))
    }
}
