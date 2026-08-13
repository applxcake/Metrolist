package com.metrolist.android.playback

import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import com.metrolist.shared.youtube.playback.PlaybackResource

/**
 * Merges the video stream into progressive audio items whose [PlaybackResource] carries a
 * video URL. Audio-only resources and placeholder items pass through untouched.
 */
internal class VideoAwareMediaSourceFactory(
    private val baseFactory: MediaSource.Factory,
    private val findResource: (resourceKey: String) -> PlaybackResource?,
) : MediaSource.Factory by baseFactory {

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val baseSource = baseFactory.createMediaSource(mediaItem)
        val resourceKey = playbackResourceKey(mediaItem.localConfiguration?.uri?.toString()) ?: return baseSource
        val resource = findResource(resourceKey)
        if (resource == null || !shouldMergeSeparateVideoStream(resource)) return baseSource
        val videoMediaItem =
            MediaItem
                .Builder()
                .setMediaId(mediaItem.mediaId)
                .setUri("metrolistvideo://resource/$resourceKey")
                .setMimeType(resource.videoMimeType)
                .build()
        return MergingMediaSource(baseSource, baseFactory.createMediaSource(videoMediaItem))
    }
}

internal fun shouldMergeSeparateVideoStream(resource: PlaybackResource): Boolean =
    resource.hasVideo && resource.videoUrl != resource.url
