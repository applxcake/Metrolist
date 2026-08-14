package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.BaseMediaSource
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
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
        val uri = mediaItem.localConfiguration?.uri
        if (isUnresolvedPlaybackUri(uri?.toString())) {
            return UnresolvedQueueMediaSource(mediaItem)
        }

        val baseSource = baseFactory.createMediaSource(mediaItem)
        val resourceKey = playbackResourceKey(uri?.toString()) ?: return baseSource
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

private class UnresolvedQueueMediaSource(
    private var mediaItem: MediaItem,
) : BaseMediaSource() {
    override fun getMediaItem(): MediaItem = mediaItem

    override fun canUpdateMediaItem(mediaItem: MediaItem): Boolean = isUnresolvedPlaybackUri(mediaItem.localConfiguration?.uri?.toString())

    override fun updateMediaItem(mediaItem: MediaItem) {
        check(canUpdateMediaItem(mediaItem)) { "Cannot update a queue placeholder with resolved media" }
        this.mediaItem = mediaItem
        if (prepareSourceCalled()) publishTimeline()
    }

    override fun prepareSourceInternal(mediaTransferListener: androidx.media3.datasource.TransferListener?) = publishTimeline()

    override fun maybeThrowSourceInfoRefreshError() = Unit

    override fun createPeriod(
        id: MediaSource.MediaPeriodId,
        allocator: Allocator,
        startPositionUs: Long,
    ): MediaPeriod = UnresolvedQueueMediaPeriod()

    override fun releasePeriod(mediaPeriod: MediaPeriod) = Unit

    override fun releaseSourceInternal() = Unit

    private fun publishTimeline() {
        refreshSourceInfo(
            SinglePeriodTimeline(
                C.TIME_UNSET,
                false,
                false,
                false,
                null,
                mediaItem,
            ),
        )
    }
}

private class UnresolvedQueueMediaPeriod : MediaPeriod {
    override fun prepare(
        callback: MediaPeriod.Callback,
        positionUs: Long,
    ) {
        // Stay unprepared until the service replaces this placeholder with the resolved source.
    }

    override fun maybeThrowPrepareError() = Unit

    override fun getTrackGroups(): TrackGroupArray = TrackGroupArray.EMPTY

    override fun selectTracks(
        selections: Array<out ExoTrackSelection?>,
        mayRetainStreamFlags: BooleanArray,
        streams: Array<out SampleStream?>,
        streamResetFlags: BooleanArray,
        positionUs: Long,
    ): Long = positionUs

    override fun discardBuffer(
        positionUs: Long,
        toKeyframe: Boolean,
    ) = Unit

    override fun readDiscontinuity(): Long = C.TIME_UNSET

    override fun seekToUs(positionUs: Long): Long = positionUs

    override fun getAdjustedSeekPositionUs(
        positionUs: Long,
        seekParameters: SeekParameters,
    ): Long = positionUs

    override fun getBufferedPositionUs(): Long = C.TIME_UNSET

    override fun getNextLoadPositionUs(): Long = C.TIME_UNSET

    override fun continueLoading(loadingInfo: LoadingInfo): Boolean = false

    override fun isLoading(): Boolean = false

    override fun reevaluateBuffer(positionUs: Long) = Unit
}

internal fun shouldMergeSeparateVideoStream(resource: PlaybackResource): Boolean = resource.hasVideo && resource.videoUrl != resource.url
