package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

internal const val SPEED_DIAL_ITEM_LIMIT = 27

fun shouldShowSpeedDialSurprise(
    mediaItemCount: Int,
    isPinned: Boolean,
): Boolean = isPinned || mediaItemCount >= 9

internal fun speedDialRecommendations(
    apiQuickPicks: List<SongItem>,
    allApiSongs: List<SongItem>,
    keepListening: List<SongItem>,
    quickPicks: List<SongItem>,
    allApiItems: List<YTItem>,
): List<YTItem> =
    (apiQuickPicks + allApiSongs + allApiItems)
        .distinctBy { it.id }
        .ifEmpty { (keepListening + quickPicks).distinctBy { it.id } }

internal fun <T> personalizedSection(
    apiItems: List<T>,
    localFallback: List<T>,
    isFiltered: Boolean,
): List<T> = apiItems.takeIf { it.isNotEmpty() } ?: localFallback.takeUnless { isFiltered }.orEmpty()

internal fun mergeSpeedDialItems(
    pinned: List<YTItem>,
    recommendations: List<YTItem>,
): List<YTItem> =
    (pinned + recommendations)
        .distinctBy { it.id }
        .take(SPEED_DIAL_ITEM_LIMIT)
