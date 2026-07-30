package com.metrolist.android.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

enum class PinnableAppItem(
    val id: String,
    val labelResId: Int,
    val icon: ImageVector,
) {
    HISTORY("history", R.string.history, MetrolistIcons.Filled.History),
    STATISTICS("statistics", R.string.statistics, MetrolistIcons.Filled.BarChart4Bars),
    INTEGRATIONS("integrations", R.string.integrations, MetrolistIcons.Outlined.Extension),
    SETTINGS("settings", R.string.settings, MetrolistIcons.Outlined.Settings),
    ;

    companion object {
        fun loadPinnedIds(): Set<String> =
            Settings.shared.pinnedAppItemIds
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

        fun togglePinned(id: String) {
            val current = loadPinnedIds().toMutableSet()
            if (id in current) current.remove(id) else current.add(id)
            Settings.shared.pinnedAppItemIds = current.joinToString(",")
        }

        fun isPinned(id: String): Boolean = id in loadPinnedIds()
    }
}
