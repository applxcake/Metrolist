package com.metrolist.android.discord

import com.metrolist.shared.model.SongItem

object DiscordPresenceMapper {
    private const val APPLICATION_ID = "1329878446898364478"

    fun mapToActivity(
        song: SongItem,
        currentPositionMs: Long,
        durationMs: Long,
        paused: Boolean = false,
    ): GatewayActivity {
        val artistNames =
            song.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() }
                ?: "Unknown Artist"
        val albumName = song.album?.name

        val timestamps =
            if (durationMs > 0 && !paused) {
                val start = System.currentTimeMillis() - currentPositionMs
                GatewayActivityTimestamps(
                    start = start,
                    end = start + durationMs,
                )
            } else {
                null
            }

        val thumbnailUrl =
            song.thumbnail?.let { thumb ->
                if (thumb.startsWith("http")) thumb else null
            }

        val assets =
            GatewayActivityAssets(
                largeImage = thumbnailUrl,
                largeText = albumName,
            )

        return GatewayActivity(
            name = "Metrolist",
            type = 2,
            details = song.title,
            state = artistNames,
            timestamps = timestamps,
            assets = assets,
            applicationId = APPLICATION_ID,
        )
    }
}
