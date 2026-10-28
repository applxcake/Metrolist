/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.app

import androidx.compose.material3.SnackbarHostState
import com.metrolist.desktop.state.content.SearchState
import com.metrolist.desktop.update.DesktopUpdateManager
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.artwork.DirectCanvasProvider
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.could_not_download_update_manager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.utils.OsUtil
import dev.nucleusframework.share.ShareException
import dev.nucleusframework.share.ShareSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

object AppState {
    val directCanvasProvider by lazy { DirectCanvasProvider(GlobalYouTube.client) }
    val animatedArtworkService by lazy { AnimatedArtworkService(GlobalYouTube.client) }
    internal val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    val snackbarHostState = SnackbarHostState()

    init {
        if (OsUtil.isWindows && Settings.shared.checkForUpdates) checkForUpdates()
    }

    fun checkForUpdates() {
        if (!OsUtil.isWindows || UiState.isCheckingForUpdates) return
        scope.launch {
            UiState.isCheckingForUpdates = true
            UiState.updateCheckFailed = false
            try {
                DesktopUpdateManager.check().fold(
                    onSuccess = {
                        UiState.availableUpdate = it
                        UiState.hasCheckedForUpdates = true
                    },
                    onFailure = {
                        UiState.updateCheckFailed = true
                        AppLogger.warning("Updates", "Update check failed", it)
                    },
                )
            } finally {
                UiState.isCheckingForUpdates = false
            }
        }
    }

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
            scope.launch { snackbarHostState.showSnackbar(getString(Res.string.copied)) }
        } catch (_: Exception) {
        }
    }

    fun shareLink(
        link: String,
        title: String,
    ) {
        if (OsUtil.isLinux) {
            copyToClipboard(link)
            return
        }
        scope.launch {
            try {
                ShareSheet.share {
                    this.title = title
                    url(link)
                }
            } catch (e: ShareException) {
                AppLogger.warning("Main", "${e.error}: ${e.message}")
            }
        }
    }

    fun installUpdate() {
        val version = UiState.availableUpdate ?: return
        if (UiState.isDownloadingUpdate) return
        scope.launch {
            UiState.isDownloadingUpdate = true
            UiState.updateDownloadError = null
            val fallbackError = getString(Res.string.could_not_download_update_manager)
            DesktopUpdateManager.downloadAndLaunch(version).fold(
                onSuccess = { UiState.updateManagerStarted = true },
                onFailure = {
                    AppLogger.warning("Updates", "Update manager download failed", it)
                    UiState.updateDownloadError = fallbackError
                },
            )
            UiState.isDownloadingUpdate = false
        }
    }

    suspend fun release() {
        SearchState.close()
        scope.coroutineContext[Job]?.cancelAndJoin()
        DiscordRpcManager
            .destroy()
        runCatching { GlobalYouTube.close() }
    }
}
