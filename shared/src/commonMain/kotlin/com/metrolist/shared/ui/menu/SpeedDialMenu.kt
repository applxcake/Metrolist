package com.metrolist.shared.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.launch

class SpeedDialToggle(
    val isPinned: Boolean,
    val toggle: () -> Unit,
)

@Composable
fun rememberSpeedDialToggle(
    item: YTItem,
    database: MusicDatabase,
): SpeedDialToggle {
    val dao = remember(database) { database.speedDialDao() }
    val pinnedItems by remember(dao) { dao.getAll() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val isPinned = pinnedItems.any { it.id == item.id }
    return remember(item, isPinned, dao, scope) {
        SpeedDialToggle(isPinned) {
            scope.launch {
                if (isPinned) dao.unpin(item.id) else dao.pin(SpeedDialItem.fromYTItem(item))
            }
        }
    }
}
