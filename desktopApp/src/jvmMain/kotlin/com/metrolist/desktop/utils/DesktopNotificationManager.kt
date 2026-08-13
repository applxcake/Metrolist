package com.metrolist.desktop.utils

import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.model.SongItem
import io.github.kdroidfilter.knotify.builder.AppConfig
import io.github.kdroidfilter.knotify.builder.ExperimentalNotificationsApi
import io.github.kdroidfilter.knotify.builder.Notification
import io.github.kdroidfilter.knotify.builder.NotificationInitializer
import io.github.kdroidfilter.knotify.builder.notification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Replaces the system tray icon with native OS notifications.
 *
 * Shows a "Now Playing" notification whenever the current track or play state changes, and exposes
 * playback controls (play/pause, next, previous), window focus, settings and quit through the
 * notification's action buttons / activation callback.
 */
object DesktopNotificationManager {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var onShowWindow: (() -> Unit)? = null
    private var onQuit: (() -> Unit)? = null
    private var initialized = false
    private var lastNotification: Notification? = null

    fun initialize(
        onShowWindow: () -> Unit,
        onQuit: () -> Unit,
    ) {
        this.onShowWindow = onShowWindow
        this.onQuit = onQuit
        runCatching {
            val iconPath = DesktopNotificationManager::class.java.getResource("/logo.png")?.toExternalForm()
            NotificationInitializer.configure(AppConfig(appName = "Metrolist", smallIcon = iconPath))
        }
        initialized = true
    }

    @OptIn(ExperimentalNotificationsApi::class)
    fun showNowPlaying(
        track: SongItem?,
        isPlaying: Boolean,
    ) {
        if (!initialized || track == null) return
        runCatching {
            lastNotification?.hide()
            val notification =
                notification(
                    title = track.title,
                    message = track.artists.joinToString { it.name }.ifBlank { "Metrolist" },
                    onActivated = { scope.launch { onShowWindow?.invoke() } },
                ) {
                    button(if (isPlaying) "Pause" else "Play") {
                        scope.launch { PlayerState.togglePlay() }
                    }
                    button("Next") {
                        scope.launch { PlayerState.skipNext() }
                    }
                    button("Previous") {
                        scope.launch { PlayerState.skipPrevious() }
                    }
                    button("Show Window") {
                        scope.launch { onShowWindow?.invoke() }
                    }
                    button("Settings") {
                        UiState.showSettings = true
                        scope.launch { onShowWindow?.invoke() }
                    }
                    button("Quit") {
                        onQuit?.invoke()
                    }
                }
            notification.send()
            lastNotification = notification
        }
    }

    fun cleanup() {
        runCatching { lastNotification?.hide() }
        lastNotification = null
        onShowWindow = null
        onQuit = null
        initialized = false
    }
}
