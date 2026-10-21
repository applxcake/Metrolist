package com.metrolist.android.viewmodels

import com.metrolist.shared.model.PodcastPage
import kotlinx.coroutines.flow.Flow

internal suspend fun collectPodcastPages(
    pages: Flow<PodcastPage>,
    awaitNextPage: suspend () -> Unit,
    publish: (PodcastPage) -> Unit,
) {
    pages.collect { page ->
        publish(page)
        if (page.continuation != null) awaitNextPage()
    }
}
