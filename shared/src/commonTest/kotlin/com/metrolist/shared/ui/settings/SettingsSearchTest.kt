package com.metrolist.shared.ui.settings

import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsSearchTest {
    @Test
    fun disabledListenTogetherIsExcludedFromSearchButRemainsInIntegrations() {
        val together =
            SettingsPageRegistration(
                id = SettingsPageId.LISTEN_TOGETHER,
                title = "Listen Together",
                subtitle = "Rooms",
                icon = MetrolistIcons.Outlined.Group,
                tone = SettingsTone.BLUE,
                groups =
                    listOf(
                        SettingsGroupRegistration(
                            id = "room",
                            title = "Room",
                            items = listOf(SettingsItemRegistration("server", "Room server", control = SettingsControl.NAVIGATION)),
                        ),
                    ),
            )
        val device = together.copy(id = SettingsPageId.DEVICE_CONNECT, title = "Device Connect", groups = emptyList())
        val registry =
            SettingsUiRegistry(
                pages = listOf(together, device),
                rootGroups = listOf(SettingsRootGroupRegistration("Integrations", listOf(together.id, device.id))),
            )

        assertEquals(listOf(device.id), settingsSearchResults(registry, "room", false).map { it.page.id })
        assertEquals(
            listOf(together.id, together.id, device.id),
            settingsSearchResults(registry, "room", true).map { it.page.id },
        )
        assertEquals(together, registry[SettingsPageId.LISTEN_TOGETHER])
        assertEquals(listOf(together.id, device.id), registry.rootGroups.single().pages)
    }
}
