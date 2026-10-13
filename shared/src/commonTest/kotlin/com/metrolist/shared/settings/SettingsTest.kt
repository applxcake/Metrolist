package com.metrolist.shared.settings

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.LibraryGridColumnsKey
import com.metrolist.shared.constants.SentryEnabledKey
import com.metrolist.shared.constants.SliderTrackThicknessDpKey
import com.metrolist.shared.constants.TileGridCells
import com.metrolist.shared.constants.gridTileColumns
import com.metrolist.shared.constants.gridTileSize
import com.metrolist.shared.constants.speedDialLayout
import com.metrolist.shared.constants.thumbnailHeight
import com.metrolist.shared.model.SortDirection
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import com.russhwolf.settings.Settings as KmpSettings

class SettingsTest {
    @Test
    fun changingStartupCategoryResetsSavedFilterButNavigationKeepsIt() {
        val backing = MapSettings()
        val settings = Settings(backing)
        settings.libraryFilter = LibraryFilterType.PLAYLISTS
        settings.updateDefaultOpenTab("ALBUMS")
        assertEquals("ALBUMS", Settings(backing).defaultOpenTab)
        assertEquals(LibraryFilterType.DEFAULT, Settings(backing).libraryFilter)
        settings.libraryFilter = LibraryFilterType.ARTISTS
        settings.updateDefaultOpenTab("ALBUMS")
        assertEquals(LibraryFilterType.ARTISTS, Settings(backing).libraryFilter)
    }

