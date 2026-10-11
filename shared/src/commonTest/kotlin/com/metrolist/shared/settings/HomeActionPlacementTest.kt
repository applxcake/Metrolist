package com.metrolist.shared.settings

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import com.metrolist.shared.constants.HistoryActionPlacementKey
import com.metrolist.shared.constants.ListenTogetherActionPlacementKey
import com.metrolist.shared.constants.PinnedAppItemIdsKey
import com.metrolist.shared.constants.StatisticsActionPlacementKey
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeActionPlacementTest {
    @Test
    fun freshDefaultsDoNotDependOnSidebarVisibility() {
        val settings = Settings(MapSettings("sidebarNavItems" to "history:true,stats:true,together:false"))
        assertEquals(HomeActionPlacement.ACCOUNT_MENU, settings.historyActionPlacement)
        assertEquals(HomeActionPlacement.APP_BAR, settings.listenTogetherActionPlacement)
        assertEquals(HomeActionPlacement.ACCOUNT_MENU, settings.statisticsActionPlacement)
    }

    @Test
    fun placementsPersistIndependentlyAndRoundTripThroughPortableAndBackupSettings() {
        val backing = MapSettings()
        val settings = Settings(backing)
        for (history in HomeActionPlacement.entries) {
            for (together in HomeActionPlacement.entries) {
                for (statistics in HomeActionPlacement.entries) {
                    settings.historyActionPlacement = history
                    settings.listenTogetherActionPlacement = together
                    settings.statisticsActionPlacement = statistics
                    assertPlacements(Settings(backing), history, together, statistics)
                    for (backup in listOf(settings.exportPortableSettings(), settings.exportBackupSettings())) {
                        val restored = Settings(MapSettings())
                        restored.importPortableSettings(backup)
                        assertPlacements(restored, history, together, statistics)
                        restored.importBackupSettings(backup)
                        assertPlacements(restored, history, together, statistics)
                    }
                }
            }
        }
    }

    @Test
    fun invalidOrdinalsUseEachActionsDefaultIncludingAfterImport() {
        for (invalid in listOf(-1, 3, Int.MAX_VALUE)) {
            val backing =
                MapSettings(
                    HistoryActionPlacementKey to invalid,
                    ListenTogetherActionPlacementKey to invalid,
                    StatisticsActionPlacementKey to invalid,
                    PinnedAppItemIdsKey to "history,statistics",
                )
            val settings = Settings(backing)
            assertPlacements(settings, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR, HomeActionPlacement.ACCOUNT_MENU)
            val restored = Settings(MapSettings())
            restored.importBackupSettings(settings.exportBackupSettings())
            assertPlacements(restored, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR, HomeActionPlacement.ACCOUNT_MENU)
        }
    }

    @Test
    fun malformedBackupPlacementsAreRejectedBeforeAnySettingsChange() {
        val settings = Settings(MapSettings())
        for (key in listOf(HistoryActionPlacementKey, ListenTogetherActionPlacementKey, StatisticsActionPlacementKey)) {
            for (entry in listOf(PortableSetting(key, SettingType.INT, "invalid"), PortableSetting(key, SettingType.STRING, "APP_BAR"))) {
                assertFailsWith<IllegalArgumentException> {
                    settings.importBackupSettings(
                        PortableSettings(entries = listOf(PortableSetting(PinnedAppItemIdsKey, SettingType.STRING, "history"), entry)),
                    )
                }
                assertEquals("", settings.pinnedAppItemIds)
                assertPlacements(settings, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR, HomeActionPlacement.ACCOUNT_MENU)
            }
        }
    }

    @Test
    fun legacyPinsMigrateOnceWithoutChangingUnrelatedPinsOrNavigationOrder() {
        val pins = " history, statistics, integrations, settings "
        val sidebar = "library:false,stats:true,home:true,history:false,together:true"
        val backing = MapSettings(PinnedAppItemIdsKey to pins, "sidebarNavItems" to sidebar)
        val settings = Settings(backing)
        assertPlacements(settings, HomeActionPlacement.APP_BAR, HomeActionPlacement.APP_BAR, HomeActionPlacement.APP_BAR)
        assertEquals(pins, settings.pinnedAppItemIds)
        assertEquals(sidebar, settings.sidebarNavItems)
        settings.historyActionPlacement = HomeActionPlacement.NOWHERE
        settings.statisticsActionPlacement = HomeActionPlacement.ACCOUNT_MENU
        assertPlacements(Settings(backing), HomeActionPlacement.NOWHERE, HomeActionPlacement.APP_BAR, HomeActionPlacement.ACCOUNT_MENU)
    }

    @Test
    fun explicitPlacementsOverrideStalePinsWithoutRemovingIntegrationsOrSettings() {
        val settings = Settings(MapSettings(PinnedAppItemIdsKey to " history,statistics,integrations,settings,, "))
        for (history in HomeActionPlacement.entries) {
            for (statistics in HomeActionPlacement.entries) {
                settings.historyActionPlacement = history
                settings.statisticsActionPlacement = statistics
                val expected = mutableSetOf("integrations", "settings")
                if (history == HomeActionPlacement.APP_BAR) expected.add("history")
                if (statistics == HomeActionPlacement.APP_BAR) expected.add("statistics")
                assertEquals(expected, settings.getPinnedAppBarItemIds())
            }
        }
    }

    @Test
    fun importingLegacyPinsMigratesMissingPlacementsButPreservesExplicitChoices() {
        val settings = Settings(MapSettings())
        settings.importPortableSettings(
            PortableSettings(entries = listOf(PortableSetting(PinnedAppItemIdsKey, SettingType.STRING, "history,statistics,settings"))),
        )
        assertPlacements(settings, HomeActionPlacement.APP_BAR, HomeActionPlacement.APP_BAR, HomeActionPlacement.APP_BAR)
        settings.importBackupSettings(
            PortableSettings(
                entries =
                    listOf(
                        PortableSetting(PinnedAppItemIdsKey, SettingType.STRING, "history,statistics,integrations"),
                        PortableSetting(HistoryActionPlacementKey, SettingType.INT, HomeActionPlacement.ACCOUNT_MENU.ordinal.toString()),
                        PortableSetting(StatisticsActionPlacementKey, SettingType.INT, HomeActionPlacement.NOWHERE.ordinal.toString()),
                    ),
            ),
        )
        assertPlacements(settings, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR, HomeActionPlacement.NOWHERE)
    }

    @Test
    fun changesAndImportsInvalidateReactiveReaders() {
        val settings = Settings(MapSettings())
        val observer = SnapshotStateObserver { it() }
        var invalidations = 0
        val onChanged: (Settings) -> Unit = { invalidations++ }
        observer.start()
        try {
            Snapshot.sendApplyNotifications()
            observer.observeReads(settings, onChanged) {
                assertPlacements(settings, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR, HomeActionPlacement.ACCOUNT_MENU)
            }
            settings.historyActionPlacement = HomeActionPlacement.NOWHERE
            settings.listenTogetherActionPlacement = HomeActionPlacement.ACCOUNT_MENU
            settings.statisticsActionPlacement = HomeActionPlacement.APP_BAR
            Snapshot.sendApplyNotifications()
            assertEquals(1, invalidations)
            observer.observeReads(settings, onChanged) {
                assertPlacements(settings, HomeActionPlacement.NOWHERE, HomeActionPlacement.ACCOUNT_MENU, HomeActionPlacement.APP_BAR)
            }
            settings.importBackupSettings(
                PortableSettings(
                    entries =
                        listOf(
                            PortableSetting(
                                ListenTogetherActionPlacementKey,
                                SettingType.INT,
                                HomeActionPlacement.NOWHERE.ordinal.toString(),
                            ),
                        ),
                ),
            )
            Snapshot.sendApplyNotifications()
            assertEquals(2, invalidations)
            assertEquals(HomeActionPlacement.NOWHERE, settings.listenTogetherActionPlacement)
        } finally {
            observer.stop()
            observer.clear()
        }
    }

    private fun assertPlacements(
        settings: Settings,
        history: HomeActionPlacement,
        together: HomeActionPlacement,
        statistics: HomeActionPlacement,
    ) {
        assertEquals(history, settings.historyActionPlacement)
        assertEquals(together, settings.listenTogetherActionPlacement)
        assertEquals(statistics, settings.statisticsActionPlacement)
    }
}
