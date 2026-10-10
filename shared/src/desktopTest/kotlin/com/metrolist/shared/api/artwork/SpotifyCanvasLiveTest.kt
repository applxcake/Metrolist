package com.metrolist.shared.api.artwork

import com.metrolist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import meow.nyx.spotlib.Har
import meow.nyx.spotlib.SpotifySession
import org.junit.Assume.assumeTrue
import java.io.File
import java.lang.Boolean.getBoolean
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SpotifyCanvasLiveTest {
    @Test
    fun publicCanvasResolvesWithoutASpotifyLogin() =
        runBlocking {
            assumeTrue(getBoolean("runLiveSpotifyTests"))
            createHttpClient().use { client ->
                val provider = DirectCanvasProvider(client, session = { "" }, saveSession = { error("Do not save an anonymous login") })
                val url = provider.getSpotifyCanvas("Woman", "Doja Cat", null, primaryArtist = "Doja Cat")
                assertNotNull(url)
                assertTrue(DirectCanvasProvider.trustedMedia(url, false))
            }
        }

    @Test
    fun reportedTracksResolveWithAnAuthenticatedSpotifySession() =
        runBlocking {
            assumeTrue(getBoolean("runLiveSpotifyTests"))
            val credentials = Har.credentials(File(requireNotNull(System.getenv("SPOTLIB_HAR"))))
            assertTrue(credentials.cookies.containsKey("sp_dc"))
            var session = Json.encodeToString(SpotifySession(cookies = credentials.cookies))
            HttpClient(CIO).use { client ->
                val provider = DirectCanvasProvider(client, session = { session }, saveSession = { session = it })
                for ((title, artist) in listOf("Preso" to "José José", "My Ordinary Life" to "The Living Tombstone")) {
                    val url = provider.getSpotifyCanvas(title, artist, null, primaryArtist = artist)
                    assertNotNull(url)
                    assertTrue(DirectCanvasProvider.trustedMedia(url, false))
                }
            }
        }
}
