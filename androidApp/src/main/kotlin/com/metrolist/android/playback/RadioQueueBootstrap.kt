package com.metrolist.android.playback

import com.metrolist.shared.model.RadioQueuePage

internal suspend fun bootstrapRadioQueue(
    loadPage: suspend (String?) -> RadioQueuePage,
    isCurrent: () -> Boolean,
    applyPage: (RadioQueuePage, initial: Boolean) -> Boolean,
) {
    var continuation: String? = null
    val seenContinuations = mutableSetOf<String>()
    var initial = true
    repeat(10) {
        if (!isCurrent()) return
        val page = loadPage(continuation)
        if (!isCurrent()) return
        val appended = applyPage(page, initial)
        if (appended) {
            if (!initial) return
            initial = false
        }
        // Seed-only and filtered pages can still lead to playable recommendations.
        continuation = page.continuation?.takeIf(seenContinuations::add) ?: return
    }
}
