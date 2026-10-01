package com.metrolist.shared.playback

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.queue_source_added_manually
import com.metrolist.shared.generated.resources.queue_source_added_to_mix
import com.metrolist.shared.generated.resources.queue_source_started_from
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.model.SongItem
import org.jetbrains.compose.resources.getString

const val QUEUE_SOURCE_ADDED_MANUALLY = "metrolist:queue-source:added-manually"
const val QUEUE_SOURCE_AUTO_MIX = "metrolist:queue-source:auto-mix"
const val QUEUE_SOURCE_RECOMMENDED = "metrolist:queue-source:recommended"
private const val QUEUE_SOURCE_STARTED_FROM_PREFIX = "metrolist:queue-source:started-from:"

fun String?.isRecommendedQueueSource(): Boolean = this == QUEUE_SOURCE_RECOMMENDED || this == "Recommended"

fun String?.isAutoMixQueueSource(): Boolean = this == QUEUE_SOURCE_AUTO_MIX

fun String?.isRecommendationGeneratedQueueSource(): Boolean = isRecommendedQueueSource() || isAutoMixQueueSource()

fun SongItem.asManuallyAddedQueueItem(): SongItem =
    copy(
        queueSourceTitle =
            queueSourceTitle
                ?.takeUnless(String::isRecommendationGeneratedQueueSource)
                ?: QUEUE_SOURCE_ADDED_MANUALLY,
    )

suspend fun String.localizedQueueSourceTitle(): String =
    when {
        this == QUEUE_SOURCE_ADDED_MANUALLY || this == "Added manually" -> {
            getString(Res.string.queue_source_added_manually)
        }

        this == QUEUE_SOURCE_RECOMMENDED || this == "Recommended" -> {
            getString(Res.string.recommended)
        }

        this == QUEUE_SOURCE_AUTO_MIX -> {
            getString(Res.string.queue_source_added_to_mix)
        }

        startsWith(QUEUE_SOURCE_STARTED_FROM_PREFIX) -> {
            getString(Res.string.queue_source_started_from, removePrefix(QUEUE_SOURCE_STARTED_FROM_PREFIX))
        }

        startsWith("Started from ") -> {
            getString(Res.string.queue_source_started_from, removePrefix("Started from "))
        }

        else -> {
            this
        }
    }