    @Test
    fun librarySortPairsMigrateIndependentlyAndSurviveRestartAndBackup() {
        val backing = MapSettings("libraryContentSort" to LibraryContentSort.NAME.name)
        val settings = Settings(backing)
        settings.librarySortDirection = SortDirection.DESCENDING
        val legacy = LibrarySorting(LibraryContentSort.NAME, SortDirection.DESCENDING)
        LibraryFilterType.entries.forEach { assertEquals(legacy, settings.librarySorting(it)) }
        val playlists = LibrarySorting(LibraryContentSort.NAME, SortDirection.ASCENDING)
        val albums = LibrarySorting(LibraryContentSort.RECENTLY_ADDED, SortDirection.DESCENDING)
        val owned = LibrarySorting(LibraryContentSort.LAST_UPDATED, SortDirection.ASCENDING)
        settings.setLibrarySorting(LibraryFilterType.PLAYLISTS, playlists)
        settings.setLibrarySorting(LibraryFilterType.ALBUMS, albums)
        settings.setLibrarySorting(LibraryFilterType.DEFAULT, albums)
        settings.setLibrarySorting(LibraryFilterType.OWNED, owned)
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(settings, Settings(backing), restored)) {
            assertEquals(playlists, loaded.librarySorting(LibraryFilterType.PLAYLISTS))
            assertEquals(albums, loaded.librarySorting(LibraryFilterType.ALBUMS))
            assertEquals(albums, loaded.librarySorting(LibraryFilterType.ALL))
            assertEquals(legacy, loaded.librarySorting(LibraryFilterType.ARTISTS))
            assertEquals(owned, loaded.librarySorting(LibraryFilterType.OWNED))
            assertEquals(legacy, loaded.librarySorting(LibraryFilterType.PODCASTS))
        }
    }

    @Test
    fun everyLibraryFilterSortingSurvivesBackupAndRestart() {
        val backing = MapSettings()
        val settings = Settings(backing)
        val expected =
            LibraryFilterType.entries
                .filterNot { it == LibraryFilterType.DEFAULT }
                .mapIndexed { index, filter ->
                    filter to
                        LibrarySorting(
                            LibraryContentSort.entries[index % LibraryContentSort.entries.size],
                            SortDirection.entries[index % SortDirection.entries.size],
                        )
                }.toMap()
        expected.forEach { (filter, sorting) -> settings.setLibrarySorting(filter, sorting) }
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(Settings(backing), restored)) {
            expected.forEach { (filter, sorting) -> assertEquals(sorting, loaded.librarySorting(filter)) }
            assertEquals(expected.getValue(LibraryFilterType.ALL), loaded.librarySorting(LibraryFilterType.DEFAULT))
        }
    }

    @Test
    fun existingLibrarySortKeepsItsDirectionUntilChanged() {
        val backing = MapSettings("libraryContentSort" to LibraryContentSort.NAME.name)
        val settings = Settings(backing)
        assertEquals(SortDirection.ASCENDING, settings.librarySortDirection)
        settings.librarySortDirection = SortDirection.DESCENDING
        assertEquals(SortDirection.DESCENDING, Settings(backing).librarySortDirection)
    }

    @Test
    fun libraryColumnsPersistAndSurviveBackupWithBounds() {
        val backing = MapSettings(LibraryGridColumnsKey to 99)
        val settings = Settings(backing)
        assertEquals(5, settings.libraryGridColumns)
        settings.libraryGridColumns = 1
        assertEquals(2, Settings(backing).libraryGridColumns)
        for (columns in 2..5) {
            settings.libraryGridColumns = columns
            assertEquals(columns, Settings(backing).libraryGridColumns)
            val restored = Settings(MapSettings())
            restored.importBackupSettings(settings.exportBackupSettings())
            assertEquals(columns, restored.libraryGridColumns)
        }
    }

    @Test
    fun gridItemSizeDefaultsToBigPersistsAndSurvivesBackup() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertEquals(GridItemSize.BIG, settings.gridItemSize)
        for (size in GridItemSize.entries) {
            settings.gridItemSize = size
            assertEquals(size, Settings(backing).gridItemSize)
            val restored = Settings(MapSettings())
            restored.importBackupSettings(settings.exportBackupSettings())
            assertEquals(size, restored.gridItemSize)
        }
    }

    @Test
    fun libraryPinchColumnsDefaultsToAutoAndRejectsOutOfRangeValues() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertEquals(0, settings.libraryPinchColumns)
        for (columns in LibraryGridColumnsRange) {
            settings.libraryPinchColumns = columns
            assertEquals(columns, Settings(backing).libraryPinchColumns)
        }
        settings.libraryPinchColumns = 99
        assertEquals(0, Settings(backing).libraryPinchColumns)
    }

    @Test
    fun gridItemSizeUsesTheOriginalAppDimensions() {
        assertEquals(128f, GridItemSize.BIG.thumbnailHeight.value)
        assertEquals(104f, GridItemSize.SMALL.thumbnailHeight.value)
    }

    @Test
    fun gridTileSizeIsSharedByTheSpeedDialAndEveryGrid() {
        val width = 360.dp
        for (size in GridItemSize.entries) {
            val layout = speedDialLayout(width, size)
            val tile = gridTileSize(width, size)
            assertEquals(((width - GridTileSpacing * (layout.columns - 1)) / layout.columns).value, tile.value)
            val cells =
                with(TileGridCells(size)) {
                    with(Density(1f)) { calculateCrossAxisCellSizes(360, 6) }
                }
            assertEquals(layout.columns, cells.size)
            assertEquals(360, cells.sum() + 6 * (cells.size - 1))
        }
        assertEquals(3, gridTileColumns(360.dp, GridItemSize.BIG))
        assertEquals(4, gridTileColumns(360.dp, GridItemSize.SMALL))
    }

    @Test
    fun speedDialLayoutFollowsTheOriginalPagingRules() {
        val phone = speedDialLayout(368.dp, GridItemSize.BIG)
        assertEquals(3, phone.columns)
        assertEquals(3, phone.rows)
        assertEquals(9, phone.itemsPerPage)
        assertEquals(4, speedDialLayout(368.dp, GridItemSize.SMALL).columns)
        assertEquals(2, speedDialLayout(368.dp, GridItemSize.SMALL).rows)
        val tablet = speedDialLayout(1000.dp, GridItemSize.BIG)
        assertEquals(6, tablet.columns)
        assertEquals(1, tablet.rows)
    }

    @Test
    fun outOfRangeSliderThicknessIsPersistedWithinTheControlRange() {
        val backing = MapSettings(SliderTrackThicknessDpKey to 32f)

        assertEquals(10f, Settings(backing).sliderTrackThicknessDp)
        assertEquals(10f, backing.getFloatOrNull(SliderTrackThicknessDpKey))
    }

    @Test
    fun playbackStylesRoundTripWithoutChangingLegacyThickness() {
        for (style in SliderStyle.entries) {
            val source = Settings(MapSettings(SliderTrackThicknessDpKey to 10f))
            source.sliderStyle = style
            val backing = MapSettings()
            val restored = Settings(backing)
            restored.importBackupSettings(source.exportBackupSettings())

            assertEquals(style, restored.sliderStyle)
            restored.sliderStyle = SliderStyle.SLIM
            restored.sliderStyle = style
            assertEquals(10f, restored.sliderTrackThicknessDp)
            assertEquals(style, Settings(backing).sliderStyle)
        }
    }

    @Test
    fun miniPlayerActionsDefaultToPlaylistAndLikeAndPersistIndependently() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertEquals(true, settings.showMiniPlayerPlaylistButton)
        assertEquals(true, settings.showMiniPlayerLikeButton)
        assertEquals(false, settings.showMiniPlayerSubscribeButton)

        for (mask in 0..7) {
            settings.showMiniPlayerPlaylistButton = mask and 1 != 0
            settings.showMiniPlayerLikeButton = mask and 2 != 0
            settings.showMiniPlayerSubscribeButton = mask and 4 != 0
            val reloaded = Settings(backing)
            val restored = Settings(MapSettings())
            restored.importBackupSettings(settings.exportBackupSettings())
            for (actual in listOf(reloaded, restored)) {
                assertEquals(settings.showMiniPlayerPlaylistButton, actual.showMiniPlayerPlaylistButton)
                assertEquals(settings.showMiniPlayerLikeButton, actual.showMiniPlayerLikeButton)
                assertEquals(settings.showMiniPlayerSubscribeButton, actual.showMiniPlayerSubscribeButton)
            }
        }
    }

    @Test
    fun unchangedValuesAreNotWrittenAgain() {
        val backing = CountingSettings()
        val preferences = Settings(backing)

        preferences.dynamicTheme = true
        preferences.dynamicTheme = false
        preferences.dynamicTheme = false

        assertEquals(1, backing.booleanWrites)
    }

    @Test
    fun failedWritesDoNotUpdateTheCachedValue() {
        val backing = CountingSettings(failWrites = true)
        val preferences = Settings(backing)

        assertFailsWith<IllegalStateException> { preferences.dynamicTheme = false }
        assertEquals(true, preferences.dynamicTheme)
    }

    @Test
    fun writesRemainObservableAndPersistAcrossInstances() {
        val backing = MapSettings()
        val settings = Settings(backing)
        val observer = SnapshotStateObserver { it() }
        var invalidations = 0
        observer.start()
        try {
            Snapshot.sendApplyNotifications()
            observer.observeReads(settings, { invalidations++ }) {
                assertEquals(true, settings.dynamicTheme)
            }

            settings.dynamicTheme = false
            Snapshot.sendApplyNotifications()

            assertEquals(1, invalidations)
            assertEquals(false, settings.dynamicTheme)
            assertEquals(false, Settings(backing).dynamicTheme)
        } finally {
            observer.stop()
            observer.clear()
        }
    }

    @Test
    fun importingAndRestoringBackupSettingsRefreshesCachedValues() {
        val settings = Settings(MapSettings())
        val disabled = PortableSettings(entries = listOf(PortableSetting("dynamicTheme", SettingType.BOOLEAN, "false")))
        val enabled = PortableSettings(entries = listOf(PortableSetting("dynamicTheme", SettingType.BOOLEAN, "true")))

        settings.importBackupSettings(disabled)
        assertEquals(false, settings.dynamicTheme)
        settings.restoreBackupSettingsSnapshot(enabled)
        assertEquals(true, settings.dynamicTheme)
    }

    @Test
    fun backupRestoreDoesNotTransferSentryConsent() {
        val backing = MapSettings()
        val settings = Settings(backing)
        settings.sentryEnabled = true
        val backup = settings.exportBackupSettings()

        assertEquals(true, backing.getBooleanOrNull(SentryEnabledKey))
        assertFalse(backup.entries.any { it.key == SentryEnabledKey })

        settings.sentryEnabled = false
        settings.importBackupSettings(
            PortableSettings(entries = listOf(PortableSetting(SentryEnabledKey, SettingType.BOOLEAN, "true"))),
        )
        assertEquals(false, settings.sentryEnabled)
    }

    @Test
    fun invalidEnumOrdinalsUseTheDefaultWithoutOverwritingStorage() {
        for (ordinal in listOf(-1, Int.MAX_VALUE)) {
            val backing = MapSettings("themeMode" to ordinal, "musicVideoQuality" to ordinal)
            val settings = Settings(backing)

            assertEquals(ThemeMode.AUTO, settings.themeMode)
            assertEquals(MusicVideoQuality.AUTO, settings.musicVideoQuality)
            assertEquals(ordinal, backing.getIntOrNull("themeMode"))
            assertEquals(ordinal, backing.getIntOrNull("musicVideoQuality"))
        }
    }

    private class CountingSettings(
        private val delegate: KmpSettings = MapSettings(),
        private val failWrites: Boolean = false,
    ) : KmpSettings by delegate {
        var booleanWrites = 0

        override fun putBoolean(
            key: String,
            value: Boolean,
        ) {
            booleanWrites++
            check(!failWrites) { "write failed" }
            delegate.putBoolean(key, value)
        }
    }
}
