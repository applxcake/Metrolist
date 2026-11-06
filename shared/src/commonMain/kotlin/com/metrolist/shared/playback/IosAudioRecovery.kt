package com.metrolist.shared.playback

import com.metrolist.shared.youtube.playback.PlaybackResource

internal data class IosAudioCaptureFailure(
    val resource: PlaybackResource,
    val startPlaying: Boolean,
    val cause: Throwable? = null,
) {
    val category: PlaybackFailureCategory
        get() =
            PlaybackFailureClassifier.fromThrowable(cause).let {
                if (it == PlaybackFailureCategory.UNKNOWN && resource.isSabr) PlaybackFailureCategory.SABR_PROTOCOL else it
            }
}

internal class IosAudioRecovery {
    private var videoId: String? = null
    private var aac = false
    private val sabrProfiles = mutableSetOf<String>()

    fun select(id: String) {
        if (videoId == id) return
        videoId = id
        aac = false
        sabrProfiles.clear()
    }

    fun forceAac(id: String): Boolean = videoId == id && aac

    fun excludedProfiles(id: String): Set<String> = if (videoId == id) sabrProfiles.toSet() else emptySet()

    fun retry(failure: IosAudioCaptureFailure): Boolean {
        if (videoId != failure.resource.videoId) return false
        return if (failure.resource.isSabr) {
            sabrProfiles.add(failure.resource.profileId)
        } else if (!aac) {
            aac = true
            true
        } else {
            false
        }
    }
}
