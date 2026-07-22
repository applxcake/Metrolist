/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.model.SongItem
import dev.firstdark.rpc.DiscordRpc
import dev.firstdark.rpc.enums.ActivityType
import dev.firstdark.rpc.handlers.RPCEventHandler
import dev.firstdark.rpc.models.DiscordRichPresence
import dev.firstdark.rpc.models.User

object DiscordRPCManager {
    private const val DEFAULT_CLIENT_ID = "1481169442346893362"
    private var rpc = DiscordRpc()
    private var initialized = false
    private var currentClientId = ""

    private var lastSongId: String? = null
    private var lastIsPlaying: Boolean? = null
    private var lastUpdateMillis: Long = 0
    private var lastPositionSeconds: Long = 0
    private var lastDurationSeconds: Long = 0
    private var lastSettingsSignature: String = ""
    private var lastArtistIcon: String? = null
    private var presenceVisible = false

    private var lastInitAttempt = 0L
    private const val INIT_RETRY_INTERVAL_MS = 30_000L
    private const val PAUSED_REFRESH_INTERVAL_MS = 30_000L
    private const val SEEK_TOLERANCE_SECONDS = 3L

    private val handler =
        object : RPCEventHandler() {
            override fun ready(user: User) {
                println("Discord RPC ready: ${user.username}")
                initialized = true
            }
        }

