package com.metrolist.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.ui.components.updateArtworkTheme
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ArtworkThemeTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(PropertiesSettings(Properties())))
        Settings.shared.materialYouEnabled = true
        Settings.shared.dynamicTheme = true
        Settings.shared.selectedThemeColor = 0xFF336699
        UiState.artworkSeedColor = null
    }

    @AfterTest
    fun tearDown() {
        UiState.artworkSeedColor = null
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun missingArtworkClearsPreviousSongAndUsesTheMaterialYouFallback() =
        runTest {
            for (missingUrl in listOf("", "  ")) {
                updateArtworkTheme("song-a") { Color.Red }
                assertEquals(Color.Red, UiState.seedColor)

                var loadCount = 0
                updateArtworkTheme(missingUrl) {
                    loadCount++
                    Color.Green
                }
                assertEquals(0, loadCount)
                assertNull(UiState.artworkSeedColor)
                assertEquals(DefaultThemeColor, UiState.seedColor)
            }
        }

    @Test
    fun failedExtractionClearsPreviousSongAndNextSuccessRestoresArtwork() =
        runTest {
            updateArtworkTheme("song-a") { Color.Red }

            updateArtworkTheme("song-b") { error("Image decoding failed") }
            assertNull(UiState.artworkSeedColor)
            assertEquals(DefaultThemeColor, UiState.seedColor)

            updateArtworkTheme("song-c") { Color.Green }
            assertEquals(Color.Green, UiState.seedColor)
            updateArtworkTheme("song-d") { null }
            assertNull(UiState.artworkSeedColor)
            assertEquals(DefaultThemeColor, UiState.seedColor)
        }

    @Test
    fun materialYouTogglePreservesCurrentArtworkWhileCustomColorChanges() =
        runTest {
            updateArtworkTheme("song-a") { Color.Red }
            Settings.shared.materialYouEnabled = false
            Settings.shared.selectedThemeColor = 0xFF112233
            assertEquals(Color(0xFF112233), UiState.seedColor)
            Settings.shared.materialYouEnabled = true
            assertEquals(Color.Red, UiState.seedColor)
            Settings.shared.dynamicTheme = false
            assertEquals(DefaultThemeColor, UiState.seedColor)
        }

    @Test
    fun cancellationDoesNotClearTheCurrentPalette() =
        runTest {
            updateArtworkTheme("song-a") { Color.Red }
            assertFailsWith<CancellationException> {
                updateArtworkTheme("cancelled") { throw CancellationException() }
            }
            assertEquals(Color.Red, UiState.seedColor)
        }

    @Test
    fun cancelledOldRequestCannotReplaceNewerArtwork() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val oldRequest =
                launch {
                    updateArtworkTheme("song-a") {
                        withContext(NonCancellable) {
                            started.complete(Unit)
                            finish.await()
                            Color.Red
                        }
                    }
                }
            started.await()
            oldRequest.cancel()
            updateArtworkTheme("song-b") { Color.Green }
            finish.complete(Unit)
            oldRequest.join()
            assertEquals(Color.Green, UiState.seedColor)
        }
}
