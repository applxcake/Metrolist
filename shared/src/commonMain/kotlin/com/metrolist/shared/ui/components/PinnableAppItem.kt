package com.metrolist.shared.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.history
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource

enum class PinnableAppItem(
    val id: String,
    val labelRes: StringResource,
    val icon: ImageVector,
) {
    HISTORY("history", Res.string.history, MetrolistIcons.Filled.History),
    STATISTICS("statistics", Res.string.statistics, MetrolistIcons.Filled.BarChart4Bars),
    INTEGRATIONS("integrations", Res.string.integrations, MetrolistIcons.Outlined.Extension),
    SETTINGS("settings", Res.string.settings, MetrolistIcons.Outlined.Settings),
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
