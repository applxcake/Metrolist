package com.metrolist.shared.settings

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import com.metrolist.shared.constants.LibraryGridColumnsKey
import com.metrolist.shared.constants.PlaylistSongSortingsKey
import com.metrolist.shared.constants.PlaylistSortType
import com.metrolist.shared.constants.SentryEnabledKey
import com.metrolist.shared.constants.SliderTrackThicknessDpKey
import com.metrolist.shared.model.CollectionSort
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SortDirection
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import com.russhwolf.settings.Settings as KmpSettings

class SettingsTest {
    @Test
    fun collectionCoversPersistIndependentlyAndRemovalRestoresDefaults() {
        val backing = MapSettings()
        val settings = Settings(backing)
        settings.setCollectionCover("liked", "/covers/liked.jpg")
        settings.setCollectionCover("downloaded", "/covers/downloaded.jpg")
        val restored = Settings(backing)
        assertEquals(settings.collectionCovers, restored.collectionCovers)
        val otherDevice = Settings(MapSettings())
        otherDevice.importBackupSettings(settings.exportBackupSettings())
        assertEquals(emptyMap(), otherDevice.collectionCovers)
        assertFailsWith<IllegalArgumentException> { restored.setCollectionCover("liked", " ") }
        restored.setCollectionCover("liked", null)
        assertEquals(mapOf("downloaded" to "/covers/downloaded.jpg"), Settings(backing).collectionCovers)
    }

