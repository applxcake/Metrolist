package com.metrolist.android.playback

import com.metrolist.shared.model.RadioQueuePage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.buildRadioQueueRecommendations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RadioQueueBootstrapTest {
    @Test
    fun seedOnlyAndFilteredPagesStillLoadTheMixAndSuggestions() =
        runTest {
            val queue = mutableListOf(song("seed"))
            val requests = mutableListOf<String?>()
            val pages =
                mapOf(
                    null to page(listOf("seed"), "first"),
                    "first" to page(listOf("blocked", "seed"), "second"),
                    "second" to page(listOf("mix", "mix"), "third"),
                    "third" to page(listOf("mix", "suggestion"), "unused"),
                )
            bootstrapRadioQueue(
                loadPage = {
                    requests += it
                    pages.getValue(it)
                },
                isCurrent = { true },
                applyPage = { page, initial ->
                    val additions =
                        buildRadioQueueRecommendations(
                            page.songs,
                            queue.mapTo(mutableSetOf(), SongItem::id),
                            if (initial) "mix" else "suggestion",
                            { it.id == "blocked" },
                        )
                    queue += additions
                    additions.isNotEmpty()
                },
            )
            assertEquals(listOf(null, "first", "second", "third"), requests)
            assertEquals(listOf("seed", "mix", "suggestion"), queue.map(SongItem::id))
            assertEquals(listOf(null, "mix", "suggestion"), queue.map(SongItem::queueSourceTitle))
        }

    @Test
    fun exhaustedAndRepeatedContinuationsStopWithoutLooping() =
        runTest {
            for (continuation in listOf(null, "same")) {
                var requests = 0
                bootstrapRadioQueue(
                    loadPage = {
                        requests++
                        page(emptyList(), continuation)
                    },
                    isCurrent = { true },
                    applyPage = { _, _ -> false },
                )
                assertEquals(if (continuation == null) 1 else 2, requests)
            }
        }

    @Test
    fun endlessFilteredPagesHaveABoundedRequestCount() =
        runTest {
            var requests = 0
            bootstrapRadioQueue(
                loadPage = { page(emptyList(), (++requests).toString()) },
                isCurrent = { true },
                applyPage = { _, _ -> false },
            )
            assertEquals(10, requests)
        }

    @Test
    fun replacedQueueRejectsAnInFlightPage() =
        runTest {
            var current = true
            bootstrapRadioQueue(
                loadPage = {
                    current = false
                    page(listOf("stale"), "next")
                },
                isCurrent = { current },
                applyPage = { _, _ -> error("Stale recommendations must not replace the new queue") },
            )
            bootstrapRadioQueue(
                loadPage = { error("An obsolete bootstrap must not make another request") },
                isCurrent = { false },
                applyPage = { _, _ -> error("No page to apply") },
            )
        }

    @Test
    fun cancellationIsNotSwallowed() {
        assertThrows(CancellationException::class.java) {
            runTest {
                bootstrapRadioQueue(
                    loadPage = { throw CancellationException() },
                    isCurrent = { true },
                    applyPage = { _, _ -> error("No page to apply") },
                )
            }
        }
    }

    private fun page(
        ids: List<String>,
        continuation: String?,
    ) = RadioQueuePage(ids.map(::song), emptyList(), continuation)

    private fun song(id: String) = SongItem(id = id, title = id, thumbnail = null, artists = emptyList(), album = null)
}
