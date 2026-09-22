/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.update.DesktopUpdateManager
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.utils.MprisManager
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.artwork.LyprioCanvasProvider
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.could_not_download_update_manager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.utils.OsUtil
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
    val lyprioCanvasProvider by lazy {
        LyprioCanvasProvider.createOrNull(
            httpClient = GlobalYouTube.client,
            baseUrl = BuildConfig.LYPRIO_BASE_URL,
            signingKeyBase64 = BuildConfig.LYPRIO_HMAC_KEY,
            allowInsecureHttp = BuildConfig.DEBUG,
        )
    }
    internal val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    init {
        if (OsUtil.isWindows && Settings.shared.checkForUpdates) checkForUpdates()
    }

    fun checkForUpdates() {
        if (!OsUtil.isWindows) return
        scope.launch {
            UiState.availableUpdate = DesktopUpdateManager.check()
        }
    }

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        } catch (_: Exception) {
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
                onFailure = { UiState.updateDownloadError = it.message ?: fallbackError },
            )
            UiState.isDownloadingUpdate = false
        }
    }

    suspend fun release() {
        SearchState.close()
        scope.coroutineContext[Job]?.cancelAndJoin()
        MprisManager.shutdown()
        DiscordRpcManager
            .destroy()
        HistoryRepository.close()
        runCatching { GlobalYouTube.close() }
    }
}
