/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.composeApp.utils.DiscordRPCManager

object DiscordRpcState {
    // Discord RPC Preferences
    var discordRpcEnabled by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_ENABLED", false))
    var discordRpcShowIdle by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_SHOW_IDLE", true))
    var discordRpcUseDetails by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_USE_DETAILS", true))
    var discordRpcShowButtons by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_SHOW_BUTTONS", true))
    var discordRpcAppId by mutableStateOf(AppSettings.settings.getString("DISCORD_RPC_APP_ID", ""))
    var discordRpcActivityType by mutableStateOf(AppSettings.settings.getString("DISCORD_RPC_ACTIVITY_TYPE", "LISTENING"))
    var discordRpcButton1Text by mutableStateOf(AppSettings.settings.getString("DISCORD_RPC_BUTTON1_TEXT", "Listen on YouTube Music"))
    var discordRpcButton2Text by mutableStateOf(AppSettings.settings.getString("DISCORD_RPC_BUTTON2_TEXT", "Visit Metrolist"))
    var discordRpcAppIdPref by mutableStateOf(AppSettings.settings.getString("DISCORD_RPC_APP_ID", "")) // duplicate appId workaround
    var discordRpcButton1Url by mutableStateOf(
        AppSettings.settings.getString(
            "DISCORD_RPC_BUTTON1_URL",
            "https://music.youtube.com/watch?v={video_id}",
        ),
    )
    var discordRpcButton2Url by mutableStateOf(
        AppSettings.settings.getString(
            "DISCORD_RPC_BUTTON2_URL",
            "https://github.com/MetrolistGroup/Metrolist",
        ),
    )
    var discordRpcShowArtistIcon by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_SHOW_ARTIST_ICON", true))

    var discordRpcButton1Visible by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_BUTTON1_VISIBLE", true))
    var discordRpcButton2Visible by mutableStateOf(AppSettings.settings.getBoolean("DISCORD_RPC_BUTTON2_VISIBLE", true))

    // Discord RPC - cached artist icon
    var cachedArtistIcon by mutableStateOf<String?>(null)
    val artistIconCache = mutableMapOf<String, String>()

    fun toggleDiscordRpcShowArtistIcon(enabled: Boolean) {
        discordRpcShowArtistIcon = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_SHOW_ARTIST_ICON", enabled)
    }

    fun toggleDiscordRpc(enabled: Boolean) {
        discordRpcEnabled = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_ENABLED", enabled)
        updateDiscordRpc()
    }

    fun toggleDiscordRpcShowIdle(enabled: Boolean) {
        discordRpcShowIdle = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_SHOW_IDLE", enabled)
        updateDiscordRpc()
    }

    fun toggleDiscordRpcUseDetails(enabled: Boolean) {
        discordRpcUseDetails = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_USE_DETAILS", enabled)
        updateDiscordRpc()
    }

    fun toggleDiscordRpcShowButtons(enabled: Boolean) {
        discordRpcShowButtons = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_SHOW_BUTTONS", enabled)
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton1Text(text: String) {
        discordRpcButton1Text = text
        AppSettings.settings.putString("DISCORD_RPC_BUTTON1_TEXT", text)
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton2Text(text: String) {
        discordRpcButton2Text = text
        AppSettings.settings.putString("DISCORD_RPC_BUTTON2_TEXT", text)
        updateDiscordRpc()
    }

    fun toggleDiscordRpcButton1Visible(enabled: Boolean) {
        discordRpcButton1Visible = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_BUTTON1_VISIBLE", enabled)
        updateDiscordRpc()
    }

    fun toggleDiscordRpcButton2Visible(enabled: Boolean) {
        discordRpcButton2Visible = enabled
        AppSettings.settings.putBoolean("DISCORD_RPC_BUTTON2_VISIBLE", enabled)
        updateDiscordRpc()
    }

    fun updateDiscordRpcAppId(id: String) {
        discordRpcAppId = id
        AppSettings.settings.putString("DISCORD_RPC_APP_ID", id)
    }

    fun applyDiscordRpcAppId() {
        DiscordRPCManager.reinit()
        updateDiscordRpc()
    }

    fun updateDiscordRpcActivityType(type: String) {
        discordRpcActivityType = type
        AppSettings.settings.putString("DISCORD_RPC_ACTIVITY_TYPE", type)
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton1Url(url: String) {
        discordRpcButton1Url = url
        AppSettings.settings.putString("DISCORD_RPC_BUTTON1_URL", url)
        updateDiscordRpc()
    }

    fun updateDiscordRpcButton2Url(url: String) {
        discordRpcButton2Url = url
        AppSettings.settings.putString("DISCORD_RPC_BUTTON2_URL", url)
        updateDiscordRpc()
    }

    internal fun updateDiscordRpc() {
        if (discordRpcEnabled) {
            DiscordRPCManager.update(PlayerState.currentTrack, PlayerState.isPlaying, PlayerState.player.currentPosition.value, cachedArtistIcon)
        } else {
            DiscordRPCManager.clear()
        }
    }
}
