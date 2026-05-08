/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.lyrics

import android.content.Context
import com.metrolist.shared.api.lyrics.LyricsPlusProvider
import com.metrolist.shared.state.GlobalYouTube

object LyricsPlusLyricsProvider : LyricsProvider {
    override val name = "LyricsPlus"
    private val provider = LyricsPlusProvider(GlobalYouTube.client)

    override fun isEnabled(context: Context): Boolean = true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> =
        runCatching {
            provider.getLyrics(title, artist, duration.toLong() * 1000, id) ?: throw Exception("Lyrics not found")
        }
}
