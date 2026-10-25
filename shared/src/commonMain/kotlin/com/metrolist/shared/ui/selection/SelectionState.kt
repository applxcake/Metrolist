package com.metrolist.shared.ui.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Single source of truth for multi-select behaviour. Every screen (songs, albums, playlists,
 * history, queue) drives selection through this class so entering, toggling, "select all" and
 * leaving selection work identically everywhere.
 */
@Stable
class SelectionState {
    var active by mutableStateOf(false)
        private set
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    val count: Int get() = selectedIds.size

    fun isSelected(id: String): Boolean = id in selectedIds

    /** Long-press entry point: turns selection mode on and selects [id]. */
    fun begin(id: String) {
        active = true
        selectedIds = selectedIds + id
    }

    fun toggle(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun allSelected(ids: Collection<String>): Boolean = ids.isNotEmpty() && selectedIds.containsAll(ids)

    /** Selects every id in [ids], or deselects them all when they are already all selected. */
    fun toggleAll(ids: Collection<String>) {
        selectedIds = if (allSelected(ids)) selectedIds - ids.toSet() else selectedIds + ids
    }

    /** Drops selected ids that are no longer displayed (after a reload, filter or removal). */
    fun retain(ids: Collection<String>) {
        val visible = ids.toSet()
        if (!visible.containsAll(selectedIds)) selectedIds = selectedIds.intersect(visible)
    }

    /** Replaces the selection (e.g. keep only the items whose removal failed). */
    fun replaceWith(ids: Set<String>) {
        selectedIds = ids
    }

    fun exit() {
        active = false
        selectedIds = emptySet()
    }
}

@Composable
fun rememberSelectionState(vararg keys: Any?): SelectionState = remember(*keys) { SelectionState() }
