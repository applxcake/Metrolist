package com.metrolist.android.discord

import timber.log.Timber

object DiscordTemplateRenderer {
    private const val TAG = "DiscordSvc"

    fun render(
        template: String,
        title: String,
        artist: String,
        album: String?,
        songId: String = "",
        artistId: String = "",
        albumId: String = "",
    ): String {
        val artistUrl = if (artistId.isNotEmpty()) "https://music.youtube.com/channel/$artistId" else ""
        val songUrl = if (songId.isNotEmpty()) "${DiscordDefaults.YOUTUBE_WATCH_URL}$songId" else ""
        val albumUrl = if (albumId.isNotEmpty()) "https://music.youtube.com/playlist?list=$albumId" else songUrl
        val result =
            template
                .replace("{song.name}", title)
                .replace("{song.url}", songUrl)
                .replace("{artist.name}", artist)
                .replace("{artist.url}", artistUrl)
                .replace("{album.name}", album ?: DiscordDefaults.UNKNOWN_ALBUM)
                .replace("{album.url}", albumUrl)
        Timber.tag(TAG).v("render: template=%s -> result=%s", template, result)
        return result
    }

    val PLACEHOLDERS =
        listOf(
            "{song.name}",
            "{artist.name}",
            "{album.name}",
            "{song.url}",
            "{artist.url}",
            "{album.url}",
        )
}
