package com.metrolist.shared.settings

import com.metrolist.shared.constants.HistoryActionPlacementKey
import com.metrolist.shared.constants.PinnedAppItemIdsKey
import com.metrolist.shared.constants.StatisticsActionPlacementKey
import com.russhwolf.settings.Settings as KmpSettings

enum class HomeActionPlacement { APP_BAR, ACCOUNT_MENU, NOWHERE }

fun Settings.getPinnedAppBarItemIds(): Set<String> =
    pinnedAppItemIds
        .split(",")
        .map(String::trim)
        .filter { it.isNotEmpty() && it != "history" && it != "statistics" }
        .toMutableSet()
        .apply {
            if (historyActionPlacement == HomeActionPlacement.APP_BAR) add("history")
            if (statisticsActionPlacement == HomeActionPlacement.APP_BAR) add("statistics")
        }

internal fun migrateHomeActionPlacements(settings: KmpSettings) {
    val pins =
        settings
            .getString(PinnedAppItemIdsKey, "")
            .split(",")
            .map(String::trim)
            .toSet()
    // Preserve explicit legacy pins, not the old unconditional history button or desktop sidebar defaults.
    for ((id, key) in listOf("history" to HistoryActionPlacementKey, "statistics" to StatisticsActionPlacementKey)) {
        if (!settings.hasKey(key) && id in pins) {
            settings.putInt(key, HomeActionPlacement.APP_BAR.ordinal)
        }
    }
}
