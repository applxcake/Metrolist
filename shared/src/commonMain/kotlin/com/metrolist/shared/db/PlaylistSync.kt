package com.metrolist.shared.db

import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

suspend fun MusicDatabase.preserveKnownPlaylistEditability(
    items: List<YTItem>,
    unresolvedPlaylistEditabilityIds: Set<String>,
): List<YTItem> {
    if (unresolvedPlaylistEditabilityIds.isEmpty()) return items
    val dao = dao()
    return items.map { item ->
        if (
            item is PlaylistItem &&
            item.id in unresolvedPlaylistEditabilityIds &&
            dao.findPlaylistEntity(item.id)?.isEditable == true
        ) {
            item.copy(isEditable = true)
        } else {
            item
        }
    }
}

suspend fun MusicDatabase.syncRemotePlaylists(remotePlaylists: Iterable<PlaylistItem>) {
    val dao = dao()
    val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
    remotePlaylists.forEach { item ->
        val existing = dao.findPlaylistEntity(item.id)
        dao.upsert(
            existing?.copy(
                name = item.title,
                browseId = item.id.removePrefix("VL"),
                thumbnailUrl = item.thumbnail ?: existing.thumbnailUrl,
                remoteSongCount = item.songCount?.substringBefore(' ')?.toIntOrNull() ?: existing.remoteSongCount,
                playEndpointParams = item.playEndpointParams ?: existing.playEndpointParams,
                radioEndpointParams = item.radioEndpointParams ?: existing.radioEndpointParams,
                isEditable = item.isEditable,
                description = item.description ?: existing.description,
                bookmarkedAt = existing.bookmarkedAt ?: now,
            ) ?: PlaylistEntity(
                name = item.title,
                browseId = item.id.removePrefix("VL"),
                thumbnailUrl = item.thumbnail,
                remoteSongCount = item.songCount?.substringBefore(' ')?.toIntOrNull(),
                playEndpointParams = item.playEndpointParams,
                radioEndpointParams = item.radioEndpointParams,
                isEditable = item.isEditable,
                description = item.description,
                bookmarkedAt = now,
            ),
        )
    }
}
