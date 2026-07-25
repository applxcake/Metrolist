package com.metrolist.shared.api

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinuationPagerTest {
    @Test
    fun findsTokensInCommandsAndNestedShelves() {
        val json =
            Json.parseToJsonElement(
                """
                {
                  "onResponseReceivedCommands": [
                    {"appendContinuationItemsCommand": {"continuationItems": [
                      {"continuationItemRenderer": {"continuationEndpoint": {"continuationCommand": {"token": "next"}}}}
                    ]}}
                  ]
                }
                """.trimIndent(),
            )

        assertEquals("next", json.findContinuationToken())
    }

    @Test
    fun doesNotGuessWhenResponseContainsMultipleContinuationBranches() {
        val json =
            Json.parseToJsonElement(
                """
                {
                  "primary": {"continuationCommand": {"token": "primary-next"}},
                  "secondary": {"continuationCommand": {"token": "secondary-next"}}
                }
                """.trimIndent(),
            )

        assertEquals(null, json.findContinuationToken())
    }

    @Test
    fun ambiguousContinuationMarksPageIncomplete() =
        runBlocking {
            val result = collectPages(ParsedPage(listOf(1), null, continuationAmbiguous = true)) { error("unused") }

            assertEquals(listOf(1), result.items)
            assertFalse(result.complete)
        }

    @Test
    fun repeatedTokenMarksResultIncomplete() =
        runBlocking {
            val result = collectPages(ParsedPage(listOf(1), "same")) { ParsedPage(listOf(2), "same") }

            assertEquals(listOf(1, 2), result.items)
            assertFalse(result.complete)
        }

    @Test
    fun failedPageMarksResultIncompleteWithoutLosingCollectedItems() =
        runBlocking {
            val result =
                collectPages(ParsedPage(listOf(1), "next")) {
                    error("network")
                }

            assertEquals(listOf(1), result.items)
            assertFalse(result.complete)
        }

    @Test
    fun cancellationIsNeverConvertedToPartialSuccess() {
        assertFailsWith<CancellationException> {
            runBlocking {
                collectPages(ParsedPage(listOf(1), "next")) {
                    throw CancellationException("cancelled")
                }
            }
        }
    }

    @Test
    fun finalPageMarksResultComplete() =
        runBlocking {
            val result = collectPages(ParsedPage(listOf(1), "next")) { ParsedPage(listOf(2), null) }

            assertEquals(listOf(1, 2), result.items)
            assertTrue(result.complete)
        }

    @Test
    fun collectsMoreThanFiveHundredItemsInSourceOrder() =
        runBlocking {
            val firstPage = (0 until 100).toList()
            val result =
                collectPages(ParsedPage(firstPage, "page-1")) { token ->
                    val page = token.removePrefix("page-").toInt()
                    val items = (page * 100 until (page + 1) * 100).toList()
                    ParsedPage(items, if (page < 5) "page-${page + 1}" else null)
                }

            assertEquals((0 until 600).toList(), result.items)
            assertTrue(result.complete)
        }
}
