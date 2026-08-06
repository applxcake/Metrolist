package meow.nyx.spotlib

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifySessionTest {
    @Test
    fun `access token validity includes refresh skew`() {
        val now = System.currentTimeMillis()

        assertTrue(SpotifySession(accessToken = "token", accessTokenExpiresAtMs = now + 120_000).accessTokenValid)
        assertFalse(SpotifySession(accessToken = "token", accessTokenExpiresAtMs = now + 30_000).accessTokenValid)
        assertFalse(SpotifySession(accessTokenExpiresAtMs = now + 120_000).accessTokenValid)
    }

    @Test
    fun `client token expires after thirteen days`() {
        val now = System.currentTimeMillis()

        assertTrue(SpotifySession(clientToken = "token", clientTokenFetchedAtMs = now).clientTokenValid)
        assertFalse(
            SpotifySession(
                clientToken = "token",
                clientTokenFetchedAtMs = now - 14L * 24 * 60 * 60 * 1_000,
            ).clientTokenValid,
        )
    }
}
