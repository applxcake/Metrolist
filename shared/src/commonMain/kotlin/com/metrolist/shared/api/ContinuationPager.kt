package com.metrolist.shared.api

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class ParsedPage<T>(
    val items: List<T>,
    val continuation: String?,
    val continuationAmbiguous: Boolean = false,
)

internal data class PaginationResult<T>(
    val items: List<T>,
    val complete: Boolean,
)

internal fun String?.normalizedContinuation(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

internal suspend fun <T> collectPages(
    initial: ParsedPage<T>,
    maxRequests: Int = 50,
    loadNext: suspend (String) -> ParsedPage<T>,
): PaginationResult<T> {
    val items = initial.items.toMutableList()
    if (initial.continuationAmbiguous) return PaginationResult(items, complete = false)
    val seen = mutableSetOf<String>()
    var continuation = initial.continuation.normalizedContinuation()
    var requests = 0
    while (continuation != null) {
        if (!seen.add(continuation) || requests >= maxRequests) {
            return PaginationResult(items, complete = false)
        }
        val page =
            try {
                loadNext(continuation)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return PaginationResult(items, complete = false)
            }
        requests++
        items += page.items
        if (page.continuationAmbiguous) return PaginationResult(items, complete = false)
        continuation = page.continuation.normalizedContinuation()
    }
    return PaginationResult(items, complete = true)
}

internal fun JsonElement?.findContinuationToken(): String? = findContinuationTokens().singleOrNull()

internal fun JsonElement?.findContinuationTokens(): Set<String> {
    val tokens = mutableSetOf<String>()
    collectContinuationTokens(tokens)
    return tokens
}

private fun JsonElement?.collectContinuationTokens(tokens: MutableSet<String>) {
    when (this) {
        null -> {
            return
        }

        is JsonArray -> {
            forEach { it.collectContinuationTokens(tokens) }
        }

        is JsonObject -> {
            listOfNotNull(
                this["nextContinuationData"]
                    ?.jsonObject
                    ?.get("continuation")
                    ?.jsonPrimitive
                    ?.contentOrNull,
                this["reloadContinuationData"]
                    ?.jsonObject
                    ?.get("continuation")
                    ?.jsonPrimitive
                    ?.contentOrNull,
                this["continuationCommand"]
                    ?.jsonObject
                    ?.get("token")
                    ?.jsonPrimitive
                    ?.contentOrNull,
            ).mapNotNull(String::normalizedContinuation).forEach(tokens::add)
            values.forEach { it.collectContinuationTokens(tokens) }
        }

        else -> {
            return
        }
    }
}
