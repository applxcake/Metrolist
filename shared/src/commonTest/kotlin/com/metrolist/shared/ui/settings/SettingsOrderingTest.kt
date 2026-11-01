package com.metrolist.shared.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsOrderingTest {
    @Test
    fun lyricsSettingsGroupsIncludeAccessibilityInExpectedOrder() {
        val groups =
            listOf(
                SettingsGroupRegistration("alignment", "Alignment", items = emptyList()),
                SettingsGroupRegistration(
                    "accessibility",
                    "Accessibility",
                    items =
                        listOf(
                            SettingsItemRegistration("lyricsPlusLighter", "Plus lighter", control = SettingsControl.SWITCH),
                        ),
                ),
                SettingsGroupRegistration("display", "Display", items = emptyList()),
                SettingsGroupRegistration("behavior", "Behavior", items = emptyList()),
                SettingsGroupRegistration("lyricsAdvanced", "Advanced", items = emptyList()),
            )

        val prioritized = groups.prioritized(SettingsPageId.LYRICS)
        assertEquals(
            listOf("behavior", "display", "accessibility", "lyricsAdvanced", "alignment"),
            prioritized.map { it.id },
        )
        assertEquals(
            listOf("lyricsPlusLighter"),
            prioritized.first { it.id == "accessibility" }.items.map { it.id },
        )
    }
}