    @Test
    fun globalLyricsOffsetSurvivesRestartAndBackupAndCanBeReset() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertEquals(0, settings.globalLyricsOffsetMs)
        for (offset in listOf(-500, 750, 0)) {
            settings.globalLyricsOffsetMs = offset
            assertEquals(offset, Settings(backing).globalLyricsOffsetMs)
            val restored = Settings(MapSettings())
            restored.importBackupSettings(settings.exportBackupSettings())
            assertEquals(offset, restored.globalLyricsOffsetMs)
        }
    }

    @Test
    fun defaultValuesIgnoreStoredValuesAndCustomKeys() {
        val settings = Settings(MapSettings())
        settings.lyricsTextSize = 20f
        settings.globalLyricsOffsetMs = 400
        assertEquals(36f, settings.defaultValue(settings::lyricsTextSize))
        assertEquals(0, settings.defaultValue(settings::globalLyricsOffsetMs))
    }

    @Test
    fun lyricsPlusLighterDefaultsToTrueAndSurvivesRestartAndBackup() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertEquals(true, settings.lyricsPlusLighter)
        settings.lyricsPlusLighter = false
        assertEquals(false, Settings(backing).lyricsPlusLighter)
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        assertEquals(false, restored.lyricsPlusLighter)
    }

    @Test
    fun playlistPickerSortingPersistsIndependentlyOfLibraryAndSurvivesBackup() {
        val backing = MapSettings()
        val settings = Settings(backing)
        val librarySorting = settings.librarySorting(LibraryFilterType.PLAYLISTS)
        settings.playlistPickerSort = PlaylistSortType.SONG_COUNT
        settings.playlistPickerSortDirection = SortDirection.DESCENDING
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(Settings(backing), restored)) {
            assertEquals(PlaylistSortType.SONG_COUNT, loaded.playlistPickerSort)
            assertEquals(SortDirection.DESCENDING, loaded.playlistPickerSortDirection)
            assertEquals(librarySorting, loaded.librarySorting(LibraryFilterType.PLAYLISTS))
        }
        settings.setLibrarySorting(LibraryFilterType.PLAYLISTS, LibrarySorting(LibraryContentSort.LAST_UPDATED, SortDirection.ASCENDING))
        assertEquals(PlaylistSortType.SONG_COUNT, settings.playlistPickerSort)
        assertEquals(SortDirection.DESCENDING, settings.playlistPickerSortDirection)
    }

    @Test
    fun ordinaryPlaylistsShareSortingWhileSpecialCollectionsPersistIndependently() {
        val backing = MapSettings()
        val settings = Settings(backing)
        val playlistA = "local:playlist-a"
        val playlistB = "playlist:remote-b"
        val liked = "special:liked"
        val downloaded = "special:downloaded"
        val cached = "special:cached"

        settings.setPlaylistSongSorting(playlistA, SavedPlaylistSongSorting(PlaylistSongSort.TITLE, SortDirection.ASCENDING))
        settings.setPlaylistSongSorting(playlistB, SavedPlaylistSongSorting(PlaylistSongSort.ARTIST, SortDirection.DESCENDING))
        settings.setPlaylistSongSorting(liked, SavedPlaylistSongSorting(PlaylistSongSort.DURATION, SortDirection.ASCENDING))
        settings.setPlaylistSongSorting(downloaded, SavedPlaylistSongSorting(PlaylistSongSort.ALBUM, SortDirection.DESCENDING))
        settings.setPlaylistCollectionSorting(downloaded, SavedPlaylistCollectionSorting(CollectionSort.SIZE, SortDirection.ASCENDING))
        settings.setPlaylistCollectionSorting(cached, SavedPlaylistCollectionSorting(CollectionSort.NEWEST, SortDirection.DESCENDING))

        val fromBackup = Settings(MapSettings())
        fromBackup.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(settings, Settings(backing), fromBackup)) {
            for (key in listOf(playlistA, playlistB, "playlist:unopened", "local:unopened")) {
                assertEquals(
                    SavedPlaylistSongSorting(PlaylistSongSort.ARTIST, SortDirection.DESCENDING),
                    loaded.playlistSongSorting(key, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING),
                )
            }
            assertEquals(
                SavedPlaylistSongSorting(PlaylistSongSort.DURATION, SortDirection.ASCENDING),
                loaded.playlistSongSorting(liked, PlaylistSongSort.DATE_ADDED, SortDirection.DESCENDING),
            )
        }
        val restored = Settings(backing)
        assertEquals(
            SavedPlaylistSongSorting(PlaylistSongSort.ARTIST, SortDirection.DESCENDING),
            restored.playlistSongSorting(playlistB, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING),
        )
        assertEquals(
            SavedPlaylistSongSorting(PlaylistSongSort.ALBUM, SortDirection.DESCENDING),
            restored.playlistSongSorting(downloaded, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING),
        )
        assertEquals(
            SavedPlaylistCollectionSorting(CollectionSort.SIZE, SortDirection.ASCENDING),
            restored.playlistCollectionSorting(downloaded, CollectionSort.NEWEST, SortDirection.DESCENDING),
        )
        assertEquals(
            SavedPlaylistCollectionSorting(CollectionSort.NEWEST, SortDirection.DESCENDING),
            restored.playlistCollectionSorting(cached, CollectionSort.SIZE, SortDirection.ASCENDING),
        )
    }

    @Test
    fun ordinaryPlaylistOverridesAreIgnoredWithoutLosingSavedLikedSorting() {
        val backing =
            MapSettings(
                PlaylistSongSortingsKey to
                    """{"playlist:remote":{"sort":"TITLE","direction":"DESCENDING"},
                    "local:local":{"sort":"ARTIST","direction":"ASCENDING"},
                    "special:liked":{"sort":"DURATION","direction":"ASCENDING"}}""",
            )
        val settings = Settings(backing)
        val ordinaryKeys = listOf("playlist:remote", "local:local")
        val original = SavedPlaylistSongSorting(PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING)
        for (key in ordinaryKeys) {
            assertEquals(original, settings.playlistSongSorting(key, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING))
        }
        settings.playlistSongSort = PlaylistSongSort.ALBUM
        settings.playlistSongSortDirection = SortDirection.DESCENDING
        val legacyGlobal = SavedPlaylistSongSorting(PlaylistSongSort.ALBUM, SortDirection.DESCENDING)
        for (key in ordinaryKeys) {
            assertEquals(legacyGlobal, settings.playlistSongSorting(key, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING))
        }
        val shared = SavedPlaylistSongSorting(PlaylistSongSort.YEAR, SortDirection.ASCENDING)
        settings.setPlaylistSongSorting("local:local", shared)
        val restored = Settings(backing)
        for (key in ordinaryKeys) {
            assertEquals(shared, restored.playlistSongSorting(key, PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING))
        }
        assertEquals(
            SavedPlaylistSongSorting(PlaylistSongSort.DURATION, SortDirection.ASCENDING),
            restored.playlistSongSorting("special:liked", restored.likedSongSort, restored.likedSongSortDirection),
        )
    }

    @Test
    fun changingAnOrdinaryPlaylistInvalidatesOtherPlaylistObserversButKeepsLikedDefaults() {
        val settings = Settings(MapSettings())
        val observer = SnapshotStateObserver { it() }
        var invalidations = 0
        observer.start()
        try {
            Snapshot.sendApplyNotifications()
            observer.observeReads(settings, { invalidations++ }) {
                settings.playlistSongSorting("playlist:observed", PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING)
            }
            val sorting = SavedPlaylistSongSorting(PlaylistSongSort.TITLE, SortDirection.DESCENDING)
            settings.setPlaylistSongSorting("local:changed", sorting)
            Snapshot.sendApplyNotifications()
            assertEquals(1, invalidations)
            assertEquals(sorting, settings.playlistSongSorting("playlist:observed", PlaylistSongSort.ORIGINAL, SortDirection.ASCENDING))
            assertEquals(
                SavedPlaylistSongSorting(PlaylistSongSort.DATE_ADDED, SortDirection.DESCENDING),
                settings.playlistSongSorting("special:liked", settings.likedSongSort, settings.likedSongSortDirection),
            )
        } finally {
            observer.stop()
            observer.clear()
        }
    }

    @Test
    fun cachedCollectionSortingSurvivesRestartAndBackupIndependentlyOfDownloads() {
        val backing = MapSettings()
        val settings = Settings(backing)
        settings.cachedCollectionSort = CollectionSort.SIZE
        settings.cachedCollectionSortDirection = SortDirection.ASCENDING
        settings.downloadedCollectionSort = CollectionSort.MOST_PLAYED
        settings.downloadedCollectionSortDirection = SortDirection.DESCENDING
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(Settings(backing), restored)) {
            assertEquals(CollectionSort.SIZE, loaded.cachedCollectionSort)
            assertEquals(SortDirection.ASCENDING, loaded.cachedCollectionSortDirection)
            assertEquals(CollectionSort.MOST_PLAYED, loaded.downloadedCollectionSort)
            assertEquals(SortDirection.DESCENDING, loaded.downloadedCollectionSortDirection)
        }
    }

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
        settings.libraryFilter = LibraryFilterType.TRACKS
        val restored = Settings(MapSettings())
        restored.importBackupSettings(settings.exportBackupSettings())
        for (loaded in listOf(Settings(backing), restored)) {
            assertEquals(LibraryFilterType.TRACKS, loaded.libraryFilter)
            expected.forEach { (filter, sorting) -> assertEquals(sorting, loaded.librarySorting(filter)) }
            assertEquals(expected.getValue(LibraryFilterType.ALL), loaded.librarySorting(LibraryFilterType.DEFAULT))
        }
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
    fun outOfRangeSliderThicknessIsPersistedWithinTheControlRange() {
        val backing = MapSettings(SliderTrackThicknessDpKey to 32f)

        assertEquals(10f, Settings(backing).sliderTrackThicknessDp)
        assertEquals(10f, backing.getFloatOrNull(SliderTrackThicknessDpKey))
    }

    @Test
    fun playbackStylesKeepDefaultStorageAndRoundTripWithoutChangingLegacyThickness() {
        val existing = Settings(MapSettings("sliderStyle" to 0, SliderTrackThicknessDpKey to 10f))
        assertEquals(SliderStyle.DEFAULT, existing.sliderStyle)
        assertEquals("DEFAULT", existing.sliderStyle.name)
        assertEquals(
            "0",
            existing
                .exportBackupSettings()
                .entries
                .single { it.key == "sliderStyle" }
                .value,
        )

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
