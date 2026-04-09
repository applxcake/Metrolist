package com.metrolist.shared.youtube.playback

interface TokenProvider {
    suspend fun getPoToken(videoId: String): String?
}
