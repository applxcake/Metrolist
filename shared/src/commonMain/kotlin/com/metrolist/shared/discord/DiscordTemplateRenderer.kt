package com.metrolist.shared.discord

object DiscordTemplateRenderer {
    fun render(
        template: String,
        title: String,
        artist: String,
        album: String?,
        songId: String = "",
        artistId: String = "",
        albumId: String = "",
        unknownAlbum: String = "",
    ): String {
        val artistUrl = if (artistId.isNotEmpty()) "https://music.youtube.com/channel/$artistId" else ""
        val songUrl = if (songId.isNotEmpty()) "${DiscordDefaults.YOUTUBE_WATCH_URL}$songId" else ""
        val albumUrl = if (albumId.isNotEmpty()) "https://music.youtube.com/playlist?list=$albumId" else songUrl
        return template
            .replace("{song.name}", title)
            .replace("{song_name}", title)
            .replace("{song.url}", songUrl)
            .replace("{artist.name}", artist)
            .replace("{artist_name}", artist)
            .replace("{artist.url}", artistUrl)
            .replace("{album.name}", album ?: unknownAlbum)
            .replace("{album_name}", album ?: unknownAlbum)
            .replace("{album.url}", albumUrl)
            .replace("{video_id}", songId)
    }

    val PLACEHOLDERS =
        listOf(
            "{song.name}",
            "{song_name}",
            "{artist.name}",
            "{artist_name}",
            "{album.name}",
            "{album_name}",
            "{video_id}",
            "{song.url}",
            "{artist.url}",
            "{album.url}",
        )
}
