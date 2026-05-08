/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.lyrics

import android.content.Context
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.api.lyrics.LrcLibLyricsProvider as SharedLrcLibProvider

object LrcLibLyricsProvider : LyricsProvider {
    override val name = "LrcLib"
    private val provider = SharedLrcLibProvider(GlobalYouTube.client)

    override fun isEnabled(context: Context): Boolean = true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> =
        runCatching {
            provider.getLyrics(title, artist, duration.toLong() * 1000, album) ?: throw Exception("Lyrics not found")
        }
}