    fun init() {
        val clientId = DiscordRpcState.discordRpcAppId.ifBlank { DEFAULT_CLIENT_ID }
        if (initialized && currentClientId == clientId) return
        currentClientId = clientId
        try {
            rpc.init(clientId, handler, false)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun reinit() {
        initialized = false
        currentClientId = ""
        lastSongId = null
        lastIsPlaying = null
        lastUpdateMillis = 0
        lastPositionSeconds = 0
        lastDurationSeconds = 0
        lastSettingsSignature = ""
        lastArtistIcon = null
        presenceVisible = false
        lastInitAttempt = 0L
        try {
            rpc.shutdown()
        } catch (_: Exception) {
        }
        try {
            rpc = DiscordRpc()
        } catch (_: Exception) {
        }
        init()
    }

    @Synchronized
    fun shutdown() {
        if (!initialized && currentClientId.isEmpty()) return
        runCatching { if (initialized && presenceVisible) rpc.updatePresence(null) }
        runCatching { rpc.shutdown() }
        initialized = false
        currentClientId = ""
        presenceVisible = false
        lastSongId = null
        lastIsPlaying = null
    }

    fun update(
        song: SongItem?,
        isPlaying: Boolean,
        currentPositionMs: Long,
        artistIconOverride: String? = null,
    ) {
        if (!initialized) {
            val now = System.currentTimeMillis()
            if (now - lastInitAttempt >= INIT_RETRY_INTERVAL_MS) {
                lastInitAttempt = now
                init()
            }
            if (!initialized) return
        }

        if (song == null || (!isPlaying && !DiscordRpcState.discordRpcShowIdle)) {
            clear()
            return
        }

        val now = System.currentTimeMillis()
        val currentPositionSeconds = currentPositionMs / 1000

        val songDuration = song.duration
        val durationSeconds: Long =
            if (songDuration != null && songDuration > 0) {
                songDuration
            } else {
                PlayerState.player.duration.value / 1000
            }

        val songChanged = song.id != lastSongId
        val playingChanged = isPlaying != lastIsPlaying
        val elapsedSeconds = ((now - lastUpdateMillis).coerceAtLeast(0L)) / 1000L
        val expectedPositionDelta = if (isPlaying && lastIsPlaying == true) elapsedSeconds else 0L
        val actualPositionDelta = currentPositionSeconds - lastPositionSeconds
        val seeked =
            !songChanged && lastUpdateMillis > 0L &&
                kotlin.math.abs(actualPositionDelta - expectedPositionDelta) > SEEK_TOLERANCE_SECONDS
        val durationFetched = !songChanged && lastDurationSeconds == 0L && durationSeconds > 0L
        val settingsSignature = buildSettingsSignature()
        val settingsChanged = settingsSignature != lastSettingsSignature
        val artistIconChanged = artistIconOverride != lastArtistIcon
        val pausedRefreshDue = !isPlaying && (now - lastUpdateMillis) >= PAUSED_REFRESH_INTERVAL_MS

        if (!songChanged && !playingChanged && !seeked && !durationFetched && !settingsChanged && !artistIconChanged && !pausedRefreshDue) {
            return
        }

        lastSongId = song.id
        lastIsPlaying = isPlaying
        lastUpdateMillis = now
        lastPositionSeconds = currentPositionSeconds
        lastDurationSeconds = durationSeconds
        lastSettingsSignature = settingsSignature
        lastArtistIcon = artistIconOverride

        try {
            val albumName = song.album?.name
            val artistName = song.artists.joinToString { it.name }
            val firstArtist = song.artists.firstOrNull()

            val actType =
                when (DiscordRpcState.discordRpcActivityType) {
                    "PLAYING" -> ActivityType.PLAYING
                    "WATCHING" -> ActivityType.WATCHING
                    "COMPETING" -> ActivityType.COMPETING
                    else -> ActivityType.LISTENING
                }

            val builder =
                DiscordRichPresence
                    .builder()
                    .details(song.title)
                    .state(artistName)
                    .largeImageKey(song.thumbnail ?: "icon")
                    .largeImageText(albumName ?: song.title)
                    .activityType(actType)

            if (firstArtist != null && DiscordRpcState.discordRpcShowArtistIcon) {
                val artistIconUrl = artistIconOverride ?: firstArtist.thumbnail
                if (isPlaying) {
                    if (artistIconUrl != null) {
                        builder.smallImageKey(artistIconUrl)
                        builder.smallImageText(firstArtist.name)
                    }
                } else {
                    builder.smallImageKey(artistIconUrl ?: "pause")
                    builder.smallImageText("⏸ ${firstArtist.name}")
                }
            } else if (!isPlaying) {
                builder.smallImageKey("pause")
                builder.smallImageText("Paused")
            }

            if (isPlaying) {
                val nowSeconds = now / 1000
                builder.startTimestamp(nowSeconds - currentPositionSeconds)
                if (durationSeconds > 0) {
                    builder.endTimestamp(nowSeconds - currentPositionSeconds + durationSeconds)
                }
            }

            if (DiscordRpcState.discordRpcShowButtons) {
                val buttons = mutableListOf<DiscordRichPresence.RPCButton>()

                if (DiscordRpcState.discordRpcButton1Visible) {
                    val label =
                        DiscordRpcState.discordRpcButton1Text
                            .replace("{song_name}", song.title)
                            .replace("{artist_name}", artistName)
                            .replace("{album_name}", albumName ?: "")
                    val url =
                        DiscordRpcState.discordRpcButton1Url
                            .replace("{video_id}", song.id)
                            .replace("{song_name}", song.title)
                            .replace("{artist_name}", artistName)
                            .replace("{album_name}", albumName ?: "")
                    if (url.isNotBlank()) {
                        buttons.add(DiscordRichPresence.RPCButton.of(label, url))
                    }
                }

                if (DiscordRpcState.discordRpcButton2Visible) {
                    val label =
                        DiscordRpcState.discordRpcButton2Text
                            .replace("{song_name}", song.title)
                            .replace("{artist_name}", artistName)
                            .replace("{album_name}", albumName ?: "")
                    val url =
                        DiscordRpcState.discordRpcButton2Url
                            .replace("{video_id}", song.id)
                            .replace("{song_name}", song.title)
                            .replace("{artist_name}", artistName)
                            .replace("{album_name}", albumName ?: "")
                    if (url.isNotBlank()) {
                        buttons.add(DiscordRichPresence.RPCButton.of(label, url))
                    }
                }

                if (buttons.isNotEmpty()) {
                    builder.buttons(buttons)
                }
            }

            rpc.updatePresence(builder.build())
            presenceVisible = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun clear() {
        if (!initialized) return
        if (!presenceVisible) return
        lastSongId = null
        lastIsPlaying = null
        lastPositionSeconds = 0
        lastDurationSeconds = 0
        lastSettingsSignature = ""
        lastArtistIcon = null
        try {
            rpc.updatePresence(null)
            presenceVisible = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun buildSettingsSignature(): String =
        listOf(
            DiscordRpcState.discordRpcShowIdle,
            DiscordRpcState.discordRpcUseDetails,
            DiscordRpcState.discordRpcShowButtons,
            DiscordRpcState.discordRpcActivityType,
            DiscordRpcState.discordRpcButton1Visible,
            DiscordRpcState.discordRpcButton1Text,
            DiscordRpcState.discordRpcButton1Url,
            DiscordRpcState.discordRpcButton2Visible,
            DiscordRpcState.discordRpcButton2Text,
            DiscordRpcState.discordRpcButton2Url,
            DiscordRpcState.discordRpcShowArtistIcon,
        ).joinToString("|")
}
