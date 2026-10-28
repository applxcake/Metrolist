package com.metrolist.shared.ui.settings

import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsSearchTest {
    @Test
    fun localizedChoicesCurrentValuesAndDisabledPrerequisitesAreSearchable() {
        val slider =
            SettingsItemRegistration(
                id = "slider",
                title = "Slider style",
                control = SettingsControl.CHOICE,
                choices = listOf(SettingsChoice("wavy", "Wavy"), SettingsChoice("slim", "Slim")),
                valueLabel = "Selected style",
                description = "Playback progress",
            )
        val dependent =
            SettingsItemRegistration(
                id = "minimum",
                title = "Minimum song duration",
                control = SettingsControl.SLIDER,
                enabled = false,
                description = "Enable Hide short songs to change this setting.",
            )
        val page =
            SettingsPageRegistration(
                id = SettingsPageId.PLAYER_STYLE,
                title = "Player",
                subtitle = "Appearance",
                icon = MetrolistIcons.Outlined.Tune,
                tone = SettingsTone.ROSE,
                groups = listOf(SettingsGroupRegistration("layout", "Layout", items = listOf(slider, dependent))),
            )
        val custom = page.copy(id = SettingsPageId.BACKUP_RESTORE, custom = true, searchTerms = listOf("Restore backup"))
        val registry = SettingsUiRegistry(listOf(page, custom), emptyList())
        assertEquals(listOf(SettingsSearchResult(custom, null, "Restore backup")), settingsSearchResults(registry, "restore"))
        assertEquals(listOf(SettingsSearchResult(page, slider, "Wavy")), settingsSearchResults(registry, "wavy"))
        assertEquals(listOf(SettingsSearchResult(page, slider, "Selected style")), settingsSearchResults(registry, "selected"))
        assertEquals(dependent.description, settingsSearchResults(registry, "minimum").single().context)
        assertEquals(1, settingsSearchResults(registry, "style").size)
        assertTrue(settingsSearchResults(registry, "missing").isEmpty())
        assertTrue(settingsSearchResults(registry, "").isEmpty())
    }
}
