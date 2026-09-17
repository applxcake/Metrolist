package com.metrolist.android.playback

import android.content.Context
import com.metrolist.android.R
import com.metrolist.shared.model.SongItem

internal const val QUEUE_SOURCE_ADDED_MANUALLY = "metrolist:queue-source:added-manually"
internal const val QUEUE_SOURCE_AUTO_MIX = "metrolist:queue-source:auto-mix"
internal const val QUEUE_SOURCE_RECOMMENDED = "metrolist:queue-source:recommended"
private const val QUEUE_SOURCE_STARTED_FROM_PREFIX = "metrolist:queue-source:started-from:"

internal fun String?.isRecommendedQueueSource(): Boolean = this == QUEUE_SOURCE_RECOMMENDED || this == "Recommended"

internal fun String?.isAutoMixQueueSource(): Boolean = this == QUEUE_SOURCE_AUTO_MIX

internal fun String?.isRecommendationGeneratedQueueSource(): Boolean = isRecommendedQueueSource() || isAutoMixQueueSource()

internal fun SongItem.asManuallyAddedQueueItem(): SongItem =
    copy(
        queueSourceTitle =
            queueSourceTitle
                ?.takeUnless(String::isRecommendationGeneratedQueueSource)
                ?: QUEUE_SOURCE_ADDED_MANUALLY,
    )

internal fun String.localizedQueueSourceTitle(context: Context): String =
    when {
        this == QUEUE_SOURCE_ADDED_MANUALLY || this == "Added manually" -> {
            context.getString(R.string.queue_source_added_manually)
        }

        this == QUEUE_SOURCE_RECOMMENDED || this == "Recommended" -> {
            context.getString(R.string.recommended)
        }

        this == QUEUE_SOURCE_AUTO_MIX -> {
            context.getString(R.string.queue_source_added_to_mix)
        }

        startsWith(QUEUE_SOURCE_STARTED_FROM_PREFIX) -> {
            context.getString(R.string.queue_source_started_from, removePrefix(QUEUE_SOURCE_STARTED_FROM_PREFIX))
        }

        startsWith("Started from ") -> {
            context.getString(R.string.queue_source_started_from, removePrefix("Started from "))
        }

        else -> {
            this
        }
    }
