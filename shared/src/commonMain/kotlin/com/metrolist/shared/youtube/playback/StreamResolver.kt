package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.models.ContentHints

interface StreamResolver {
    suspend fun resolve(videoId: String, hints: ContentHints = ContentHints()): PlaybackResource
    suspend fun refresh(videoId: String, hints: ContentHints = ContentHints()): PlaybackResource
}
