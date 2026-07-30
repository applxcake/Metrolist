/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.listentogether.DesktopListenTogetherPlayback
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.XdgUtils
import com.metrolist.shared.listentogether.ListenTogetherLogLevel
import com.metrolist.shared.listentogether.ListenTogetherLogger
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherPresentationText
import com.metrolist.shared.listentogether.ListenTogetherText
import com.metrolist.shared.listentogether.ListenTogetherTrackResolver
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.listentogether.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.websocket.WebSockets
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Properties

object ListenTogetherState {
    private const val MAX_FRAME_SIZE_BYTES = 256L * 1024
    private val timestampFormatter = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

    init {
        migrateLegacySettings()
    }

    private val httpClient =
        HttpClient(CIO) {
            install(WebSockets) {
                maxFrameSize = MAX_FRAME_SIZE_BYTES
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000L
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = 60_000L
            }
        }

    val listenTogetherManager =
        ListenTogetherManager(
            callerScope = AppState.scope,
            httpClient = httpClient,
            playback = DesktopListenTogetherPlayback(),
            resolver =
                ListenTogetherTrackResolver { track ->
                    GlobalYouTubeRepository.instance.getSongMetadata(track.id) ?: track.toSongItem()
                },
            monotonicClockMs = { System.nanoTime() / 1_000_000L },
            wallClockMs = System::currentTimeMillis,
            timestampFormatter = { timestampFormatter.format(Instant.ofEpochMilli(it)) },
            presentationText = ListenTogetherPresentationText(::presentationText),
            logger =
                ListenTogetherLogger { level, message ->
                    when (level) {
                        ListenTogetherLogLevel.INFO -> AppLogger.info("ListenTogether", message)
                        ListenTogetherLogLevel.WARNING -> AppLogger.warning("ListenTogether", message)
                        ListenTogetherLogLevel.ERROR -> AppLogger.error("ListenTogether", message)
                        ListenTogetherLogLevel.DEBUG -> AppLogger.debug("ListenTogether", message)
                    }
                },
        )

    fun initialize() = Unit

    fun close() {
        listenTogetherManager.close()
        httpClient.close()
    }

    private fun presentationText(key: ListenTogetherText): String =
        when (key) {
            ListenTogetherText.CONNECTION_FAILED -> "Connection failed"
            ListenTogetherText.ROOM_CREATED -> "Room created"
            ListenTogetherText.JOINED_ROOM -> "Joined room"
            ListenTogetherText.JOIN_REJECTED -> "Join request rejected"
            ListenTogetherText.KICKED -> "Removed from room"
            ListenTogetherText.SERVER_ERROR -> "Server error"
            ListenTogetherText.BLOCKED_BY_HOST -> "Blocked by host"
            ListenTogetherText.BUFFER_WAIT -> "Waiting for listeners to buffer"
            ListenTogetherText.HOST_CHANGED -> "Room host changed"
            ListenTogetherText.USER_JOINED -> "User joined"
            ListenTogetherText.USER_LEFT -> "User left"
            ListenTogetherText.RECONNECTED -> "Reconnected"
            ListenTogetherText.SUGGESTION_RECEIVED -> "Song suggestion received"
        }

    private fun migrateLegacySettings() {
        val legacyFile = File(XdgUtils.getXdgConfigHome(), "metrolist/listen_together.properties")
        val migratedFile = File(legacyFile.parentFile, "${legacyFile.name}.migrated")
        if (!legacyFile.isFile || migratedFile.exists()) return
        val properties = Properties().apply { legacyFile.inputStream().use { load(it) } }
        Settings.shared.listenTogetherUsername = properties.getProperty("username", Settings.shared.listenTogetherUsername)
        Settings.shared.listenTogetherAutoApproveJoinRequests =
            properties
                .getProperty("auto_approve_joins", Settings.shared.listenTogetherAutoApproveJoinRequests.toString())
                .toBoolean()
        Settings.shared.listenTogetherAutoApproveSongSuggestions =
            properties
                .getProperty("auto_approve_suggestions", Settings.shared.listenTogetherAutoApproveSongSuggestions.toString())
                .toBoolean()
        Settings.shared.listenTogetherSyncHostVolume =
            properties.getProperty("sync_volume", Settings.shared.listenTogetherSyncHostVolume.toString()).toBoolean()
        properties
            .getProperty("server_url")
            ?.takeIf(::isAllowedListenTogetherServerUrl)
            ?.let { Settings.shared.listenTogetherServerUrl = it }
        Settings.shared.listenTogetherCustomServers =
            properties.getProperty("custom_servers", Settings.shared.listenTogetherCustomServers)
        Settings.shared.listenTogetherBlockedUsers =
            properties
                .getProperty("blocked_users", Settings.shared.listenTogetherBlockedUsers)
                .split(',')
                .joinToString("\n") { it.trim() }
        Settings.shared.listenTogetherPairedRoomCode =
            properties.getProperty("paired_room_code", Settings.shared.listenTogetherPairedRoomCode)
        Settings.shared.listenTogetherAutoJoinPairedRoom =
            properties
                .getProperty("auto_join_paired_room", Settings.shared.listenTogetherAutoJoinPairedRoom.toString())
                .toBoolean()
        if (!legacyFile.renameTo(migratedFile)) migratedFile.createNewFile()
    }
}
