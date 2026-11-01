package com.metrolist.desktop.state.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class ArtistSubscriptionState {
    var isSubscribed by mutableStateOf(false)
        private set
    var revision = 0L
        private set
    private var isUpdating = false

    fun applyBrowse(
        subscribed: Boolean,
        browseRevision: Long,
    ) {
        if (!isUpdating && browseRevision == revision) isSubscribed = subscribed
    }

    fun beginToggle(): Boolean? {
        if (isUpdating) return null
        isUpdating = true
        revision++
        isSubscribed = !isSubscribed
        return isSubscribed
    }

    fun finishToggle(
        requested: Boolean,
        succeeded: Boolean,
    ) {
        isSubscribed = if (succeeded) requested else !requested
        isUpdating = false
        // Also invalidate browse requests that started while the mutation was pending.
        revision++
    }
}
