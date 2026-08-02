package com.metrolist.shared.settings

import com.metrolist.shared.settings.catalog.CatalogContext
import com.metrolist.shared.settings.catalog.CatalogTextResolver
import com.metrolist.shared.settings.catalog.MetrolistSettingsCatalog
import com.metrolist.shared.settings.catalog.SettingKind
import com.metrolist.shared.settings.catalog.SettingOption
import com.metrolist.shared.settings.catalog.settingsCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SettingsCatalogTest {
    @Test
    fun sharedRegistrationHasStableSearchableBindings() {
        val settings = MetrolistSettingsCatalog.content.flattened().map { it.setting }

        assertEquals(listOf("showArtistSubscriberCount", "showMonthlyListeners"), settings.map { it.id })
        assertTrue(settings.all { it.binding != null && it.keywords.isNotEmpty() })
        assertEquals(1, MetrolistSettingsCatalog.content.search("monthly").size)
    }

    @Test
    fun buildersCreateTypedMetadataAndSearchRespectsVisibility() {
        val catalog =
            settingsCatalog {
                page("appearance", "appearance.title") {
                    group("theme", "theme.title") {
                        choice("themeMode", "theme.mode") {
                            options(listOf(SettingOption("system", "theme.system")))
                            searchableAs("Theme mode")
                        }
                        switch("advanced", "advanced.title") {
                            visibleWhen { it.values["showAdvanced"] == true }
                        }
                    }
                }
            }

        assertEquals(
            SettingKind.CHOICE,
            catalog
                .flattened()
                .first()
                .setting.kind,
        )
        assertEquals(1, catalog.search("theme").size)
        assertEquals(2, catalog.visible(CatalogContext(mapOf("showAdvanced" to true))).size)
    }

    @Test
    fun duplicateIdsAreRejectedWithinEachScope() {
        assertFailsWith<IllegalArgumentException> {
            settingsCatalog {
                page("page", "page") {
                    group("group", "group") {
                        switch("same", "one")
                        action("same", "two")
                    }
                }
            }
        }
    }

    @Test
    fun rangesAndEnabledConditionsAreUsable() {
        val catalog =
            settingsCatalog {
                page("playback", "playback") {
                    group("volumeGroup", "volume") {
                        slider("volume", "volume.value") {
                            range(0f, 1f, 0.1f)
                            enabledWhen { it.values["locked"] != true }
                        }
                    }
                }
            }

        val result = catalog.flattened().single().setting
        assertEquals(0.1f, result.range?.step)
        assertTrue(result.enabledWhen(CatalogContext()))
    }

    @Test
    fun boundSettingWritesHolderAndNavigationCarriesRoute() {
        var enabled = false
        var openedRoute = ""
        val catalog =
            settingsCatalog {
                page("settings", "settings") {
                    group("general", "general") {
                        switch("enabled", "enabled") {
                            boundBoolean({ enabled }) { enabled = it }
                            description("enabled.description")
                            keywords("toggle", "feature")
                            icon("toggle")
                        }
                        navigation("advanced", "advanced") {
                            route("settings/advanced")
                            action { openedRoute = "settings/advanced" }
                        }
                    }
                }
            }

        val toggle = catalog.flattened().first { it.setting.id == "enabled" }.setting
        @Suppress("UNCHECKED_CAST")
        (toggle.binding as com.metrolist.shared.settings.catalog.SettingBinding<Boolean>).write(true)
        assertTrue(enabled)
        assertEquals(
            "settings/advanced",
            catalog
                .flattened()
                .first { it.setting.id == "advanced" }
                .setting.route,
        )
        catalog
            .flattened()
            .first { it.setting.id == "advanced" }
            .setting.action
            ?.invoke()
        assertEquals("settings/advanced", openedRoute)
        assertEquals("Enabled", toggle.resolvedText(CatalogTextResolver { "Enabled" }))
    }

    @Test
    fun duplicateIdsAreRejectedAcrossCatalogScopes() {
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            settingsCatalog {
                page("same", "page") {
                    group("group", "group") { switch("setting", "setting") }
                }
                page("other", "other") {
                    group("setting", "group") { switch("other", "other") }
                }
            }
        }
    }
}
