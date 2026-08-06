package meow.nyx.spotlib

import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class SpotifyIntegrationTest {
    @Test
    fun `current web session exports the complete library`() =
        runBlocking {
            assumeTrue("Set -DrunLiveSpotifyTests=true to run Spotify live tests", java.lang.Boolean.getBoolean("runLiveSpotifyTests"))
            val harPath = requireNotNull(System.getenv("SPOTLIB_HAR"))
            val credentials = Har.credentials(File(harPath))
            assertNotNull(credentials.cookies["sp_dc"])

            val client = SpotifyClient.create(SpotifyConfig(engine = CIO.create(), logLevel = LogLevel.NONE))
            try {
                client.loginWithSession(credentials.cookies)
                val export = client.export()

                assertFalse(export.account.name.isNullOrBlank())
                assertTrue(export.playlists.isNotEmpty())
                assertEquals(export.playlists.size, export.totalPlaylists)
                assertEquals(export.playlists.sumOf { it.tracks.size }, export.totalTracks)
                assertTrue(export.playlists.any { it.source == PlaylistSource.LIKED_SONGS })
            } finally {
                client.close()
            }
        }
}
