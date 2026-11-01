package com.metrolist.shared.ui.settings

import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SettingsOrganizationTest {
    @Test
    fun movingControlsPreservesCallbacksPrerequisitesAndSearchDestinations() {
        var changed = false
        val quality = item("quality", "Audio quality")
        val pitch = item("pitch", "Pitch").copy(onCheckedChange = { changed = it })
        val processing =
            item("processing", "Audio processing").copy(
                enabled = false,
                description = "Enable normalization first",
                choices = listOf(SettingsChoice("native", "Native output")),
            )
        val queue = item("queue", "Restore queue")
        val original =
            registry(
                SettingsGroupRegistration("audio", "Audio", items = listOf(quality, pitch)),
                SettingsGroupRegistration("processing", "Processing", "Processing options", listOf(processing), enabled = false),
                SettingsGroupRegistration("queue", "Queue", items = listOf(queue)),
            )
        val organized =
            original
                .withSubpage(
                    SettingsPageId.PLAYER,
                    SettingsPageId.PLAYER_STYLE,
                    "Player style",
                    "Audio processing",
                    "More settings",
                    groupIds = setOf("processing"),
                    itemIds = setOf("pitch"),
                ).withSubpage(
                    SettingsPageId.PLAYER,
                    SettingsPageId.PLAYER_QUEUE,
                    "Queue",
                    "Queue restoration",
                    "More settings",
                    groupIds = setOf("queue"),
                )

        val parent = organized[SettingsPageId.PLAYER]!!
        val style = organized[SettingsPageId.PLAYER_STYLE]!!
        assertEquals(original.rootGroups, organized.rootGroups)
        assertSame(
            quality,
            parent.groups
                .first()
                .items
                .single(),
        )
        assertEquals(
            listOf(SettingsPageId.PLAYER_STYLE, SettingsPageId.PLAYER_QUEUE),
            parent.groups
                .last()
                .items
                .map { it.destination },
        )
        assertSame(
            pitch,
            style.groups
                .first()
                .items
                .single(),
        )
        style.groups
            .first()
            .items
            .single()
            .onCheckedChange!!(true)
        assertTrue(changed)
        assertFalse(style.groups.last().enabled)
        assertEquals("Processing options", style.groups.last().description)
        assertFalse(
            style.groups
                .last()
                .items
                .single()
                .enabled,
        )
        val result = settingsSearchResults(organized, "native output").single()
        assertEquals(SettingsPageId.PLAYER_STYLE, result.page.id)
        assertSame(processing, result.item)
        assertEquals("Native output", result.context)
        assertEquals(SettingsPageId.PLAYER_STYLE, settingsSearchResults(organized, "pitch").single().page.id)
        assertEquals(
            listOf(quality, pitch, processing, queue),
            organized.pages
                .flatMap { it.groups }
                .flatMap { it.items }
                .filter { it.control != SettingsControl.NAVIGATION },
        )
        assertEquals(3, original[SettingsPageId.PLAYER]!!.groups.size)
    }

    @Test
    fun unavailablePlatformControlsDoNotCreateEmptySubpages() {
        val original = registry(SettingsGroupRegistration("audio", "Audio", items = listOf(item("quality", "Quality"))))
        val organized =
            original.withSubpage(
                SettingsPageId.PLAYER,
                SettingsPageId.PLAYER_STYLE,
                "Player style",
                "Audio processing",
                "More settings",
                itemIds = setOf("androidOnly"),
            )
        assertSame(original, organized)
        assertNull(organized[SettingsPageId.PLAYER_STYLE])
        assertTrue(organized[SettingsPageId.PLAYER]!!.groups.flatMap { it.items }.none { it.destination != null })
    }

    private fun item(
        id: String,
        title: String,
    ) = SettingsItemRegistration(id, title, control = SettingsControl.SWITCH)

    private fun registry(vararg groups: SettingsGroupRegistration) =
        SettingsUiRegistry(
            pages =
                listOf(
                    SettingsPageRegistration(
                        SettingsPageId.PLAYER,
                        "Playback",
                        "Audio and queue",
                        MetrolistIcons.Outlined.PlayArrow,
                        SettingsTone.ROSE,
                        groups.toList(),
                    ),
                ),
            rootGroups = listOf(SettingsRootGroupRegistration("Playback", listOf(SettingsPageId.PLAYER))),
        )
}
