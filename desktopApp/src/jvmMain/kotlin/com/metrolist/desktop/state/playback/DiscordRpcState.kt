/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.utils.DiscordRPCManager
import com.metrolist.shared.settings.Settings
import java.util.LinkedHashMap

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
    var discordRpcAppIdPref by mutableStateOf(Settings.shared.discordRpcAppId) // duplicate appId workaround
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
        DiscordRPCManager.reinit()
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
        if (discordRpcEnabled) {
            DiscordRPCManager.update(
                PlayerState.currentTrack,
                PlayerState.isPlaying,
                PlayerState.player.currentPosition.value,
                cachedArtistIcon,
            )
        } else {
            DiscordRPCManager.clear()
        }
    }
}
