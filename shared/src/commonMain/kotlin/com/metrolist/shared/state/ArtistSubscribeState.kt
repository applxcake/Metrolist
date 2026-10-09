package com.metrolist.shared.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

internal fun MusicDatabase.isArtistSubscribedFlow(artistId: String) = dao().artist(artistId).map { it?.artist?.bookmarkedAt != null }

/**
 * Returns whether the artist with [artistId] is currently subscribed in the local library.
 * Returns `false` when [artistId] is null.
 */
@Composable
fun rememberArtistSubscription(
    database: MusicDatabase,
    artistId: String?,
): Boolean {
    if (artistId == null) return false
    val subscribed by database.isArtistSubscribedFlow(artistId).collectAsState(initial = false)
    return subscribed
}

/**
 * Toggles the subscription state of an artist in the local library and mirrors it to the
 * YouTube subscription channel when subscribing.
 */
fun toggleArtistSubscription(
    scope: CoroutineScope,
    database: MusicDatabase,
    artistId: String,
    artistName: String,
) {
    scope.launch {
        val existing = database.dao().getArtistById(artistId)
        val nowSubscribed =
            withContext(Dispatchers.Default) {
                val entity =
                    existing ?: ArtistEntity(
                        id = artistId,
                        name = artistName,
                    )
                val shouldSubscribe = entity.bookmarkedAt == null
                database.dao().upsert(
                    entity.copy(
                        bookmarkedAt =
                            if (shouldSubscribe) {
                                Clock.System.now().toLocalDateTime(TimeZone.UTC)
                            } else {
                                null
                            },
                    ),
                )
                shouldSubscribe
            }
        if (nowSubscribed) {
            runCatching {
                GlobalYouTubeRepository.instance.subscribeChannel(artistId, true)
            }
        }
    }
}
