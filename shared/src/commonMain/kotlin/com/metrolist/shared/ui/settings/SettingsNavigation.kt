package com.metrolist.shared.ui.settings

internal fun settingsPageStackOnNavigate(
    pageStack: List<String>,
    pageId: SettingsPageId,
    parentPageId: SettingsPageId? = null,
    externalPages: Set<SettingsPageId> = emptySet(),
): List<String>? =
    if (pageId in externalPages) {
        null
    } else if (parentPageId == null) {
        listOf(pageId.name)
    } else {
        // The expanded layout displays its default tab before the stack has an entry.
        pageStack.ifEmpty { listOf(parentPageId.name) } + pageId.name
    }

internal fun canNavigateBackFromSettings(
    pageStack: List<String>,
    expanded: Boolean,
): Boolean = pageStack.size > if (expanded) 1 else 0
