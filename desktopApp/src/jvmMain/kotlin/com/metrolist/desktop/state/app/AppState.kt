/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.utils.DiscordRPCManager
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.utils.MprisManager
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI

object AppState {
    val client get() = GlobalInnerTube.client
    internal val scope = CoroutineScope(Dispatchers.Main + Job())

    init {
        // Commented out updater for now
        /*
        scope.launch(Dispatchers.IO) {
            try {
                val conn =
                    URI("https://api.github.com/repos/MetrolistGroup/Metrolist-KMP/releases/latest")
                        .toURL()
                        .openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", "Metrolist-Desktop/${BuildConfig.APP_VERSION}")
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                conn.connect()
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val tag =
                    Json
                        .parseToJsonElement(body)
                        .jsonObject["tag_name"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.trimStart('v') ?: return@launch
                if (isNewerVersion(tag, BuildConfig.APP_VERSION)) UiState.availableUpdate = tag
            } catch (_: Exception) {
            }
        }
         */

        PlayerState.refreshHistory()
    }

    private fun isNewerVersion(
        latest: String,
        current: String,
    ): Boolean {
        val l = latest.split(".").mapNotNull { it.toIntOrNull() }
        val c = current.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        } catch (_: Exception) {
        }
    }

    fun openUpdatePage() {
        try {
            Desktop.getDesktop().browse(URI("https://github.com/MetrolistGroup/Metrolist-KMP/releases"))
        } catch (_: Exception) {
        }
    }

    suspend fun release() {
        SearchState.close()
        scope.coroutineContext[Job]?.cancelAndJoin()
        MprisManager.shutdown()
        DiscordRPCManager.shutdown()
        HistoryRepository.close()
        runCatching { GlobalYouTube.close() }
    }
}
