package meow.nyx.spotlib

import kotlinx.serialization.Serializable

/** Origin of a playlist entry in the library. */
@Serializable
enum class PlaylistSource { PLAYLIST, LIKED_SONGS }

/** Metadata for a playlist discovered while walking the library. */
@Serializable
data class PlaylistMeta(
    val uri: String,
    val name: String,
    val owner: String? = null,
    val description: String = "",
    val image: String? = null,
    val folderPath: List<String> = emptyList(),
    val source: PlaylistSource = PlaylistSource.PLAYLIST,
    val trackCount: Int = 0,
)

/** A single track (or episode) inside a playlist. */
@Serializable
data class TrackItem(
    val uri: String,
    val name: String,
    val type: String = "Track",
    val artists: List<String> = emptyList(),
    val album: String? = null,
    val albumUri: String? = null,
    val albumArtists: List<String> = emptyList(),
    val releaseDate: String? = null,
    val durationMs: Long? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val explicit: Boolean? = null,
    val isLocal: Boolean = false,
    val isPlayable: Boolean? = null,
    val addedAt: String? = null,
    val addedBy: String? = null,
    val position: Int = 0,
)

/** The logged-in account's public profile. */
@Serializable
data class AccountProfile(
    val name: String? = null,
    val username: String? = null,
    val uri: String? = null,
    val avatar: String? = null,
)

/** A playlist with all of its tracks fully expanded. */
@Serializable
data class ExportedPlaylist(
    val uri: String,
    val name: String,
    val owner: String? = null,
    val description: String = "",
    val image: String? = null,
    val folderPath: List<String> = emptyList(),
    val source: PlaylistSource = PlaylistSource.PLAYLIST,
    val tracks: List<TrackItem> = emptyList(),
)

/** Complete export of the logged-in user's library. */
@Serializable
data class LibraryExport(
    val generatedAt: String,
    val account: AccountProfile = AccountProfile(),
    val totalPlaylists: Int = 0,
    val totalTracks: Int = 0,
    val playlists: List<ExportedPlaylist> = emptyList(),
)

/** Spotify cookies and their derived access/client tokens. */
@Serializable
data class SpotifySession(
    val cookies: Map<String, String> = emptyMap(),
    val accessToken: String? = null,
    val accessTokenExpiresAtMs: Long? = null,
    val clientToken: String? = null,
    val clientTokenFetchedAtMs: Long? = null,
) {
    val hasLoginCookie: Boolean get() = cookies.containsKey("sp_dc")
    val accessTokenValid: Boolean
        get() =
            accessToken != null &&
                (accessTokenExpiresAtMs == null || System.currentTimeMillis() < accessTokenExpiresAtMs - 60_000)
    val clientTokenValid: Boolean
        get() =
            clientToken != null &&
                (clientTokenFetchedAtMs == null || System.currentTimeMillis() - clientTokenFetchedAtMs < 13L * 24 * 3600_000)
}

open class SpotifyException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

open class SpotifyAuthException(
    message: String,
    cause: Throwable? = null,
) : SpotifyException(message, cause)

class SpotifySessionExpiredException(
    message: String,
    cause: Throwable? = null,
) : SpotifyAuthException(message, cause)

data class CodeRequested(
    val requestContext: String,
    val obfuscatedEmail: String,
    val codeLength: Int,
)

interface PasswordlessLoginFlow {
    suspend fun sendCode(recaptchaToken: String): CodeRequested

    suspend fun resendCode()

    suspend fun verifyPin(pin: String): SpotifySession
}

fun interface RecaptchaTokenProvider {
    suspend fun getToken(action: String): String
}
