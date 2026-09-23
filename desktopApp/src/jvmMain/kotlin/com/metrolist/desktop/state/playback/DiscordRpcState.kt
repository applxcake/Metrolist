/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.discord.DiscordActivityBuilder
import com.metrolist.shared.discord.DiscordDefaults
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.PresenceStatus
import com.metrolist.shared.discord.resolveDiscordButtonLabel
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.discord_button1_text_default
import com.metrolist.shared.generated.resources.discord_button2_text_default
import com.metrolist.shared.generated.resources.discord_unknown_album
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import java.util.LinkedHashMap
import java.util.Locale

object DiscordRpcState {
    // Discord RPC Preferences
    var discordRpcEnabled by mutableStateOf(Settings.shared.enableDiscordIntegration)
    var discordRpcShowIdle by mutableStateOf(Settings.shared.discordRpcShowIdle)
    var discordRpcUseDetails by mutableStateOf(Settings.shared.discordRpcUseDetails)
    var discordRpcShowButtons by mutableStateOf(Settings.shared.discordRpcShowButtons)
    var discordRpcAppId by mutableStateOf(Settings.shared.discordRpcAppId)
    var discordRpcActivityType by mutableStateOf(Settings.shared.discordRpcActivityType)
    var discordRpcButton1Text by mutableStateOf(Settings.shared.discordRpcButton1Text)
    var discordRpcButton2Text by mutableStateOf(Settings.shared.discordRpcButton2Text)
    var discordRpcAppIdPref by mutableStateOf(Settings.shared.discordRpcAppId)
    var discordRpcButton1Url by mutableStateOf(Settings.shared.discordRpcButton1Url)
    var discordRpcButton2Url by mutableStateOf(Settings.shared.discordRpcButton2Url)
    var discordRpcShowArtistIcon by mutableStateOf(Settings.shared.discordRpcShowArtistIcon)

    var discordRpcButton1Visible by mutableStateOf(Settings.shared.discordRpcButton1Visible)
    var discordRpcButton2Visible by mutableStateOf(Settings.shared.discordRpcButton2Visible)

    // Discord RPC - cached artist icon
    var cachedArtistIcon by mutableStateOf<String?>(null)
    val artistIconCache =
        object : LinkedHashMap<String, String>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean = size > 30
        }

    fun toggleDiscordRpcShowArtistIcon(enabled: Boolean) {
        discordRpcShowArtistIcon = enabled
        Settings.shared.discordRpcShowArtistIcon = enabled
        updateDiscordRpc()
    }

    fun toggleDiscordRpc(enabled: Boolean) {
        discordRpcEnabled = enabled
        Settings.shared.enableDiscordIntegration = enabled
        updateDiscordRpc()
    }

    fun toggleDiscordRpcShowIdle(enabled: Boolean) {
        discordRpcShowIdle = enabled
        Settings.shared.discordRpcShowIdle = enabled
        updateDiscordRpc()
    }

    fun toggleDiscordRpcUseDetails(enabled: Boolean) {
        discordRpcUseDetails = enabled
        Settings.shared.discordRpcUseDetails = enabled
        updateDiscordRpc()
    }

    fun toggleDiscordRpcShowButtons(enabled: Boolean) {
        discordRpcShowButtons = enabled
        Settings.shared.discordRpcShowButtons = enabled
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton1Text(text: String) {
        discordRpcButton1Text = text
        Settings.shared.discordRpcButton1Text = text
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton2Text(text: String) {
        discordRpcButton2Text = text
        Settings.shared.discordRpcButton2Text = text
        updateDiscordRpc()
    }

    fun toggleDiscordRpcButton1Visible(enabled: Boolean) {
        discordRpcButton1Visible = enabled
        Settings.shared.discordRpcButton1Visible = enabled
        updateDiscordRpc()
    }

    fun toggleDiscordRpcButton2Visible(enabled: Boolean) {
        discordRpcButton2Visible = enabled
        Settings.shared.discordRpcButton2Visible = enabled
        updateDiscordRpc()
    }

    fun updateDiscordRpcAppId(id: String) {
        discordRpcAppId = id
        Settings.shared.discordRpcAppId = id
    }

    fun applyDiscordRpcAppId() {
        // Shared DiscordRpcManager doesn't support custom AppId easily yet,
        // but we'll stick to the default one for now or update it.
        updateDiscordRpc()
    }

    fun updateDiscordRpcActivityType(type: String) {
        discordRpcActivityType = type
        Settings.shared.discordRpcActivityType = type
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton1Url(url: String) {
        discordRpcButton1Url = url
        Settings.shared.discordRpcButton1Url = url
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton2Url(url: String) {
        discordRpcButton2Url = url
        Settings.shared.discordRpcButton2Url = url
        updateDiscordRpc()
    }

    internal fun updateDiscordRpc() {
        if (!PlayerState.externalReportingEnabled || !discordRpcEnabled) {
            DiscordRpcManager.clear()
            return
        }

        val song = PlayerState.currentTrack ?: return
        val isPlaying = PlayerState.isPlaying

        val now = System.currentTimeMillis()
        val currentPosition = PlayerState.player.currentPosition.value
        val adjustedTime = currentPosition
        val startTime = if (isPlaying) now - adjustedTime else 0L
        val durationMs = song.duration?.times(1000L) ?: PlayerState.player.duration.value
        val remainingMs = if (durationMs > 0) (durationMs - currentPosition).coerceAtLeast(0L) else null
        val endTime = if (isPlaying && remainingMs != null) now + remainingMs else null

        val artistName = song.artists.joinToString { it.name }.ifEmpty { runBlocking { getString(Res.string.unknown_artist) } }
        val songTitle = song.title

        val settings = Settings.shared
        val activity =
            DiscordActivityBuilder.build(
                song = song,
                artistName = artistName,
                albumName = song.album?.name,
                artistThumbnail = cachedArtistIcon ?: song.artists.firstOrNull()?.thumbnail,
                songTitle = songTitle,
                startTimestamp = startTime,
                endTimestamp = endTime,
                advancedMode = settings.discordAdvancedMode,
                activityType = settings.discordActivityType.toIntOrNull() ?: 2,
                activityName = settings.discordActivityName,
                stateTemplate = settings.discordStateTemplate,
                detailsTemplate = settings.discordDetailsTemplate,
                btn1Enabled = settings.discordButton1Enabled,
                btn1Label =
                    resolveDiscordButtonLabel(
                        settings.discordButton1Text,
                        DiscordDefaults.BUTTON1_LABEL,
                        runBlocking {
                            getString(Res.string.discord_button1_text_default)
                        },
                    ),
                btn1Url = settings.discordButton1Url,
                btn2Enabled = settings.discordButton2Enabled,
                btn2Label =
                    resolveDiscordButtonLabel(
                        settings.discordButton2Text,
                        DiscordDefaults.BUTTON2_LABEL,
                        runBlocking {
                            getString(Res.string.discord_button2_text_default)
                        },
                    ),
                btn2Url = settings.discordButton2Url,
                basicBtn1Label = runBlocking { getString(Res.string.discord_button1_text_default) },
                basicBtn2Label = runBlocking { getString(Res.string.discord_button2_text_default) },
                unknownAlbum = runBlocking { getString(Res.string.discord_unknown_album) },
            )

        DiscordRpcManager.setActivity(
            activity = activity,
            songId = song.id,
            isPlaying = isPlaying,
            status = PresenceStatus.Online,
        )
    }
}
